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

public class Session {

    public enum Kind { CHAT, SYSTEM, EMOJI, NEWS, FORTUNE }

    public record ChatItem(Kind kind, String sender, String text, int toyId, boolean mine, LocalTime time) {}

    public record ClawResult(boolean win, int uid, int kind, boolean isNew) {}

    public record MachineToy(int uid, int kind, int x, int depth) {}

    public interface MachineListener {
        void snapshot(String room, java.util.List<MachineToy> toys);
        void update(String room, String by, int removedUid, MachineToy added);
    }

    public static class RoomState {
        public final String name;
        public final ObservableList<ChatItem> items = FXCollections.observableArrayList();
        public final ObservableList<String> users = FXCollections.observableArrayList();
        public final IntegerProperty unread = new SimpleIntegerProperty();

        RoomState(String name) { this.name = name; }
    }

    private final Connection connection;
    private String nickname;

    public final ObservableList<String> serverRooms = FXCollections.observableArrayList();

    public final ObservableList<RoomState> joinedRooms = FXCollections.observableArrayList();

    public final StringProperty currentRoom = new SimpleStringProperty("");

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
    private java.util.function.Predicate<String> roomRead = name -> name.equals(currentRoom.get());

    public Session(Connection connection) {
        this.connection = connection;
        currentRoom.addListener((o, before, after) -> pendingSelection = null);
    }

    public String nickname() { return nickname; }

    public void setClawListener(Consumer<ClawResult> l) { clawListener = l; }
    public void setMachineListener(MachineListener l) { machineListener = l; }

    public void setGameListener(Consumer<Message> l) { gameListener = l; }

    public void setNoticeListener(Consumer<String> l) { noticeListener = l; }

    public void setLoginListener(Consumer<String> l) { loginListener = l; }

    public void setRoomReadPredicate(java.util.function.Predicate<String> predicate) { roomRead = predicate; }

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
        sendChat(currentRoom.get(), text);
    }

    public void sendChat(String room, String text) {
        if (InputRules.chatLength(text) > InputRules.MAX_CHAT_LENGTH) {
            noticeListener.accept(InputRules.CHAT_ERROR);
            return;
        }
        if (!text.isBlank() && roomsByName.containsKey(room)) send(Protocol.CHAT, room, "", text);
    }

    public void sendEmoji(int toyId) {
        sendEmoji(currentRoom.get(), toyId);
    }

    public void sendEmoji(String room, int toyId) {
        if (roomsByName.containsKey(room)) send(Protocol.EMOJI, room, "", String.valueOf(toyId));
    }

    public void requestFortune() {
        requestFortune(currentRoom.get());
    }

    public void requestFortune(String room) {
        if (roomsByName.containsKey(room)) send(Protocol.FORTUNE, room, "", "");
    }

    public void requestMachine(String room) { send(Protocol.MACHINE, room, "", ""); }

    public void playClaw(String room, int x) { send(Protocol.CLAW_PLAY, room, "", String.valueOf(x)); }

    public void startArrowGame() { startArrowGame(currentRoom.get()); }

    public void startArrowGame(String room) {
        if (roomsByName.containsKey(room)) send(Protocol.ARROW_START, room, "", "");
    }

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

    public void handle(Message m) {
        // 입장 확인 전에 도착한 알림과 게임 메시지는 확인 후에 처리한다.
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

            // 목록 선택 리스너가 실행돼도 사용자가 마지막으로 요청한 방을 유지한다.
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
            if (!roomRead.test(r.name)) r.unread.set(r.unread.get() + 1);
        });
    }

    private void withRoom(Message m, Consumer<RoomState> action) {
        RoomState room = roomsByName.get(m.getRoom());
        if (room != null) action.accept(room);
    }

    private static ClawResult parseClaw(String payload) {
        String[] p = payload.split(":");
        if (p.length >= 4 && p[0].equals("WIN")) {
            return new ClawResult(true, parseInt(p[1]), parseInt(p[2]), p[3].equals("NEW"));
        }
        return new ClawResult(false, p.length > 1 ? parseInt(p[1]) : -1, -1, false);
    }

    private static MachineToy parseDoll(String text) {
        String[] p = text.split(":");
        return new MachineToy(parseInt(p[0]), parseInt(p[1]), parseInt(p[2]), parseInt(p[3]));
    }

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
