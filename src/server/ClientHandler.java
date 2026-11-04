package server;

import common.Message;
import common.Protocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 접속한 사용자 한 명을 담당하는 스레드.
 * 소켓에서 한 줄씩 읽어 종류(type)에 따라 처리한다.
 *
 * 중요: 보낸사람(sender)은 클라이언트가 보낸 값을 믿지 않고, 로그인한 닉네임으로 서버가 채운다.
 */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private final ChatServer server;
    private BufferedReader in;
    private PrintWriter out;
    private String nickname;                                   // 로그인 전에는 null
    private final Set<String> joinedRooms = ConcurrentHashMap.newKeySet();

    public ClientHandler(Socket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            // 한글이 깨지지 않도록 반드시 UTF-8로 읽고 쓴다 (프론트엔드도 똑같이 UTF-8로 맞출 것)
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            String line;
            while ((line = in.readLine()) != null) {             // 상대가 연결을 끊으면 null
                Message msg = Message.parse(line);
                if (msg == null) continue;
                ChatServer.log("받음 <- " + (nickname == null ? "?" : nickname) + " : " + line);
                handle(msg);
            }
        } catch (IOException e) {
            ChatServer.log("연결 끊김: " + nickname + " (" + e.getMessage() + ")");
        } finally {
            cleanup();
        }
    }

    /** 메시지 종류별로 처리한다. 새 기능을 만들면 여기에 case를 추가한다. */
    private void handle(Message msg) {
        if (nickname == null && !msg.getType().equals(Protocol.LOGIN)) {
            send(new Message(Protocol.ERROR, "", "", "먼저 로그인하세요."));
            return;
        }
        switch (msg.getType()) {
            case Protocol.LOGIN -> handleLogin(msg);
            case Protocol.ROOM_LIST -> send(new Message(Protocol.ROOM_LIST, "", "", server.getRoomManager().roomNames()));
            case Protocol.ROOM_JOIN -> handleJoin(msg.getRoom());
            case Protocol.ROOM_EXIT -> handleExit(msg.getRoom());
            case Protocol.CHAT, Protocol.EMOJI -> handleRoomMessage(msg);
            case Protocol.FORTUNE -> handleFortune(msg.getRoom());
            default -> send(new Message(Protocol.ERROR, "", "", "알 수 없는 메시지 종류: " + msg.getType()));
        }
    }

    private void handleLogin(Message msg) {
        String name = msg.getSender().trim();
        if (nickname != null) {
            send(new Message(Protocol.LOGIN_FAIL, "", "", "이미 로그인했습니다."));
        } else if (name.isEmpty() || name.contains(",")) {
            send(new Message(Protocol.LOGIN_FAIL, "", "", "닉네임이 올바르지 않습니다."));
        } else if (!server.registerUser(name, this)) {
            send(new Message(Protocol.LOGIN_FAIL, "", "", "이미 사용 중인 닉네임입니다."));
        } else {
            nickname = name;
            send(new Message(Protocol.LOGIN_OK, "", nickname, ""));
            send(new Message(Protocol.ROOM_LIST, "", "", server.getRoomManager().roomNames()));
        }
    }

    private void handleJoin(String roomName) {
        roomName = roomName.trim();
        if (roomName.isEmpty() || roomName.contains(",")) {
            send(new Message(Protocol.ERROR, "", "", "방 이름이 올바르지 않습니다."));
            return;
        }
        if (!joinedRooms.add(roomName)) return;                 // 이미 들어가 있는 방
        Room room = server.getRoomManager().join(roomName, this);
        room.broadcast(new Message(Protocol.SYSTEM, roomName, "", nickname + "님이 입장했습니다."));
        room.broadcast(new Message(Protocol.USER_LIST, roomName, "", room.memberNames()));
    }

    private void handleExit(String roomName) {
        if (!joinedRooms.remove(roomName)) return;
        Room room = server.getRoomManager().leave(roomName, this);
        if (room != null && !room.isEmpty()) {
            room.broadcast(new Message(Protocol.SYSTEM, roomName, "", nickname + "님이 나갔습니다."));
            room.broadcast(new Message(Protocol.USER_LIST, roomName, "", room.memberNames()));
        }
    }

    private void handleRoomMessage(Message msg) {
        Room room = server.getRoomManager().get(msg.getRoom());
        if (room == null || !room.contains(this)) {
            send(new Message(Protocol.ERROR, "", "", "참여하지 않은 방입니다: " + msg.getRoom()));
            return;
        }
        // sender는 서버가 아는 닉네임으로 덮어쓴다
        room.broadcast(new Message(msg.getType(), msg.getRoom(), nickname, msg.getPayload()));
    }

    private void handleFortune(String roomName) {
        Room room = server.getRoomManager().get(roomName);
        if (room == null || !room.contains(this)) {
            send(new Message(Protocol.ERROR, "", "", "참여하지 않은 방입니다: " + roomName));
            return;
        }
        room.broadcast(new Message(Protocol.FORTUNE, roomName, nickname, FortuneService.todayFortune(nickname)));
    }

    /** 이 사용자에게 한 줄 보낸다. 여러 스레드가 동시에 부를 수 있어서 synchronized. */
    public synchronized void send(Message message) {
        if (out != null) out.println(message.toLine());
    }

    public String getNickname() { return nickname; }

    /** 연결이 끊기면 들어가 있던 방에서 모두 나가고, 닉네임 등록을 지운다. */
    private void cleanup() {
        for (String roomName : Set.copyOf(joinedRooms)) {
            handleExit(roomName);
        }
        server.unregisterUser(nickname);
        try { socket.close(); } catch (IOException ignored) {}
        ChatServer.log("정리 완료: " + nickname);
    }
}
