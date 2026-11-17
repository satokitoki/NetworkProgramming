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
import java.util.stream.Collectors;

/**
 * 왁스 깨기 타자 퀴즈 한 판. (한컴타자연습 '산성비' 방식)
 *
 * 규칙
 * - 시작할 때 방에 있던 사람만 참가자가 된다.
 * - 서버가 일정 간격(SPAWN_INTERVAL_MS)마다 왁뿌볼(단어)을 하나씩 심는다.
 * - 왁뿌볼은 WORD_LIFETIME_MS 동안만 살아 있고, 그 안에 아무도 못 치면 바닥에 떨어져 사라진다(TYPING_MISS).
 * - 살아 있는 단어를 가장 먼저 정확히 친 사람이 그 왁뿌볼을 깨고 1점을 얻는다(TYPING_HIT).
 * - 전체 제한 시간(GAME_SECONDS)이 끝나면 점수가 가장 높은 사람이 이긴다(TYPING_END).
 *
 * 타이머는 ScheduledExecutorService가 맡는다. (정해진 시간 뒤에, 또는 일정 간격으로 코드를 실행해 주는 도구)
 * 타이머 스레드와 사용자 스레드가 동시에 이 객체를 건드리므로, 상태를 바꾸는 메서드는 모두 synchronized.
 */
public class TypingGame {
    // 시간 설정. 테스트할 때는 실행 설정의 VM 옵션에 -Dtyping.seconds=20 처럼 넣으면 바꿀 수 있다.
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
    private final Map<String, Integer> scores = new LinkedHashMap<>();   // 참가자 → 점수
    private final Map<Integer, String> liveWords = new LinkedHashMap<>(); // 떨어지는 중인 왁뿌볼: 번호 → 단어 (심은 순서대로)
    private final List<String> deck = new ArrayList<>();
    private final ScheduledExecutorService timer;
    private int nextId = 0;
    private boolean running = false;

    public TypingGame(Room room, Collection<String> players) {
        this.room = room;
        this.roomName = room.getName();
        for (String p : players) scores.put(p, 0);
        this.timer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "typing-timer-" + roomName);
            t.setDaemon(true);
            return t;
        });
    }

    /** 게임 시작: 시작 알림을 보내고 타이머 두 개(왁뿌볼 떨어뜨리기, 게임 종료)를 건다. */
    public synchronized void start(String starter) {
        running = true;
        room.broadcast(new Message(Protocol.SYSTEM, roomName, "", starter + "님이 왁스 깨기 타자 퀴즈를 시작했습니다! 제한 시간 " + GAME_SECONDS + "초"));
        room.broadcast(new Message(Protocol.TYPING_START, roomName, starter, GAME_SECONDS + "," + WORD_LIFETIME_MS / 1000));
        timer.scheduleAtFixedRate(this::spawnWord, 500, SPAWN_INTERVAL_MS, TimeUnit.MILLISECONDS);
        timer.schedule(this::end, GAME_SECONDS, TimeUnit.SECONDS);
    }

    /** 타이머가 부른다: 새 왁뿌볼(단어)을 심는다. */
    private synchronized void spawnWord() {
        if (!running) return;
        if (deck.isEmpty()) {                       // 단어를 섞어서 차례로 꺼낸다. 다 쓰면 다시 섞는다.
            Collections.addAll(deck, WORDS);
            Collections.shuffle(deck);
        }
        String word = deck.remove(deck.size() - 1);
        int id = nextId++;
        liveWords.put(id, word);
        room.broadcast(new Message(Protocol.TYPING_WORD, roomName, "", id + ":" + word));
        timer.schedule(() -> expire(id), WORD_LIFETIME_MS, TimeUnit.MILLISECONDS);
    }

    /** 타이머가 부른다: 아무도 못 뽑은 왁뿌볼은 시든다. */
    private synchronized void expire(int id) {
        if (!running) return;
        String word = liveWords.remove(id);
        if (word != null) {                         // 이미 누가 깼으면 null이라 아무것도 안 한다
            room.broadcast(new Message(Protocol.TYPING_MISS, roomName, "", id + ":" + word));
        }
    }

    /**
     * 사용자가 친 단어를 판정한다. 같은 단어를 두 사람이 동시에 쳐도 synchronized라서 먼저 들어온 한 명만 점수를 얻는다.
     * 같은 단어가 여러 개 살아 있으면 가장 먼저 나온 것을 깬다.
     */
    public synchronized void answer(ClientHandler player, String typed) {
        String nickname = player.getNickname();
        String text = typed.trim();
        if (!running || !scores.containsKey(nickname)) {
            player.send(new Message(Protocol.TYPING_WRONG, roomName, "", text));
            return;
        }
        Iterator<Map.Entry<Integer, String>> it = liveWords.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, String> e = it.next();
            if (e.getValue().equals(text)) {
                it.remove();
                scores.merge(nickname, 1, Integer::sum);
                room.broadcast(new Message(Protocol.TYPING_HIT, roomName, nickname, e.getKey() + ":" + e.getValue()));
                return;
            }
        }
        player.send(new Message(Protocol.TYPING_WRONG, roomName, "", text));  // 오타이거나 이미 뽑힌 단어
    }

    /** 타이머가 부른다: 제한 시간 끝. 결과를 알리고 타이머를 멈춘다. */
    private synchronized void end() {
        if (!running) return;
        running = false;
        room.broadcast(new Message(Protocol.TYPING_END, roomName, winners(), scoreString()));
        room.broadcast(new Message(Protocol.SYSTEM, roomName, "", "왁스 깨기 타자 퀴즈 종료! 우승: " + winners()));
        timer.shutdownNow();
    }

    public synchronized boolean isRunning() { return running; }

    private String scoreString() {
        return scores.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())
                .map(e -> e.getKey() + ":" + e.getValue())
                .collect(Collectors.joining(","));
    }

    private String winners() {
        int best = scores.values().stream().max(Integer::compare).orElse(0);
        return scores.entrySet().stream()
                .filter(e -> e.getValue() == best)
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(","));
    }
}
