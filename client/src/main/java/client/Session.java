package client;

import client.net.Connection;
import common.Message;
import common.Protocol;
import common.ToyCatalog;
import common.InputRules;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableSet;

import java.time.LocalTime;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 로그인 후의 클라이언트 상태를 모두 들고 있는 곳.
 * 서버 메시지는 handle()에서 받아 상태를 바꾸고, 화면은 이 상태(Observable)를 보고 그린다.
 * 화면 코드는 서버 문자열 형식을 몰라도 되도록 이 클래스가 번역해 준다.
 */
public class Session {

    /** 채팅창에 보여줄 한 줄 */
    public enum Kind { CHAT, SYSTEM, EMOJI, NEWS, FORTUNE }

    public record ChatItem(Kind kind, String sender, String text, int toyId, boolean mine, LocalTime time) {}

    /** 뽑기 결과. uid는 기계 안 왁뿌볼 번호(-1이면 아무것도 못 집음), kind는 왁뿌볼 종류. */
    public record ClawResult(boolean win, int uid, int kind, boolean isNew) {}

    /** 기계 안 왁뿌볼 하나. x: 0~1000, depth: 뒤 0 ~ 앞 1000 */
    public record MachineToy(int uid, int kind, int x, int depth) {}

    /** 왁뿌 뽑기 기계 소식을 받는 쪽 (ClawView) */
    public interface MachineListener {
        void snapshot(String room, java.util.List<MachineToy> toys);
        void update(String room, String by, int removedUid, MachineToy added);
    }

    /** 들어가 있는 방 하나의 상태 */
    public static class RoomState {
        public final String name;
        public final ObservableList<ChatItem> items = FXCollections.observableArrayList();
        public final ObservableList<String> users = FXCollections.observableArrayList();
        public final IntegerProperty unread = new SimpleIntegerProperty();

        RoomState(String name) { this.name = name; }
    }

    private final Connection connection;
    private String nickname;

    /** 서버에 있는 모든 방 이름 */
    public final ObservableList<String> serverRooms = FXCollections.observableArrayList();
    /** 내가 들어가 있는 방 (들어간 순서) */
    public final ObservableList<RoomState> joinedRooms = FXCollections.observableArrayList();
    /** 지금 보고 있는 방 이름 (없으면 빈 문자열) */
    public final StringProperty currentRoom = new SimpleStringProperty("");

    /** 도감: 가진 종류, 종류별 개수 */
    public final ObservableSet<Integer> ownedToys = FXCollections.observableSet();
    public final javafx.collections.ObservableMap<Integer, Integer> toyCounts = FXCollections.observableHashMap();
    public final IntegerProperty plays = new SimpleIntegerProperty();
    public final IntegerProperty wins = new SimpleIntegerProperty();

    private final Map<String, RoomState> roomsByName = new HashMap<>();
    private final Map<String, List<Message>> pendingRooms = new HashMap<>();
    private String pendingSelection;
    private Consumer<ClawResult> clawListener = r -> {};
    private MachineListener machineListener;
    private Consumer<Message> gameListener = m -> {};
    private Consumer<String> noticeListener = s -> {};
    private Consumer<String> loginListener = s -> {};

    public Session(Connection connection) {
        this.connection = connection;
        currentRoom.addListener((o, before, after) -> pendingSelection = null);
    }

    public String nickname() { return nickname; }

    public void setClawListener(Consumer<ClawResult> l) { clawListener = l; }
    public void setMachineListener(MachineListener l) { machineListener = l; }
    /** 화살 게임, 타자 퀴즈 메시지(ARROW_*, TYPING_*)를 그대로 받는다 */
    public void setGameListener(Consumer<Message> l) { gameListener = l; }
    /** 잠깐 띄웠다 사라지는 알림 (오류, 다른 사람의 획득 소식 등) */
    public void setNoticeListener(Consumer<String> l) { noticeListener = l; }
    /** 로그인 결과: 성공이면 null, 실패면 이유 */
    public void setLoginListener(Consumer<String> l) { loginListener = l; }

    // ===================== 보내기 =====================

    public void login(String name) {
        name = name.trim();
        if (!InputRules.isValidNickname(name)) {
            loginListener.accept(InputRules.NICKNAME_ERROR);
            return;
        }
        send(Protocol.LOGIN, "", name, "");
    }

    public void requestRoomList() { send(Protocol.ROOM_LIST, "", "", ""); }

    public void joinRoom(String name) {
        name = name.trim();
        if (!InputRules.isValidRoomName(name)) {
            noticeListener.accept(InputRules.ROOM_NAME_ERROR);
            return;
        }
        if (roomsByName.containsKey(name)) {
            pendingSelection = null;
            currentRoom.set(name);
            return;
        }
        pendingSelection = name;
        if (!pendingRooms.containsKey(name)) {
            pendingRooms.put(name, new ArrayList<>());
            send(Protocol.ROOM_JOIN, name, "", "");
        }
    }

    public void leaveRoom(String name) {
        if (pendingRooms.remove(name) != null) {
            if (name.equals(pendingSelection)) pendingSelection = null;
            send(Protocol.ROOM_EXIT, name, "", "");
        }
        RoomState room = roomsByName.remove(name);
        if (room == null) return;
        int index = joinedRooms.indexOf(room);
        joinedRooms.remove(room);
        send(Protocol.ROOM_EXIT, name, "", "");
        if (name.equals(currentRoom.get())) {
            currentRoom.set(joinedRooms.isEmpty() ? "" : joinedRooms.get(Math.max(0, index - 1)).name);
        }
        requestRoomList();
    }

    public void sendChat(String text) {
        if (InputRules.chatLength(text) > InputRules.MAX_CHAT_LENGTH) {
            noticeListener.accept(InputRules.CHAT_ERROR);
            return;
        }
        if (!text.isBlank() && hasRoom()) send(Protocol.CHAT, currentRoom.get(), "", text);
    }

    public void sendEmoji(int toyId) {
        if (hasRoom()) send(Protocol.EMOJI, currentRoom.get(), "", String.valueOf(toyId));
    }

    public void requestFortune() {
        if (hasRoom()) send(Protocol.FORTUNE, currentRoom.get(), "", "");
    }

    /** 기계 상태 요청. room이 빈 문자열이면 나만의 기계. */
    public void requestMachine(String room) { send(Protocol.MACHINE, room, "", ""); }

    /** 집게를 x(0~1000)에 내린다. 결과는 clawListener로 온다. */
    public void playClaw(String room, int x) { send(Protocol.CLAW_PLAY, room, "", String.valueOf(x)); }

    public void startArrowGame() { startArrowGame(currentRoom.get()); }

    public void startArrowGame(String room) {
        if (roomsByName.containsKey(room)) send(Protocol.ARROW_START, room, "", "");
    }

    /** angle은 도 단위 (90 = 바로 위) */
    public void shootArrow(double angle) {
        shootArrow(currentRoom.get(), angle);
    }

    public void shootArrow(String room, double angle) {
        if (roomsByName.containsKey(room)) send(Protocol.ARROW_SHOOT, room, "", String.valueOf(Math.round(angle * 10)));
    }

    public void startTypingGame() { startTypingGame(currentRoom.get()); }

    public void startTypingGame(String room) {
        if (roomsByName.containsKey(room)) send(Protocol.TYPING_START, room, "", "");
    }

    public void sendTypingAnswer(String word) {
        sendTypingAnswer(currentRoom.get(), word);
    }

    public void sendTypingAnswer(String room, String word) {
        if (roomsByName.containsKey(room) && !word.isBlank()) send(Protocol.TYPING_ANSWER, room, "", word.trim());
    }

    public RoomState room(String name) { return roomsByName.get(name); }

    public boolean hasRoom() { return roomsByName.containsKey(currentRoom.get()); }

    private void send(String type, String room, String sender, String payload) {
        connection.send(new Message(type, room, sender, payload));
    }

    // ===================== 받기 =====================

    /** 서버 메시지 처리. 항상 JavaFX 화면 스레드에서 불린다. */
    public void handle(Message m) {
        List<Message> pending = pendingRooms.get(m.getRoom());
        if (pending != null && !m.getType().equals(Protocol.USER_LIST) && !m.getType().equals(Protocol.ERROR)) {
            pending.add(m);
            return;
        }
        switch (m.getType()) {
            case Protocol.LOGIN_OK -> {
                nickname = m.getSender();
                loginListener.accept(null);
            }
            case Protocol.LOGIN_FAIL -> loginListener.accept(m.getPayload());
            case Protocol.ROOM_LIST -> serverRooms.setAll(split(m.getPayload()));
            case Protocol.USER_LIST -> acceptRoom(m);
            case Protocol.CHAT -> add(m, Kind.CHAT, m.getPayload(), -1);
            case Protocol.SYSTEM -> add(m, Kind.SYSTEM, m.getPayload(), -1);
            case Protocol.FORTUNE -> add(m, Kind.FORTUNE, m.getPayload(), -1);
            case Protocol.EMOJI -> add(m, Kind.EMOJI, "", parseInt(m.getPayload()));
            case Protocol.CLAW_NEWS -> {
                int id = parseInt(m.getPayload());
                add(m, Kind.NEWS, "", id);
                if (!m.getSender().equals(nickname) && ToyCatalog.isValid(id)) {
                    noticeListener.accept(m.getSender() + "님이 " + ToyCatalog.withObject(ToyCatalog.get(id).name()) + " 뽑았어요!");
                }
            }
            case Protocol.CLAW_RESULT -> clawListener.accept(parseClaw(m.getPayload()));
            case Protocol.MACHINE -> {
                if (machineListener != null) {
                    machineListener.snapshot(m.getRoom(), split(m.getPayload()).stream().map(Session::parseDoll).toList());
                }
            }
            case Protocol.MACHINE_UPDATE -> {
                String[] parts = m.getPayload().split(";", 2);
                if (machineListener != null && parts.length == 2) {
                    machineListener.update(m.getRoom(), m.getSender(), parseInt(parts[0]), parseDoll(parts[1]));
                }
            }
            case Protocol.COLLECTION -> applyCollection(m.getPayload());
            case Protocol.ERROR -> {
                if (m.getRoom().isBlank()) {
                    // 방 이름을 생략한 기존 오류 응답에도 입장 요청을 재시도할 수 있게 한다.
                    pendingRooms.clear();
                    pendingSelection = null;
                } else if (pendingRooms.remove(m.getRoom()) != null && m.getRoom().equals(pendingSelection)) {
                    pendingSelection = null;
                }
                noticeListener.accept(m.getPayload());
            }
            default -> {
                if (m.getType().startsWith("ARROW_") || m.getType().startsWith("TYPING_")) gameListener.accept(m);
            }
        }
    }

    private void acceptRoom(Message m) {
        List<String> users = split(m.getPayload());
        if (pendingRooms.containsKey(m.getRoom())) {
            if (!users.contains(nickname)) return;
            List<Message> buffered = pendingRooms.remove(m.getRoom());
            RoomState room = new RoomState(m.getRoom());
            room.users.setAll(users);
            roomsByName.put(room.name, room);
            // 목록 선택 리스너가 바뀌기 전에 사용자가 요청한 방을 기억한다.
            String requested = pendingSelection;
            joinedRooms.add(room);
            pendingSelection = requested;
            if (room.name.equals(requested)) {
                currentRoom.set(room.name);
                pendingSelection = null;
            }
            buffered.forEach(this::handle);
        } else {
            withRoom(m, room -> room.users.setAll(users));
        }
    }

    private void add(Message m, Kind kind, String text, int toyId) {
        withRoom(m, r -> {
            r.items.add(new ChatItem(kind, m.getSender(), text, toyId,
                    m.getSender().equals(nickname), LocalTime.now()));
            if (!r.name.equals(currentRoom.get())) r.unread.set(r.unread.get() + 1);
        });
    }

    private void withRoom(Message m, Consumer<RoomState> action) {
        RoomState room = roomsByName.get(m.getRoom());
        if (room != null) action.accept(room);
    }

    /** 예) WIN:12:3:NEW  /  MISS:12  /  MISS:-1 */
    private static ClawResult parseClaw(String payload) {
        String[] p = payload.split(":");
        if (p.length >= 4 && p[0].equals("WIN")) {
            return new ClawResult(true, parseInt(p[1]), parseInt(p[2]), p[3].equals("NEW"));
        }
        return new ClawResult(false, p.length > 1 ? parseInt(p[1]) : -1, -1, false);
    }

    /** 예) 12:3:540:730 */
    private static MachineToy parseDoll(String text) {
        String[] p = text.split(":");
        return new MachineToy(parseInt(p[0]), parseInt(p[1]), parseInt(p[2]), parseInt(p[3]));
    }

    /** 예) 5:3:0x2,4x1 → 뽑기 5번, 성공 3번, 딸기 왁뿌볼 2개, 솜사탕 구름 1개 */
    private void applyCollection(String payload) {
        String[] p = payload.split(":", 3);
        if (p.length < 2) return;
        plays.set(parseInt(p[0]));
        wins.set(parseInt(p[1]));
        if (p.length > 2) {
            for (String item : split(p[2])) {
                String[] kc = item.split("x");
                int kind = parseInt(kc[0]);
                toyCounts.put(kind, kc.length > 1 ? parseInt(kc[1]) : 1);
                ownedToys.add(kind);
            }
        }
    }

    private static List<String> split(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return -1; }
    }
}
