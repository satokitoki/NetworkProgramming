package server;

import common.ArrowPhysics;
import common.ArrowPhysics.Box;
import common.ArrowPhysics.Target;
import common.Message;
import common.Protocol;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 화살 튕겨 표적 맞히기 한 판.
 *
 * 규칙
 * - 시작할 때 방에 있던 사람만 참가자가 된다. 혼자서도 연습할 수 있다.
 * - 경기장 가운데에 장애물이 있어서, 벽에 튕겨 돌아가게 쏴야 맞는 표적이 많다.
 * - 표적에 맞히면 1점, 맞히기 전에 튕긴 횟수만큼 보너스 점수 (최대 3번 튕김).
 * - 맞힌 표적은 사라지고 새 표적이 나타난다. 같은 표적을 두 명이 동시에 맞혀도 먼저 도착한 한 명만 점수를 얻는다.
 * - 제한 시간(GAME_SECONDS)이 끝나면 점수가 가장 높은 사람이 이긴다.
 *
 * 궤적 계산은 common/ArrowPhysics를 쓴다. 클라이언트도 같은 코드로 화살을 그리므로 화면과 판정이 일치한다.
 */
public class ArrowGame {
    public static final int GAME_SECONDS = Integer.getInteger("arrow.seconds", 60);
    public static final int MIN_PLAYERS = Integer.getInteger("arrow.min", 1);
    public static final int TARGET_COUNT = 3;
    /** 한 사람이 너무 빨리 연속으로 쏘지 못하게 하는 간격 */
    private static final long SHOT_INTERVAL_MS = 700;

    private final Room room;
    private final String roomName;
    private final Random random = new Random();
    private final Map<String, Integer> scores = new LinkedHashMap<>();
    private final Map<String, Long> lastShot = new HashMap<>();
    private final List<Box> boxes = new ArrayList<>();
    private final List<Target> targets = new ArrayList<>();
    private final ScheduledExecutorService timer;
    private int nextTargetId = 1;
    private boolean running;

    public ArrowGame(Room room, Collection<String> players) {
        this.room = room;
        this.roomName = room.getName();
        for (String p : players) scores.put(p, 0);
        timer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "arrow-timer-" + roomName);
            t.setDaemon(true);
            return t;
        });
    }

    public synchronized void start(String starter) {
        running = true;
        makeObstacles();
        for (int i = 0; i < TARGET_COUNT; i++) targets.add(newTarget());
        String layout = GAME_SECONDS + ";"
                + boxes.stream().map(Box::encode).collect(Collectors.joining(",")) + ";"
                + targets.stream().map(Target::encode).collect(Collectors.joining(","));
        room.broadcast(new Message(Protocol.SYSTEM, roomName, "", starter + "님이 화살 표적 게임을 시작했습니다! 제한 시간 " + GAME_SECONDS + "초"));
        room.broadcast(new Message(Protocol.ARROW_START, roomName, starter, layout));
        timer.schedule(this::end, GAME_SECONDS, TimeUnit.SECONDS);
    }

    /** 화살 발사. angleTimes10은 각도 x10 (예: 900 = 바로 위). */
    public synchronized void shoot(ClientHandler player, int angleTimes10) {
        String nickname = player.getNickname();
        if (!running || !scores.containsKey(nickname)) {
            player.send(new Message(Protocol.ERROR, roomName, "", "참가 중인 화살 게임이 없습니다."));
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastShot.getOrDefault(nickname, 0L) < SHOT_INTERVAL_MS) return;   // 연타는 조용히 무시
        lastShot.put(nickname, now);

        double angle = ArrowPhysics.clampAngle(angleTimes10 / 10.0);
        ArrowPhysics.Shot shot = ArrowPhysics.trace(angle, boxes, targets);
        int angleOut = (int) Math.round(angle * 10);
        if (shot.hit() == null) {
            room.broadcast(new Message(Protocol.ARROW_SHOT, roomName, nickname, angleOut + ":-1:0"));
            return;
        }
        int points = shot.score();
        scores.merge(nickname, points, Integer::sum);
        targets.remove(shot.hit());
        Target fresh = newTarget();
        targets.add(fresh);
        room.broadcast(new Message(Protocol.ARROW_SHOT, roomName, nickname, angleOut + ":" + shot.hit().id() + ":" + points));
        room.broadcast(new Message(Protocol.ARROW_TARGET, roomName, "", fresh.encode()));
    }

    private synchronized void end() {
        if (!running) return;
        running = false;
        room.broadcast(new Message(Protocol.ARROW_END, roomName, winners(), scoreString()));
        room.broadcast(new Message(Protocol.SYSTEM, roomName, "", "화살 표적 게임 종료! 우승: " + winners()));
        timer.shutdownNow();
    }

    public synchronized boolean isRunning() { return running; }

    /** 가운데 장애물: 직선으로는 잘 안 맞게 표적 앞을 가린다 */
    private void makeObstacles() {
        boxes.add(new Box(380 + random.nextInt(60), 300 + random.nextInt(40), 160 + random.nextInt(60), 22));
        boxes.add(new Box(120 + random.nextInt(80), 180 + random.nextInt(60), 120, 20));
        boxes.add(new Box(700 + random.nextInt(80), 180 + random.nextInt(60), 120, 20));
        if (random.nextBoolean()) boxes.add(new Box(470 + random.nextInt(40), 120, 20, 110));
    }

    /** 장애물, 다른 표적, 발사대와 겹치지 않는 자리에 표적을 만든다 */
    private Target newTarget() {
        for (int attempt = 0; attempt < 200; attempt++) {
            double r = 22 + random.nextInt(10);
            double x = 60 + random.nextInt((int) ArrowPhysics.W - 120);
            double y = 50 + random.nextInt(330);
            if (overlaps(x, y, r)) continue;
            return new Target(nextTargetId++, x, y, r);
        }
        return new Target(nextTargetId++, 100 + random.nextInt(800), 60, 24);
    }

    private boolean overlaps(double x, double y, double r) {
        for (Box b : boxes) {
            double cx = Math.max(b.x(), Math.min(x, b.x() + b.w())), cy = Math.max(b.y(), Math.min(y, b.y() + b.h()));
            if (Math.hypot(x - cx, y - cy) < r + 26) return true;
        }
        for (Target t : targets) if (Math.hypot(x - t.x(), y - t.y()) < r + t.r() + 30) return true;
        return false;
    }

    private String scoreString() {
        return scores.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())
                .map(e -> e.getKey() + ":" + e.getValue())
                .collect(Collectors.joining(","));
    }

    private String winners() {
        int best = scores.values().stream().max(Integer::compare).orElse(0);
        return scores.entrySet().stream().filter(e -> e.getValue() == best).map(Map.Entry::getKey).collect(Collectors.joining(","));
    }
}
