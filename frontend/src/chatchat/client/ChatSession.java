package chatchat.client;

import common.Message;
import common.Protocol;
import java.util.*;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** 서버 프로토콜과 접속/로그인/방 상태. 모든 공개 동작과 UI 콜백은 EDT에서 처리합니다. */
final class ChatSession {
    interface Listener {
        void changed();
        void reset();
        void message(String room, String sender, String text, boolean own, boolean notice);
    }

    static final String[] EMOJI_NAMES = {"웃음", "응원", "하트", "놀람", "휴식", "인사"};
    static final String[] EMOJI_TEXT = {"(•‿•)", "힘내요!", "♡", "!", "잠깐 쉬어요", "안녕하세요!"};
    private final Listener listener;
    private final Set<String> available = new TreeSet<>();
    private final Set<String> joined = new LinkedHashSet<>();
    private final Map<String, List<String>> members = new HashMap<>();
    private final Map<String, DollGameState> dollGames = new HashMap<>();
    private record GameRequest(String room, int id) { }
    private final Map<GameRequest, Timer> gameTimers = new HashMap<>();
    private ChatConnection connection;
    private Timer responseTimer;
    private boolean loggedIn;
    private boolean local;
    private String nickname = "";
    private String currentRoom;
    private String pendingJoin;
    private String status = "서버에 연결되지 않았어요.";

    ChatSession(Listener listener) { this.listener = listener; }
    String nickname() { return nickname; }
    String currentRoom() { return currentRoom; }
    String pendingJoin() { return pendingJoin; }
    String status() { return status; }
    boolean local() { return local; }
    boolean busy() { return local || connection != null; }
    boolean loggedIn() { return loggedIn; }
    boolean canSend() { return local || (loggedIn && currentRoom != null && joined.contains(currentRoom)); }
    Set<String> joinedRooms() { return Set.copyOf(joined); }
    List<String> rooms() {
        Set<String> combined = new TreeSet<>(available);
        combined.addAll(joined);
        return List.copyOf(combined);
    }
    List<String> currentMembers() { return members(currentRoom); }
    List<String> members(String room) { return members.getOrDefault(room, List.of()); }
    DollGameState dollGame(String room) { return dollGames.computeIfAbsent(room, key -> new DollGameState()); }
    boolean canPlayDolls(String room) { return loggedIn && joined.contains(room); }

    static boolean validName(String name, int maximum) {
        return !name.isBlank() && name.length() <= maximum
                && name.chars().noneMatch(c -> c == '|' || c == ',' || c == '\r' || c == '\n');
    }

    private void tell(String text) {
        status = text;
        listener.message(currentRoom, "안내", text, false, true);
        listener.changed();
    }

    void connect(String host, int port, String name) {
        if (busy()) { return; }
        if (!validName(name, 20)) {
            tell("닉네임은 1~20자이며 쉼표·파이프·줄바꿈을 사용할 수 없어요.");
            return;
        }
        if (host.isBlank() || port < 1 || port > 65535) {
            tell("서버 주소와 1~65535 사이의 포트를 입력하세요.");
            return;
        }
        clearState();
        nickname = name;
        listener.reset();
        connection = new ChatConnection(new ChatConnection.Listener() {
            private void dispatch(ChatConnection source, Consumer<ChatConnection> action) {
                SwingUtilities.invokeLater(() -> {
                    if (connection == source) { action.accept(source); }
                });
            }
            @Override public void connected(ChatConnection source) {
                dispatch(source, active -> {
                    status = "연결됨 · 로그인 확인 중";
                    waitForResponse(() -> fail("로그인 응답이 없어 연결을 종료했어요."));
                    active.send(new Message(Protocol.LOGIN, "", nickname, "").toLine());
                    listener.changed();
                });
            }
            @Override public void received(ChatConnection source, String line) {
                dispatch(source, active -> receive(line));
            }
            @Override public void disconnected(ChatConnection source, String reason) {
                dispatch(source, active -> fail(reason));
            }
        });
        status = "접속 중 · " + host + ":" + port;
        listener.changed();
        connection.connect(host, port);
    }

    private void receive(String line) {
        Message message = Message.parse(line);
        if (message == null) { tell("해석할 수 없는 서버 메시지를 받았어요."); return; }
        if (!loggedIn) {
            if (Protocol.LOGIN_OK.equals(message.getType())) {
                cancelTimer();
                loggedIn = true;
                nickname = message.getSender();
                status = "로그인 완료 · 방을 선택하거나 만들어주세요.";
                listener.changed();
            } else if (Protocol.LOGIN_FAIL.equals(message.getType()) || Protocol.ERROR.equals(message.getType())) {
                fail(message.getPayload());
            }
            return;
        }
        String room = message.getRoom();
        switch (message.getType()) {
            case Protocol.ROOM_LIST -> {
                available.clear();
                available.addAll(items(message.getPayload()));
                listener.changed();
            }
            case Protocol.USER_LIST -> {
                List<String> names = items(message.getPayload());
                // 방 입장 완료는 USER_LIST에 자신의 닉네임이 포함된 것으로 확인합니다.
                if (names.contains(nickname) && (joined.contains(room) || room.equals(pendingJoin))) {
                    joined.add(room);
                    available.add(room);
                    members.put(room, names);
                    if (room.equals(pendingJoin)) {
                        pendingJoin = null;
                        cancelTimer();
                        currentRoom = room;
                        status = room + "에 입장했어요.";
                        refreshRooms();
                    }
                    listener.changed();
                }
            }
            case Protocol.SYSTEM -> {
                if (joined.contains(room) || room.equals(pendingJoin)) {
                    listener.message(room, "안내", message.getPayload(), false, true);
                }
            }
            case Protocol.CHAT, Protocol.EMOJI, Protocol.FORTUNE -> {
                if (!joined.contains(room)) { return; }
                String text = message.getPayload();
                if (Protocol.EMOJI.equals(message.getType())) { text = emojiText(text); }
                if (Protocol.FORTUNE.equals(message.getType())) { text = "[오늘의 운세] " + text; }
                listener.message(room, message.getSender(), text, nickname.equals(message.getSender()), false);
            }
            case Protocol.DOLL_START, Protocol.DOLL_UPDATE, Protocol.DOLL_FAIL, Protocol.DOLL_END -> handleDollMessage(message);
            case Protocol.ERROR -> {
                if (pendingJoin != null && (room.isEmpty() || room.equals(pendingJoin))) {
                    pendingJoin = null;
                    cancelTimer();
                }
                if (!room.isEmpty() && dollGames.containsKey(room)) {
                    cancelGameRequest(room, -1);
                    dollGames.get(room).startFailed(message.getPayload());
                }
                status = message.getPayload();
                listener.message(room.isEmpty() ? currentRoom : room, "안내", status, false, true);
                listener.changed();
            }
            default -> tell("아직 지원하지 않는 서버 메시지: " + message.getType());
        }
    }

    private static List<String> items(String payload) {
        return payload.isEmpty() ? List.of() : List.of(payload.split(",", -1));
    }

    private static String emojiText(String code) {
        try {
            int index = Integer.parseInt(code) - 1;
            if (index >= 0 && index < EMOJI_NAMES.length) {
                return "[이모티콘 " + code + " · " + EMOJI_NAMES[index] + "] " + EMOJI_TEXT[index];
            }
        } catch (NumberFormatException ignored) { }
        return "[이모티콘 #" + code + "]";
    }

    void join(String room) {
        if (!loggedIn || pendingJoin != null) { return; }
        room = room.strip();
        if (!validName(room, 30)) {
            tell("방 이름은 1~30자이며 쉼표·파이프·줄바꿈을 사용할 수 없어요.");
            return;
        }
        if (joined.contains(room)) { select(room); return; }
        pendingJoin = room;
        status = room + " 입장 확인 중";
        waitForResponse(() -> {
            // 확인되지 않은 방은 보내기 버튼을 활성화하지 않습니다.
            String timedOutRoom = pendingJoin;
            pendingJoin = null;
            if (timedOutRoom != null) {
                // 늦게 완료된 입장으로 유령 참여가 남지 않도록 같은 소켓에서 퇴장을 순서대로 보냅니다.
                send(Protocol.ROOM_EXIT, timedOutRoom, "");
                refreshRooms();
            }
            tell("방 입장 응답을 받지 못했어요. 다시 시도해주세요.");
        });
        send(Protocol.ROOM_JOIN, room, "");
        listener.changed();
    }

    void select(String room) {
        if (joined.contains(room)) {
            currentRoom = room;
            status = room + "에서 대화 중";
            listener.changed();
        }
    }

    void leave() {
        if (!loggedIn || currentRoom == null || pendingJoin != null) { return; }
        String room = currentRoom;
        send(Protocol.ROOM_EXIT, room, "");
        joined.remove(room);
        members.remove(room);
        cancelGameRoom(room);
        dollGames.remove(room);
        currentRoom = joined.stream().findFirst().orElse(null);
        status = room + "에서 나왔어요.";
        // ROOM_EXIT_ACK가 없으므로 순서가 보장되는 같은 연결에서 목록을 다시 요청합니다.
        refreshRooms();
        listener.changed();
    }

    void refreshRooms() {
        if (loggedIn) { send(Protocol.ROOM_LIST, "", ""); }
    }

    void chat(String text) {
        if (!canSend() || text.isBlank()) { return; }
        text = text.strip();
        if (local) { listener.message(currentRoom, nickname, text, true, false); }
        else { send(Protocol.CHAT, currentRoom, text); }
    }

    void emoji(int code) {
        if (!canSend() || code < 1 || code > EMOJI_NAMES.length) { return; }
        if (local) { listener.message(currentRoom, nickname, emojiText(String.valueOf(code)), true, false); }
        else { send(Protocol.EMOJI, currentRoom, String.valueOf(code)); }
    }

    void fortune() {
        if (loggedIn && canSend()) { send(Protocol.FORTUNE, currentRoom, ""); }
    }

    void startDolls(String room) {
        if (!canPlayDolls(room)) { return; }
        DollGameState game = dollGame(room);
        if (game.active() || game.starting()) { return; }
        if (members(room).size() < 2) { tell("인형뺏기는 같은 방에 2명 이상 있어야 시작할 수 있어요."); return; }
        game.startingRequest();
        waitGameRequest(room, -1);
        send(Protocol.DOLL_START, room, "");
        listener.changed();
    }

    void grabDoll(String room, int id) {
        if (!canPlayDolls(room) || !dollGame(room).request(id)) { return; }
        waitGameRequest(room, id);
        send(Protocol.DOLL_GRAB, room, String.valueOf(id));
        listener.changed();
    }

    private void handleDollMessage(Message message) {
        String room = message.getRoom();
        if (!joined.contains(room) && !room.equals(pendingJoin)) { return; }
        DollGameState game = dollGame(room);
        try {
            switch (message.getType()) {
                case Protocol.DOLL_START -> {
                    if (!game.start(message.getPayload(), members(room))) {
                        tell("인형 진열장 정보를 해석할 수 없어요.");
                        return;
                    }
                    cancelGameRoom(room);
                    listener.message(room, "안내", "인형뺏기 시작! 게임 버튼에서 진열장을 열어보세요.", false, true);
                }
                case Protocol.DOLL_UPDATE -> {
                    int id = Integer.parseInt(message.getPayload().trim());
                    if (id < 0) { return; }
                    game.update(id, message.getSender());
                    cancelGameRequest(room, id);
                }
                case Protocol.DOLL_FAIL -> {
                    int id = Integer.parseInt(message.getPayload().trim());
                    game.failed(id);
                    cancelGameRequest(room, id);
                }
                case Protocol.DOLL_END -> {
                    if (!game.end(message.getSender(), message.getPayload())) {
                        tell("게임 결과를 해석할 수 없어요.");
                        return;
                    }
                    cancelGameRoom(room);
                    listener.message(room, "안내", "인형뺏기 종료 · " + game.status(), false, true);
                }
                default -> { }
            }
        } catch (NumberFormatException exception) {
            status = "올바르지 않은 인형 번호를 받았어요.";
        }
        listener.changed();
    }

    private void waitGameRequest(String room, int id) {
        GameRequest key = new GameRequest(room, id);
        cancelGameRequest(room, id);
        Timer timer = new Timer(8000, event -> {
            gameTimers.remove(key);
            DollGameState game = dollGames.get(room);
            if (game != null) { game.timeout(id); listener.changed(); }
        });
        timer.setRepeats(false);
        gameTimers.put(key, timer);
        timer.start();
    }

    private void cancelGameRequest(String room, int id) {
        Timer timer = gameTimers.remove(new GameRequest(room, id));
        if (timer != null) { timer.stop(); }
    }

    private void cancelGameRoom(String room) {
        for (GameRequest request : List.copyOf(gameTimers.keySet())) {
            if (request.room().equals(room)) { cancelGameRequest(room, request.id()); }
        }
    }

    private void send(String type, String room, String payload) {
        if (connection != null) {
            // 발신자는 서버가 확정합니다. 클라이언트에서 신뢰할 이름을 끼워 넣지 않습니다.
            connection.send(new Message(type, room, "", payload).toLine());
        }
    }

    void startLocal(String name) {
        if (busy()) { return; }
        if (!validName(name, 20)) { tell("닉네임은 1~20자이며 쉼표·파이프·줄바꿈을 사용할 수 없어요."); return; }
        clearState();
        nickname = name;
        local = true;
        currentRoom = "로컬 연습";
        listener.reset();
        status = "로컬 연습 · 내 화면에만 표시돼요.";
        listener.changed();
    }

    void close() { fail("연결을 종료했어요."); }

    private void fail(String reason) {
        ChatConnection previous = connection;
        connection = null;
        clearState();
        if (previous != null) { previous.close(); }
        tell(reason);
    }

    private void clearState() {
        cancelTimer();
        loggedIn = false;
        local = false;
        currentRoom = null;
        pendingJoin = null;
        available.clear();
        joined.clear();
        members.clear();
        gameTimers.values().forEach(Timer::stop);
        gameTimers.clear();
        dollGames.clear();
    }

    private void waitForResponse(Runnable timeout) {
        cancelTimer();
        responseTimer = new Timer(8000, event -> timeout.run());
        responseTimer.setRepeats(false);
        responseTimer.start();
    }

    private void cancelTimer() {
        if (responseTimer != null) { responseTimer.stop(); responseTimer = null; }
    }
}
