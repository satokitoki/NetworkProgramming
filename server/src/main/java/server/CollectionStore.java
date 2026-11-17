package server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 사용자별 인형 도감을 파일에 저장한다. 서버를 껐다 켜도 도감이 남는다.
 * 파일 형식 (한 줄에 한 명):  닉네임=뽑기횟수:성공횟수:종류x개수,...
 * 예)  민주=5:3:0x2,4x1   (치이카와 2개, 모몽가 1개)
 * 여러 스레드가 동시에 부르므로 모든 메서드를 synchronized로 한다.
 */
public class CollectionStore {
    /** 한 사람의 기록 */
    public static class Record {
        int plays;
        int wins;
        final TreeMap<Integer, Integer> dolls = new TreeMap<>();   // 종류 → 개수

        /** 프로토콜로 보낼 문자열. 예) 5:3:0x2,4x1 */
        public String encode() {
            List<String> items = new ArrayList<>();
            dolls.forEach((kind, count) -> items.add(kind + "x" + count));
            return plays + ":" + wins + ":" + String.join(",", items);
        }

        static Record decode(String text) {
            Record r = new Record();
            String[] parts = text.split(":", 3);
            r.plays = Integer.parseInt(parts[0].trim());
            r.wins = Integer.parseInt(parts[1].trim());
            if (parts.length > 2) {
                for (String item : parts[2].split(",")) {
                    if (item.isBlank()) continue;
                    String[] kc = item.trim().split("x");
                    r.dolls.merge(Integer.parseInt(kc[0]), kc.length > 1 ? Integer.parseInt(kc[1]) : 1, Integer::sum);
                }
            }
            return r;
        }
    }

    private final Path file;
    private final Map<String, Record> records = new TreeMap<>();

    public CollectionStore(Path file) {
        this.file = file;
        load();
    }

    /** 뽑기 결과를 기록한다. dollId가 -1이면 실패. 처음 얻은 인형이면 true. */
    public synchronized boolean recordPlay(String nickname, int dollId) {
        Record r = records.computeIfAbsent(nickname, k -> new Record());
        r.plays++;
        boolean isNew = false;
        if (dollId >= 0) {
            r.wins++;
            isNew = !r.dolls.containsKey(dollId);
            r.dolls.merge(dollId, 1, Integer::sum);
        }
        save();
        return isNew;
    }

    public synchronized boolean owns(String nickname, int dollId) {
        Record r = records.get(nickname);
        return r != null && r.dolls.containsKey(dollId);
    }

    /** 프로토콜로 보낼 도감 문자열 */
    public synchronized String encode(String nickname) {
        Record r = records.get(nickname);
        return r == null ? "0:0:" : r.encode();
    }

    private void load() {
        if (!Files.exists(file)) return;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                int eq = line.lastIndexOf('=');
                if (eq <= 0) continue;
                try {
                    records.put(line.substring(0, eq), Record.decode(line.substring(eq + 1)));
                } catch (RuntimeException e) {
                    ChatServer.log("도감 파일의 잘못된 줄을 건너뜀: " + line);
                }
            }
            ChatServer.log("도감 불러옴: " + records.size() + "명 (" + file + ")");
        } catch (IOException e) {
            ChatServer.log("도감 파일 읽기 실패: " + e.getMessage());
        }
    }

    private void save() {
        List<String> lines = new ArrayList<>();
        records.forEach((name, r) -> lines.add(name + "=" + r.encode()));
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, lines, StandardCharsets.UTF_8);
            Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            ChatServer.log("도감 저장 실패: " + e.getMessage());
        }
    }
}
