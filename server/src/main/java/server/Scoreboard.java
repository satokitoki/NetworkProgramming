package server;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

public class Scoreboard {
    private final Map<String, Integer> scores = new LinkedHashMap<>();

    public Scoreboard(Collection<String> players) {
        for (String p : players) scores.put(p, 0);
    }

    public boolean isPlayer(String nickname) { return scores.containsKey(nickname); }

    public void add(String nickname, int points) { scores.merge(nickname, points, Integer::sum); }

    public String encode() {
        return scores.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())
                .map(e -> e.getKey() + ":" + e.getValue())
                .collect(Collectors.joining(","));
    }

    public String winners() {
        int best = scores.values().stream().max(Integer::compare).orElse(0);
        return scores.entrySet().stream()
                .filter(e -> e.getValue() == best)
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(","));
    }
}
