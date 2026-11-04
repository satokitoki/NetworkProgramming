package chatchat.client;

import java.util.*;

/** 한 방의 서버 확정 인형 게임 상태. 요청만으로 소유권이나 점수를 바꾸지 않습니다. */
final class DollGameState {
    private final Map<Integer, String> shelf = new LinkedHashMap<>();
    private final Map<Integer, String> owners = new LinkedHashMap<>();
    private final Map<String, Integer> scores = new LinkedHashMap<>();
    private final Set<Integer> pending = new HashSet<>();
    private List<String> winners = List.of();
    private int round;
    private boolean observedStart;
    private boolean finished;
    private boolean starting;
    private String status = "같은 방에 2명 이상 모이면 시작할 수 있어요.";

    Map<Integer, String> shelf() { return Collections.unmodifiableMap(shelf); }
    Map<Integer, String> owners() { return Collections.unmodifiableMap(owners); }
    Map<String, Integer> scores() { return Collections.unmodifiableMap(scores); }
    List<String> winners() { return winners; }
    boolean observedStart() { return observedStart; }
    boolean finished() { return finished; }
    boolean active() { return observedStart && !finished; }
    boolean starting() { return starting; }
    boolean pending(int id) { return pending.contains(id); }
    int remaining() { return Math.max(0, shelf.size() - owners.size()); }
    String status() { return status; }
    int round() { return round; }

    boolean start(String payload, Collection<String> knownMembers) {
        Map<Integer, String> parsed = new LinkedHashMap<>();
        try {
            for (String entry : payload.split(",")) {
                int split = entry.indexOf(':');
                if (split < 1 || split == entry.length() - 1) { return false; }
                int id = Integer.parseInt(entry.substring(0, split));
                if (id < 0 || parsed.put(id, entry.substring(split + 1)) != null) { return false; }
            }
        } catch (NumberFormatException exception) { return false; }
        if (parsed.isEmpty()) { return false; }
        round++;
        shelf.clear();
        shelf.putAll(parsed);
        owners.clear();
        scores.clear();
        knownMembers.forEach(name -> scores.put(name, 0));
        pending.clear();
        winners = List.of();
        starting = false;
        observedStart = true;
        finished = false;
        status = "인형을 클릭하거나 내 바구니로 끌어오세요. 서버가 선점을 판정해요.";
        return true;
    }

    void startingRequest() { starting = true; status = "서버에서 게임 시작을 확인하고 있어요."; }
    void startFailed(String reason) { starting = false; status = reason; }
    boolean request(int id) {
        if (!active() || !shelf.containsKey(id) || owners.containsKey(id) || !pending.add(id)) { return false; }
        status = "#" + id + " 인형 · 서버 판정 대기 중";
        return true;
    }

    void update(int id, String owner) {
        if (finished) { return; }
        if (observedStart && !shelf.containsKey(id)) { return; }
        pending.remove(id);
        if (owners.putIfAbsent(id, owner) == null) { scores.merge(owner, 1, Integer::sum); }
        status = observedStart ? owner + "님이 #" + id + " 인형을 가져갔어요."
                : "진행 중인 게임의 일부 결과만 받았어요. 다음 판 시작부터 참여할 수 있어요.";
    }

    void failed(int id) {
        pending.remove(id);
        if (finished) { return; }
        status = "#" + id + " 인형 요청이 인정되지 않았어요. 이미 선점됐거나 참가 조건이 다를 수 있어요.";
    }

    void timeout(int id) {
        if (id < 0) { starting = false; }
        else { pending.remove(id); }
        status = "서버 응답을 받지 못했어요. 점수는 변경하지 않았습니다.";
    }

    boolean end(String winnerText, String scoreText) {
        Map<String, Integer> parsed = new LinkedHashMap<>();
        try {
            for (String entry : scoreText.split(",")) {
                // 닉네임에 콜론이 있어도 마지막 콜론 이후만 점수로 읽습니다.
                int split = entry.lastIndexOf(':');
                if (split < 1) { return false; }
                int score = Integer.parseInt(entry.substring(split + 1));
                if (score < 0 || parsed.put(entry.substring(0, split), score) != null) { return false; }
            }
        } catch (NumberFormatException exception) { return false; }
        scores.clear();
        scores.putAll(parsed);
        winners = winnerText.isEmpty() ? List.of() : List.of(winnerText.split(","));
        pending.clear();
        starting = false;
        finished = true;
        status = winners.size() > 1 ? "공동 우승 · " + String.join(", ", winners)
                : "우승 · " + String.join(", ", winners);
        return true;
    }
}
