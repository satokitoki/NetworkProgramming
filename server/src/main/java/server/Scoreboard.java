package server;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 미니게임 한 판의 점수판. 화살 표적과 타자 퀴즈가 함께 쓴다.
 * 게임 객체가 자기 잠금(synchronized) 안에서만 부르므로 이 클래스는 따로 잠그지 않는다.
 */
public class Scoreboard {
    private final Map<String, Integer> scores = new LinkedHashMap<>();   // 참가자 → 점수 (참가 순서 유지)

    public Scoreboard(Collection<String> players) {
        for (String p : players) scores.put(p, 0);
    }

    public boolean isPlayer(String nickname) { return scores.containsKey(nickname); }

    public void add(String nickname, int points) { scores.merge(nickname, points, Integer::sum); }

    /** 점수가 높은 순서. 예) 민주:7,연홍:5 */
    public String encode() {
        return scores.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())
                .map(e -> e.getKey() + ":" + e.getValue())
                .collect(Collectors.joining(","));
    }

    /** 우승자 (공동 우승이면 쉼표로 이어서). 예) 민주 또는 민주,연홍 */
    public String winners() {
        int best = scores.values().stream().max(Integer::compare).orElse(0);
        return scores.entrySet().stream()
                .filter(e -> e.getValue() == best)
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(","));
    }
}
