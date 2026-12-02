package server;

import common.ArrowPhysics;
import common.ArrowPhysics.Box;
import common.ArrowPhysics.Target;
import common.Message;
import common.Protocol;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class ArrowGame {
    public static final int GAME_SECONDS = Integer.getInteger("arrow.seconds", 60);
    public static final int MIN_PLAYERS = Integer.getInteger("arrow.min", 1);
    public static final int TARGET_COUNT = 3;

    private static final long SHOT_INTERVAL_MS = 700;

    private final Room room;
    private final String roomName;
    private final Random random = new Random();
    private final Scoreboard scores;
    private final Map<String, Long> lastShot = new HashMap<>();
    private final List<Box> boxes = new ArrayList<>();
    private final List<Target> targets = new ArrayList<>();
    private final ScheduledExecutorService timer;
    private int nextTargetId = 1;
    private boolean running;

    public ArrowGame(Room room, Collection<String> players) {
        this.room = room;
        this.roomName = room.getName();
        this.scores = new Scoreboard(players);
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

    public synchronized void shoot(ClientHandler player, int angleTimes10) {
        String nickname = player.getNickname();
        if (!running || !scores.isPlayer(nickname)) {
            player.send(new Message(Protocol.ERROR, roomName, "", "참가 중인 화살 게임이 없습니다."));
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastShot.getOrDefault(nickname, 0L) < SHOT_INTERVAL_MS) return;
        lastShot.put(nickname, now);

        double angle = ArrowPhysics.clampAngle(angleTimes10 / 10.0);
        ArrowPhysics.Shot shot = ArrowPhysics.trace(angle, boxes, targets);
        int angleOut = (int) Math.round(angle * 10);
        if (shot.hit() == null) {
            room.broadcast(new Message(Protocol.ARROW_SHOT, roomName, nickname, angleOut + ":-1:0"));
            return;
        }
        int points = shot.score();
        scores.add(nickname, points);
        targets.remove(shot.hit());
        Target fresh = newTarget();
        targets.add(fresh);
        room.broadcast(new Message(Protocol.ARROW_SHOT, roomName, nickname, angleOut + ":" + shot.hit().id() + ":" + points));
        room.broadcast(new Message(Protocol.ARROW_TARGET, roomName, "", fresh.encode()));
    }

    private synchronized void end() {
        if (!running) return;
        running = false;
        room.broadcast(new Message(Protocol.ARROW_END, roomName, scores.winners(), scores.encode()));
        room.broadcast(new Message(Protocol.SYSTEM, roomName, "", "화살 표적 게임 종료! 우승: " + scores.winners()));
        timer.shutdownNow();
    }

    public synchronized boolean isRunning() { return running; }

    private void makeObstacles() {
        boxes.add(new Box(380 + random.nextInt(60), 300 + random.nextInt(40), 160 + random.nextInt(60), 22));
        boxes.add(new Box(120 + random.nextInt(80), 180 + random.nextInt(60), 120, 20));
        boxes.add(new Box(700 + random.nextInt(80), 180 + random.nextInt(60), 120, 20));
        if (random.nextBoolean()) boxes.add(new Box(470 + random.nextInt(40), 120, 20, 110));
    }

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

}
