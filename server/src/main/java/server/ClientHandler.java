package server;

import common.Message;
import common.Protocol;
import common.InputRules;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 접속한 사용자 한 명을 담당하는 스레드.
 * 소켓에서 한 줄씩 읽어 종류(type)에 따라 처리한다.
 *
 * 중요: 보낸사람(sender)은 클라이언트가 보낸 값을 믿지 않고, 로그인한 닉네임으로 서버가 채운다.
 */
public class ClientHandler implements Runnable {
    private static final int SEND_QUEUE_CAPACITY = 256;
    private final Socket socket;
    private final ChatServer server;
    private BufferedReader in;
    private BufferedWriter out;
    private final BlockingQueue<String> outgoing = new ArrayBlockingQueue<>(SEND_QUEUE_CAPACITY);
    private final AtomicBoolean closing = new AtomicBoolean();
    private volatile Thread writerThread;
    private boolean skipLineFeed;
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
            out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            writerThread = new Thread(this::writeMessages, "client-writer-" + socket.getPort());
            writerThread.start();

            String line;
            while (!closing.get() && (line = readLine()) != null) {
                Message msg = Message.parse(line);
                if (msg == null) continue;
                ChatServer.log("받음 <- " + (nickname == null ? "?" : nickname) + " : " + line);
                handle(msg);
            }
        } catch (IOException e) {
            ChatServer.log("연결 끊김: " + nickname + " (" + e.getMessage() + ")");
        } finally {
            closeConnection();
            cleanup();
        }
    }

    /** 줄바꿈이 오기 전에도 한도를 검사해 입력 버퍼의 크기를 제한한다. */
    private String readLine() throws IOException {
        StringBuilder line = new StringBuilder();
        int value;
        while ((value = in.read()) != -1) {
            if (skipLineFeed) {
                skipLineFeed = false;
                if (value == '\n') continue;
            }
            if (value == '\n') return line.toString();
            if (value == '\r') {
                skipLineFeed = true;
                return line.toString();
            }
            if (line.length() == InputRules.MAX_LINE_LENGTH) {
                throw new IOException("메시지 한 줄은 " + InputRules.MAX_LINE_LENGTH + "자를 넘을 수 없습니다.");
            }
            line.append((char) value);
        }
        return line.isEmpty() ? null : line.toString();
    }

    private void writeMessages() {
        try {
            while (!closing.get()) {
                String line = outgoing.take();
                out.write(line);
                out.newLine();
                out.flush();
            }
        } catch (IOException e) {
            ChatServer.log("전송 실패: " + nickname);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            closeConnection();
        }
    }

    private void closeConnection() {
        if (!closing.compareAndSet(false, true)) return;
        try { socket.close(); } catch (IOException ignored) {}
        if (writerThread != null) writerThread.interrupt();
        outgoing.clear();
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
            case Protocol.CHAT -> handleRoomMessage(msg);
            case Protocol.EMOJI -> handleEmoji(msg);
            case Protocol.FORTUNE -> handleFortune(msg.getRoom());
            case Protocol.MACHINE -> handleMachine(msg.getRoom());
            case Protocol.CLAW_PLAY -> handleClawPlay(msg.getRoom(), msg.getPayload());
            case Protocol.COLLECTION -> sendCollection();
            case Protocol.TYPING_START -> handleTypingStart(msg.getRoom());
            case Protocol.ARROW_START -> handleArrowStart(msg.getRoom());
            case Protocol.ARROW_SHOOT -> handleArrowShoot(msg.getRoom(), msg.getPayload());
            case Protocol.TYPING_ANSWER -> handleTypingAnswer(msg.getRoom(), msg.getPayload());
            default -> send(new Message(Protocol.ERROR, "", "", "알 수 없는 메시지 종류: " + msg.getType()));
        }
    }

    private void handleLogin(Message msg) {
        String name = msg.getSender().trim();
        if (nickname != null) {
            send(new Message(Protocol.LOGIN_FAIL, "", "", "이미 로그인했습니다."));
        } else if (!InputRules.isValidNickname(name)) {
            send(new Message(Protocol.LOGIN_FAIL, "", "", InputRules.NICKNAME_ERROR));
        } else if (!server.registerUser(name, this)) {
            send(new Message(Protocol.LOGIN_FAIL, "", "", "이미 사용 중인 닉네임입니다."));
        } else {
            nickname = name;
            send(new Message(Protocol.LOGIN_OK, "", nickname, ""));
            send(new Message(Protocol.ROOM_LIST, "", "", server.getRoomManager().roomNames()));
            sendCollection();
        }
    }

    private void handleJoin(String roomName) {
        roomName = roomName.trim();
        if (!InputRules.isValidRoomName(roomName)) {
            send(new Message(Protocol.ERROR, "", "", InputRules.ROOM_NAME_ERROR));
            return;
        }
        if (!joinedRooms.add(roomName)) {
            Room room = server.getRoomManager().get(roomName);
            if (room != null) send(new Message(Protocol.USER_LIST, roomName, "", room.memberNames()));
            return;
        }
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
        Room room = myRoom(msg.getRoom());
        if (room == null) return;
        if (!InputRules.isValidChat(msg.getPayload())) {
            send(new Message(Protocol.ERROR, msg.getRoom(), "", InputRules.CHAT_ERROR));
            return;
        }
        // sender는 서버가 아는 닉네임으로 덮어쓴다
        room.broadcast(new Message(msg.getType(), msg.getRoom(), nickname, msg.getPayload()));
    }

    private void handleFortune(String roomName) {
        Room room = myRoom(roomName);
        if (room == null) return;
        room.broadcast(new Message(Protocol.FORTUNE, roomName, nickname, FortuneService.todayFortune(nickname)));
    }

    /** 참여 중인 방을 돌려준다. 아니면 오류를 보내고 null. */
    private Room myRoom(String roomName) {
        Room room = server.getRoomManager().get(roomName);
        if (room == null || !room.contains(this)) {
            send(new Message(Protocol.ERROR, "", "", "참여하지 않은 방입니다: " + roomName));
            return null;
        }
        return room;
    }

    /** 이모티콘은 내 도감에 있는 왁뿌볼 번호만 보낼 수 있다. */
    private void handleEmoji(Message msg) {
        Room room = myRoom(msg.getRoom());
        if (room == null) return;
        int toyId;
        try {
            toyId = Integer.parseInt(msg.getPayload().trim());
        } catch (NumberFormatException e) {
            send(new Message(Protocol.ERROR, msg.getRoom(), "", "이모티콘 번호가 올바르지 않습니다."));
            return;
        }
        if (!server.getCollections().owns(nickname, toyId)) {
            send(new Message(Protocol.ERROR, msg.getRoom(), "", "아직 뽑지 않은 왁뿌볼은 이모티콘으로 쓸 수 없습니다."));
            return;
        }
        room.broadcast(new Message(Protocol.EMOJI, msg.getRoom(), nickname, String.valueOf(toyId)));
    }

    // ===== 왁뿌 뽑기 =====

    /** 방에 안 들어가 있을 때 쓰는 나만의 기계 */
    private ClawMachine personalMachine;
    private long lastClawAt = 0;   // 마지막으로 뽑은 시각 (연타 방지). 이 스레드만 쓴다.

    /** 방이름이 있으면 그 방의 공용 기계, 비어 있으면 나만의 기계. 참여하지 않은 방이면 null. */
    private ClawMachine machineFor(String roomName) {
        if (roomName == null || roomName.isBlank()) {
            if (personalMachine == null) personalMachine = new ClawMachine(new java.util.Random());
            return personalMachine;
        }
        Room room = myRoom(roomName);
        return room == null ? null : room.getClawMachine();
    }

    private void handleMachine(String roomName) {
        ClawMachine machine = machineFor(roomName);
        if (machine != null) send(new Message(Protocol.MACHINE, roomName, "", machine.encode()));
    }

    private void handleClawPlay(String roomName, String payload) {
        ClawMachine machine = machineFor(roomName);
        if (machine == null) return;
        int clawX;
        try {
            clawX = Integer.parseInt(payload.trim());
        } catch (NumberFormatException e) {
            send(new Message(Protocol.ERROR, roomName, "", "집게 위치가 올바르지 않습니다."));
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastClawAt < COOLDOWN_MS) {
            send(new Message(Protocol.ERROR, roomName, "", "잠시 후 다시 뽑을 수 있습니다."));
            return;
        }
        lastClawAt = now;

        ClawMachine.Outcome outcome = machine.play(Math.max(0, Math.min(1000, clawX)));
        if (!outcome.win()) {
            server.getCollections().recordPlay(nickname, -1);
            int uid = outcome.touched() == null ? -1 : outcome.touched().uid();
            send(new Message(Protocol.CLAW_RESULT, roomName, nickname, "MISS:" + uid));
            sendCollection();
            return;
        }
        int kind = outcome.touched().kind();
        boolean isNew = server.getCollections().recordPlay(nickname, kind);
        send(new Message(Protocol.CLAW_RESULT, roomName, nickname,
                "WIN:" + outcome.touched().uid() + ":" + kind + ":" + (isNew ? "NEW" : "DUP")));
        sendCollection();

        String update = outcome.touched().uid() + ";" + outcome.added().encode();
        Room room = roomName.isBlank() ? null : server.getRoomManager().get(roomName);
        if (room != null) {
            // 같은 기계를 보는 모두에게 왁뿌볼이 바뀐 것을 알리고, 획득 소식을 채팅에 띄운다
            room.broadcast(new Message(Protocol.MACHINE_UPDATE, roomName, nickname, update));
            room.broadcast(new Message(Protocol.CLAW_NEWS, roomName, nickname, String.valueOf(kind)));
        } else {
            send(new Message(Protocol.MACHINE_UPDATE, roomName, nickname, update));
        }
    }

    /** 같은 사람이 너무 빨리 연속으로 뽑지 못하게 하는 간격 (클라이언트 연출은 약 4초) */
    private static final long COOLDOWN_MS = Long.getLong("claw.cooldown", 2000L);

    private void sendCollection() {
        send(new Message(Protocol.COLLECTION, "", nickname, server.getCollections().encode(nickname)));
    }

    // ===== 화살 표적 게임 =====

    private void handleArrowStart(String roomName) {
        Room room = myRoom(roomName);
        if (room == null) return;
        if (room.startArrowGame(nickname) == null) {         // 시작 알림은 ArrowGame.start()가 보낸다
            String reason = room.isGameRunning()
                    ? "이미 게임이 진행 중입니다."
                    : ArrowGame.MIN_PLAYERS + "명 이상 있어야 시작할 수 있습니다.";
            send(new Message(Protocol.ERROR, roomName, "", reason));
        }
    }

    private void handleArrowShoot(String roomName, String payload) {
        Room room = myRoom(roomName);
        if (room == null) return;
        ArrowGame game = room.getArrowGame();
        int angle;
        try {
            angle = Integer.parseInt(payload.trim());
        } catch (NumberFormatException e) {
            send(new Message(Protocol.ERROR, roomName, "", "각도가 올바르지 않습니다."));
            return;
        }
        if (game == null) {
            send(new Message(Protocol.ERROR, roomName, "", "진행 중인 화살 게임이 없습니다."));
            return;
        }
        game.shoot(this, angle);
    }

    // ===== 왁스 깨기 타자 퀴즈 =====

    private void handleTypingStart(String roomName) {
        Room room = myRoom(roomName);
        if (room == null) return;
        if (room.startTypingGame(nickname) == null) {       // 시작 알림은 TypingGame.start()가 보낸다
            String reason = room.isGameRunning()
                    ? "이미 게임이 진행 중입니다."
                    : TypingGame.MIN_PLAYERS + "명 이상 있어야 시작할 수 있습니다.";
            send(new Message(Protocol.ERROR, roomName, "", reason));
        }
    }

    private void handleTypingAnswer(String roomName, String typed) {
        Room room = myRoom(roomName);
        if (room == null) return;
        TypingGame game = room.getTypingGame();
        if (game == null) {
            send(new Message(Protocol.TYPING_WRONG, roomName, "", typed));
            return;
        }
        game.answer(this, typed);
    }

    /** 방송 중 느린 수신자를 기다리지 않으며, 큐가 가득 차면 읽기 스레드에서 연결을 정리한다. */
    public void send(Message message) {
        if (!closing.get() && !outgoing.offer(message.toLine())) closeConnection();
    }

    public String getNickname() { return nickname; }

    /** 연결이 끊기면 들어가 있던 방에서 모두 나가고, 닉네임 등록을 지운다. */
    private void cleanup() {
        for (String roomName : Set.copyOf(joinedRooms)) {
            handleExit(roomName);
        }
        server.unregisterUser(nickname);
        ChatServer.log("정리 완료: " + nickname);
    }
}
