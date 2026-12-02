package server;

import common.Message;
import common.Protocol;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class TypingGame {

    public static final int GAME_SECONDS = Integer.getInteger("typing.seconds", 60);
    public static final int SPAWN_INTERVAL_MS = Integer.getInteger("typing.spawnMs", 2000);
    public static final int WORD_LIFETIME_MS = Integer.getInteger("typing.lifeMs", 8000);
    public static final int MIN_PLAYERS = 2;

    private static final String[] WORDS = {
            "왁뿌", "말랑이", "슬라임", "버터", "딸기", "민트초코", "젤리", "솜사탕",
            "무지개", "바삭바삭", "파삭", "쫀득", "스퀴시", "왁스", "코팅", "촉감",
            "꾹꾹", "몽글몽글", "말캉말캉", "반짝반짝", "파스텔", "사탕", "마카롱", "마시멜로",
            "푸딩", "캐러멜", "뽑기", "집게", "도감", "소켓", "서버", "클라이언트",
            "스레드", "포트", "네트워크", "프로토콜", "자바", "동기화", "브로드캐스트", "타자연습",
    };

    private final Room room;
    private final String roomName;
    private final Scoreboard scores;
    private final Map<Integer, String> liveWords = new LinkedHashMap<>();
    private final List<String> deck = new ArrayList<>();
    private final ScheduledExecutorService timer;
    private int nextId = 0;
    private boolean running = false;

    public TypingGame(Room room, Collection<String> players) {
        this.room = room;
        this.roomName = room.getName();
        this.scores = new Scoreboard(players);
        this.timer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "typing-timer-" + roomName);
            t.setDaemon(true);
            return t;
        });
    }

    public synchronized void start(String starter) {
        running = true;
        room.broadcast(new Message(Protocol.SYSTEM, roomName, "", starter + "님이 왁스 깨기 타자 퀴즈를 시작했습니다! 제한 시간 " + GAME_SECONDS + "초"));
        room.broadcast(new Message(Protocol.TYPING_START, roomName, starter, GAME_SECONDS + "," + WORD_LIFETIME_MS / 1000));
        timer.scheduleAtFixedRate(this::spawnWord, 500, SPAWN_INTERVAL_MS, TimeUnit.MILLISECONDS);
        timer.schedule(this::end, GAME_SECONDS, TimeUnit.SECONDS);
    }

    private synchronized void spawnWord() {
        if (!running) return;
        if (deck.isEmpty()) {
            Collections.addAll(deck, WORDS);
            Collections.shuffle(deck);
        }
        String word = deck.remove(deck.size() - 1);
        int id = nextId++;
        liveWords.put(id, word);
        room.broadcast(new Message(Protocol.TYPING_WORD, roomName, "", id + ":" + word));
        timer.schedule(() -> expire(id), WORD_LIFETIME_MS, TimeUnit.MILLISECONDS);
    }

    private synchronized void expire(int id) {
        if (!running) return;
        String word = liveWords.remove(id);
        if (word != null) {
            room.broadcast(new Message(Protocol.TYPING_MISS, roomName, "", id + ":" + word));
        }
    }

    public synchronized void answer(ClientHandler player, String typed) {
        String nickname = player.getNickname();
        String text = typed.trim();
        if (!running || !scores.isPlayer(nickname)) {
            player.send(new Message(Protocol.TYPING_WRONG, roomName, "", text));
            return;
        }
        Iterator<Map.Entry<Integer, String>> it = liveWords.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, String> e = it.next();
            if (e.getValue().equals(text)) {
                it.remove();
                scores.add(nickname, 1);
                room.broadcast(new Message(Protocol.TYPING_HIT, roomName, nickname, e.getKey() + ":" + e.getValue()));
                return;
            }
        }
        player.send(new Message(Protocol.TYPING_WRONG, roomName, "", text));
    }

    private synchronized void end() {
        if (!running) return;
        running = false;
        room.broadcast(new Message(Protocol.TYPING_END, roomName, scores.winners(), scores.encode()));
        room.broadcast(new Message(Protocol.SYSTEM, roomName, "", "왁스 깨기 타자 퀴즈 종료! 우승: " + scores.winners()));
        timer.shutdownNow();
    }

    public synchronized boolean isRunning() { return running; }

}
