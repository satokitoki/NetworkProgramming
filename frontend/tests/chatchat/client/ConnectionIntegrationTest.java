package chatchat.client;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 외부 서버 없이 실제 TCP 연결로 통신 계층을 검증합니다. */
public final class ConnectionIntegrationTest {
    private static final class Events implements ChatConnection.Listener {
        final CountDownLatch connected = new CountDownLatch(1);
        final CountDownLatch disconnected = new CountDownLatch(1);
        final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        final AtomicInteger disconnectCount = new AtomicInteger();
        @Override public void connected(ChatConnection source) { connected.countDown(); }
        @Override public void received(ChatConnection source, String text) { messages.add(text); }
        @Override public void disconnected(ChatConnection source, String reason) {
            disconnectCount.incrementAndGet();
            disconnected.countDown();
        }
    }

    private static void check(boolean condition, String reason) {
        if (!condition) { throw new AssertionError(reason); }
    }

    public static void main(String[] args) throws Exception {
        ExecutorService serverExecutor = Executors.newSingleThreadExecutor();
        try (ServerSocket server = new ServerSocket(0, 8, InetAddress.getLoopbackAddress())) {
            Future<?> fixture = serverExecutor.submit(() -> {
                try (Socket socket = server.accept();
                     BufferedReader input = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                     BufferedWriter output = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
                    for (int i = 0; i < 2; i++) {
                        String line = input.readLine();
                        check(line != null, "Expected complete line");
                        output.write(line);
                        output.write('\n');
                        output.flush();
                    }
                } catch (IOException error) { throw new UncheckedIOException(error); }
            });
            Events events = new Events();
            try (ChatConnection connection = new ChatConnection(events)) {
                connection.connect(server.getInetAddress().getHostAddress(), server.getLocalPort());
                check(events.connected.await(5, TimeUnit.SECONDS), "Connection timeout");
                connection.send("연홍: 한글 송수신 테스트");
                connection.send("second message");
                check("연홍: 한글 송수신 테스트".equals(events.messages.poll(5, TimeUnit.SECONDS)), "UTF-8 round trip failed");
                check("second message".equals(events.messages.poll(5, TimeUnit.SECONDS)), "Message order failed");
                check(events.disconnected.await(5, TimeUnit.SECONDS), "Server EOF not detected");
            }
            check(events.disconnectCount.get() == 1, "Repeated disconnect notification");
            fixture.get(5, TimeUnit.SECONDS);
            System.out.println("PASS: UTF-8, message boundaries/order, server EOF, close idempotence");
        } finally {
            serverExecutor.shutdownNow();
        }

        int unusedPort;
        try (ServerSocket reserve = new ServerSocket(0, 8, InetAddress.getLoopbackAddress())) {
            unusedPort = reserve.getLocalPort();
        }
        Events failure = new Events();
        try (ChatConnection connection = new ChatConnection(failure)) {
            connection.connect(InetAddress.getLoopbackAddress().getHostAddress(), unusedPort);
            check(failure.disconnected.await(6, TimeUnit.SECONDS), "Refused connection not reported");
            check(failure.connected.getCount() == 1, "Unexpected connection success");
        }
        System.out.println("PASS: refused connection");

        Events cancellation = new Events();
        ChatConnection closed = new ChatConnection(cancellation);
        closed.close();
        closed.connect("127.0.0.1", unusedPort);
        closed.send("ignored after close");
        closed.close();
        check(cancellation.disconnectCount.get() == 1, "Close must notify once");
        check(cancellation.connected.getCount() == 1, "Closed connection reopened");
        System.out.println("PASS: cancelled/closed connection cannot reopen");
    }
}
