package server;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * 치이카와 인형 쟁탈전 한 판.
 *
 * 규칙
 * - 시작할 때 방에 있던 사람만 참가자가 된다 (나중에 들어온 사람은 구경만).
 * - 진열장에 DOLL_COUNT개의 인형이 놓인다. 인형마다 번호(0부터)와 종류가 있다.
 * - 참가자가 인형을 잡으면(DOLL_GRAB) 서버가 판정한다.
 *   같은 인형을 여러 명이 동시에 잡아도 grab()이 synchronized라서 '먼저 들어온 한 명'만 성공한다. ← 선점 판정
 * - 진열장이 비면 끝. 가장 많이 담은 사람이 이긴다 (같으면 공동 우승).
 */
public class DollGame {
    /** 진열장 인형 개수. 바꾸고 싶으면 이 숫자만 고치면 된다. */
    public static final int DOLL_COUNT = 12;
    /** 시작에 필요한 최소 인원. 혼자 테스트하고 싶으면 1로 바꾼다. */
    public static final int MIN_PLAYERS = 2;

    private static final String[] KINDS = {"치이카와", "하치와레", "우사기", "모몽가", "쿠리만쥬", "랏코"};

    /** grab() 결과 */
    public enum GrabResult { OK, OK_LAST, TAKEN, INVALID, NOT_PLAYER, FINISHED }

    private final String[] kinds = new String[DOLL_COUNT];      // 인형 번호 → 종류
    private final String[] owners = new String[DOLL_COUNT];     // 인형 번호 → 가져간 사람 (없으면 null)
    private final Map<String, Integer> scores = new LinkedHashMap<>(); // 참가자 → 담은 개수
    private int remaining = DOLL_COUNT;

    public DollGame(Collection<String> players, Random random) {
        for (int i = 0; i < DOLL_COUNT; i++) {
            kinds[i] = KINDS[random.nextInt(KINDS.length)];
        }
        for (String p : players) scores.put(p, 0);
    }

    /**
     * 인형 잡기. 한 번에 한 스레드만 들어올 수 있다.
     * 마지막 인형을 가져가면 OK_LAST를 돌려준다 (게임 종료 알림은 이걸 받은 한 명만 보내게 하려고).
     */
    public synchronized GrabResult grab(String nickname, int dollId) {
        if (remaining == 0) return GrabResult.FINISHED;
        if (!scores.containsKey(nickname)) return GrabResult.NOT_PLAYER;
        if (dollId < 0 || dollId >= DOLL_COUNT) return GrabResult.INVALID;
        if (owners[dollId] != null) return GrabResult.TAKEN;   // 이미 누가 가져감 → 늦게 온 요청은 실패

        owners[dollId] = nickname;
        scores.merge(nickname, 1, Integer::sum);
        remaining--;
        return remaining == 0 ? GrabResult.OK_LAST : GrabResult.OK;
    }

    public synchronized boolean isFinished() { return remaining == 0; }

    public synchronized boolean isPlayer(String nickname) { return scores.containsKey(nickname); }

    /** 진열장 정보. 예) 0:치이카와,1:우사기,2:하치와레,... */
    public String shelfString() {
        List<String> items = new ArrayList<>();
        for (int i = 0; i < DOLL_COUNT; i++) items.add(i + ":" + kinds[i]);
        return String.join(",", items);
    }

    /** 점수. 예) 민주:7,연홍:5 (많은 순) */
    public synchronized String scoreString() {
        return scores.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())
                .map(e -> e.getKey() + ":" + e.getValue())
                .collect(Collectors.joining(","));
    }

    /** 우승자 (공동 우승이면 여러 명). 예) 민주 또는 민주,연홍 */
    public synchronized String winners() {
        int best = scores.values().stream().max(Integer::compare).orElse(0);
        return scores.entrySet().stream()
                .filter(e -> e.getValue() == best)
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(","));
    }
}
