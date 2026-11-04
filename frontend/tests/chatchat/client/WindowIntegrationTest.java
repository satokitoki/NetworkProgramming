package chatchat.client;

import java.io.*;
import java.lang.reflect.Field;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import javax.swing.*;

/** 실제 Swing 이벤트와 TCP 서버를 함께 사용하는 실행 테스트. */
public final class WindowIntegrationTest {
    private static ChatWindow window;

    private static <T> T onEdt(Callable<T> task) throws Exception {
        FutureTask<T> future = new FutureTask<>(task);
        SwingUtilities.invokeAndWait(future);
        return future.get();
    }
    private static Object field(String name) {
        try {
            Field field = ChatWindow.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(window);
        } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static JTextField input(String name) { return (JTextField) field(name); }
    private static JButton button(String name) { return (JButton) field(name); }
    private static String text() { return ((ChatTimeline) field("conversation")).getText(); }
    private static void check(boolean condition, String reason) {
        if (!condition) { throw new AssertionError(reason); }
    }
    private static void await(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(7);
        while (!onEdt(condition::getAsBoolean)) {
            if (System.nanoTime() > deadline) { throw new AssertionError("UI condition timed out"); }
            Thread.sleep(25);
        }
    }

    public static void main(String[] args) throws Exception {
        ExecutorService fixtureExecutor = Executors.newSingleThreadExecutor();
        try {
            onEdt(() -> { window = new ChatWindow(); window.setVisible(true); return null; });
            onEdt(() -> {
                check(!button("sendButton").isEnabled(), "Send enabled before connection");
                input("nicknameInput").setText(" ");
                button("connectButton").doClick();
                check(((JLabel) field("status")).getText().contains("닉네임"), "Nickname validation");
                input("nicknameInput").setText("연홍");
                input("portInput").setText("70000");
                button("connectButton").doClick();
                check(((JLabel) field("status")).getText().contains("65535"), "Port validation");
                button("localButton").doClick();
                input("messageInput").setText("로컬 한글 확인");
                input("messageInput").postActionEvent();
                check(text().contains("연홍: 로컬 한글 확인"), "Enter/local display");
                String before = text();
                input("messageInput").setText("  ");
                button("sendButton").doClick();
                check(before.equals(text()), "Blank message sent");
                String longMessage = "긴 메시지 줄바꿈 확인입니다. ".repeat(25) + " <html>문자 그대로</html>";
                input("messageInput").setText(longMessage);
                button("sendButton").doClick();
                check(text().contains(longMessage), "Long message or literal tags lost");
                window.setSize(940, 700);
                window.validate();
                check(input("messageInput").isShowing(), "Composer hidden at minimum size");
                check(input("messageInput").getWidth() > 200, "Composer too narrow");
                button("disconnectButton").doClick();
                check(!button("sendButton").isEnabled(), "Send enabled after disconnect");
                return null;
            });
            System.out.println("PASS: UI initial state, nickname/port validation, local Enter, blank input, disconnect");

            try (ServerSocket server = new ServerSocket(0, 8, InetAddress.getLoopbackAddress())) {
                Future<?> fixture = fixtureExecutor.submit(() -> {
                    try (Socket peer = server.accept()) {
                        peer.setSoTimeout(6000);
                        BufferedReader reader = new BufferedReader(new InputStreamReader(peer.getInputStream(), StandardCharsets.UTF_8));
                        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(peer.getOutputStream(), StandardCharsets.UTF_8));
                        String line = reader.readLine();
                        check("연홍: 실제 송수신".equals(line), "Unexpected wire format: " + line);
                        writer.write(line + "\n");
                        writer.flush();
                    } catch (IOException error) { throw new UncheckedIOException(error); }
                });
                onEdt(() -> {
                    input("hostInput").setText(server.getInetAddress().getHostAddress());
                    input("portInput").setText(String.valueOf(server.getLocalPort()));
                    button("connectButton").doClick();
                    check(!button("sendButton").isEnabled(), "Send enabled while connecting");
                    return null;
                });
                await(() -> button("sendButton").isEnabled());
                onEdt(() -> {
                    input("messageInput").setText("실제 송수신");
                    button("sendButton").doClick();
                    return null;
                });
                await(() -> text().contains("연홍: 실제 송수신"));
                await(() -> button("connectButton").isEnabled());
                onEdt(() -> {
                    check(!button("sendButton").isEnabled(), "Send enabled after server EOF");
                    return null;
                });
                fixture.get(7, TimeUnit.SECONDS);
            }
            System.out.println("PASS: UI TCP connection, button send, UTF-8 receive, remote disconnect");

            int port;
            try (ServerSocket reserve = new ServerSocket(0, 8, InetAddress.getLoopbackAddress())) {
                port = reserve.getLocalPort();
            }
            final int refusedPort = port;
            onEdt(() -> {
                input("portInput").setText(String.valueOf(refusedPort));
                button("connectButton").doClick();
                return null;
            });
            await(() -> text().contains("접속 실패:"));
            onEdt(() -> {
                check(button("connectButton").isEnabled(), "Reconnect disabled after failure");
                check(!button("sendButton").isEnabled(), "Send enabled after failure");
                return null;
            });
            System.out.println("PASS: UI connection failure and retry controls");
        } finally {
            fixtureExecutor.shutdownNow();
            if (window != null) {
                onEdt(() -> { window.dispatchEvent(new java.awt.event.WindowEvent(window, java.awt.event.WindowEvent.WINDOW_CLOSING)); return null; });
            }
        }
    }
}
