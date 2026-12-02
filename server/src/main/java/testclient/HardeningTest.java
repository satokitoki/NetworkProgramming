package testclient;

import common.InputRules;
import common.Message;
import common.Protocol;
import server.ChatServer;
import server.ClientHandler;
import server.Room;
import server.RoomManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** 입력 경계값, 방 입퇴장 경합, 막힌 전송 경로를 실제 서버와 함께 검증한다. */
public class HardeningTest {
    private static void check(boolean value, String message) {
        SmokeTest.check(value, message);
    }

    private static void await(BooleanSupplier condition, String message) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) throw new AssertionError(message);
            Thread.sleep(10);
        }
        check(true, message);
    }

    private static void rules() {
        check(InputRules.isValidNickname("한글_Ab09ㅇ"), "한글·영문·숫자·밑줄 허용");
        check(InputRules.isValidNickname("가".repeat(12)) && !InputRules.isValidNickname("가".repeat(13)), "닉네임 12자 경계");
        check(InputRules.isValidRoomName("A".repeat(20)) && !InputRules.isValidRoomName("A".repeat(21)), "방 이름 20자 경계");
        for (String value : new String[]{"", "a:b", "a,b", "a|b", "a b", "a\nb", "a\rb", "a-b"}) {
            check(!InputRules.isValidNickname(value) && !InputRules.isValidRoomName(value), "금지 문자 또는 빈 이름 거부");
        }
        check(InputRules.chatLength("😀".repeat(200)) == 200, "이모지는 코드 포인트 단위로 계산");
    }

    private static void protocol(int port) throws Exception {
        try (SmokeTest.Bot user = new SmokeTest.Bot(port)) {
            for (String name : new String[]{"a:b", "가".repeat(13), "공백 이름"}) {
                user.send(Protocol.LOGIN, "", name, "");
                user.expect(Protocol.LOGIN_FAIL);
            }
            user.send(Protocol.LOGIN, "", "가".repeat(12), "");
            user.expect(Protocol.LOGIN_OK);
            for (String name : new String[]{"x:y", "A".repeat(21), "공백 방"}) {
                user.send(Protocol.ROOM_JOIN, name, "", "");
                user.expect(Protocol.ERROR);
            }
            String room = "A".repeat(20);
            user.send(Protocol.ROOM_JOIN, room, "", "");
            check(user.expect(Protocol.USER_LIST).getRoom().equals(room), "20자 방 입장 승인");
            user.send(Protocol.ROOM_JOIN, room, "", "");
            user.expect(Protocol.USER_LIST);
            check(true, "중복 입장 요청에도 참여 상태 확인");
            for (String payload : new String[]{"가".repeat(200), "😀".repeat(200), "본문에 | 포함"}) {
                user.send(Protocol.CHAT, room, "", payload);
                check(user.expect(Protocol.CHAT).getPayload().equals(payload), "200자 경계와 본문 구분 문자 보존");
            }
            user.send(Protocol.CHAT, room, "", "a".repeat(201));
            user.expect(Protocol.ERROR);
            user.send(Protocol.CHAT, room, "", "정상 메시지");
            check(user.expect(Protocol.CHAT).getPayload().equals("정상 메시지"), "긴 채팅 거절 후 연결 유지");
            String prefix = "UNKNOWN|||";
            user.out.println(prefix + "x".repeat(InputRules.MAX_LINE_LENGTH - prefix.length()));
            user.expect(Protocol.ERROR);
            user.send(Protocol.ROOM_LIST, "", "", "");
            user.expect(Protocol.ROOM_LIST);
            check(true, "수신 2000자 경계에서 연결 유지");
        }
        try (Socket oversized = new Socket("localhost", port)) {
            oversized.setSoTimeout(4000);
            oversized.getOutputStream().write("x".repeat(InputRules.MAX_LINE_LENGTH + 1).getBytes(StandardCharsets.UTF_8));
            oversized.getOutputStream().flush();
            check(oversized.getInputStream().read() == -1, "줄바꿈 없는 2001자 입력도 즉시 연결 종료");
        }
    }

    private static void roomRace(ChatServer server) throws Exception {
        RoomManager rooms = new RoomManager();
        ClientHandler leaving = new ClientHandler(new Socket(), server);
        ClientHandler joining = new ClientHandler(new Socket(), server);
        var workers = Executors.newFixedThreadPool(2);
        try {
            for (int i = 0; i < 1000; i++) {
                rooms.join("Race", leaving);
                CountDownLatch start = new CountDownLatch(1);
                var joined = workers.submit(() -> { start.await(); return rooms.join("Race", joining); });
                var left = workers.submit(() -> { start.await(); return rooms.leave("Race", leaving); });
                start.countDown();
                Room room = joined.get(3, TimeUnit.SECONDS);
                left.get(3, TimeUnit.SECONDS);
                if (rooms.get("Race") != room || !room.contains(joining)) {
                    throw new AssertionError("참여자가 있는 방이 제거됐습니다.");
                }
                rooms.leave("Race", joining);
            }
        } finally {
            workers.shutdownNow();
        }
        check(true, "동시 입장·마지막 퇴장 1000회에서 방 일관성 유지");
    }

    /** 운영체제 버퍼 크기에 의존하지 않고 전송이 막히거나 실패한 소켓을 재현한다. */
    private static final class TestSocket extends Socket {
        private final PipedInputStream incoming = new PipedInputStream();
        private final PipedOutputStream requests = new PipedOutputStream(incoming);
        private final CountDownLatch writing = new CountDownLatch(1);
        private final CountDownLatch closed = new CountDownLatch(1);
        private final boolean failWrites;

        TestSocket(boolean failWrites) throws IOException { this.failWrites = failWrites; }

        @Override public InputStream getInputStream() { return incoming; }

        @Override public OutputStream getOutputStream() {
            return new OutputStream() {
                @Override public void write(int value) throws IOException {
                    writing.countDown();
                    if (failWrites) throw new IOException("전송 실패 재현");
                    try { closed.await(); }
                    catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                    throw new IOException("연결 종료");
                }
            };
        }

        void request(String type, String room, String name) throws IOException {
            requests.write((new Message(type, room, name, "").toLine() + "\n").getBytes(StandardCharsets.UTF_8));
            requests.flush();
        }

        @Override public synchronized void close() throws IOException {
            closed.countDown();
            incoming.close();
            requests.close();
        }

        @Override public boolean isClosed() { return closed.getCount() == 0; }
    }

    private static void slowReceiver(ChatServer server, int port) throws Exception {
        try (TestSocket slow = new TestSocket(false); SmokeTest.Bot healthy = new SmokeTest.Bot(port)) {
            ClientHandler handler = new ClientHandler(slow, server);
            Thread reader = new Thread(handler, "slow-reader-test");
            reader.start();
            slow.request(Protocol.LOGIN, "", "Slow");
            check(slow.writing.await(3, TimeUnit.SECONDS), "느린 사용자의 실제 전송 정지 재현");
            slow.request(Protocol.ROOM_JOIN, "QueueRoom", "");
            healthy.send(Protocol.LOGIN, "", "Healthy", "");
            healthy.expect(Protocol.LOGIN_OK);
            healthy.send(Protocol.ROOM_JOIN, "QueueRoom", "", "");
            await(() -> server.getRoomManager().get("QueueRoom") != null
                    && server.getRoomManager().get("QueueRoom").memberCount() == 2, "같은 방에 느린 사용자와 정상 사용자 입장");
            for (int i = 0; i < 300 && !slow.isClosed(); i++) {
                String payload = "queue" + i;
                healthy.send(Protocol.CHAT, "QueueRoom", "", payload);
                if (!healthy.expect(Protocol.CHAT).getPayload().equals(payload)) throw new AssertionError("전송 순서 오류");
            }
            await(slow::isClosed, "큐 초과 시 느린 사용자만 연결 종료");
            reader.join(4000);
            check(!reader.isAlive(), "느린 사용자의 읽기 스레드 정리");
            await(() -> server.getRoomManager().get("QueueRoom").memberCount() == 1, "느린 사용자 방 참여 상태 정리");
            healthy.send(Protocol.CHAT, "QueueRoom", "", "계속 채팅");
            check(healthy.expect(Protocol.CHAT).getPayload().equals("계속 채팅"), "정상 사용자는 계속 채팅 가능");
        }
    }

    private static void failedWriter(ChatServer server, int port) throws Exception {
        try (TestSocket failed = new TestSocket(true)) {
            Thread reader = new Thread(new ClientHandler(failed, server), "failed-writer-test");
            reader.start();
            failed.request(Protocol.LOGIN, "", "WriteFail");
            await(failed::isClosed, "전송 IOException으로 연결 종료");
            reader.join(4000);
            check(!reader.isAlive(), "전송 실패 시 읽기 스레드 정리");
            try (SmokeTest.Bot retry = new SmokeTest.Bot(port)) {
                retry.send(Protocol.LOGIN, "", "WriteFail", "");
                retry.expect(Protocol.LOGIN_OK);
                check(true, "실패한 연결의 닉네임 등록 정리");
            }
        }
    }

    public static void main(String[] args) throws Exception {
        rules();
        System.setProperty("collection.file", Files.createTempDirectory("hardening-test").resolve("collections.txt").toString());
        ChatServer server = new ChatServer();
        int port;
        try (ServerSocket reserve = new ServerSocket(0)) { port = reserve.getLocalPort(); }
        Thread listener = new Thread(() -> server.start(port));
        listener.setDaemon(true);
        listener.start();
        Thread.sleep(200);
        protocol(port);
        roomRace(server);
        slowReceiver(server, port);
        failedWriter(server, port);
        System.out.println("모든 입력·동시성·전송 점검 통과");
    }
}
