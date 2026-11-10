package chatchat.client;

import java.awt.event.WindowEvent;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.net.*;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import javax.swing.*;
import javax.imageio.ImageIO;

/** 업로드된 실제 ChatServer와 Swing 클라이언트 두 개를 함께 실행하는 통합 테스트. */
public final class WindowIntegrationTest {
    private static <T> T edt(Callable<T> task) throws Exception {
        FutureTask<T> future = new FutureTask<>(task);
        SwingUtilities.invokeAndWait(future);
        return future.get();
    }
    private static Object field(Object target, String name) {
        try {
            Field field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
    }
    private static JTextField input(ChatWindow window, String name) { return (JTextField) field(window, name); }
    private static JButton button(ChatWindow window, String name) { return (JButton) field(window, name); }
    private static ChatSession session(ChatWindow window) { return (ChatSession) field(window, "session"); }
    private static String text(ChatWindow window) { return ((ChatTimeline) field(window, "conversation")).getText(); }
    @SuppressWarnings("unchecked")
    private static String roomText(ChatWindow window, String room) {
        Map<String, ChatTimeline> histories = (Map<String, ChatTimeline>) field(window, "conversations");
        return histories.containsKey(room) ? histories.get(room).getText() : "";
    }
    private static void check(boolean condition, String reason) {
        if (!condition) { throw new AssertionError(reason); }
    }
    private static void await(BooleanSupplier condition, String label) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(7);
        while (!edt(condition::getAsBoolean)) {
            if (System.nanoTime() > deadline) { throw new AssertionError("Timeout: " + label); }
            Thread.sleep(25);
        }
    }
    private static void connect(ChatWindow window, String name, int port) throws Exception {
        edt(() -> {
            input(window, "nicknameInput").setText(name);
            input(window, "hostInput").setText("127.0.0.1");
            input(window, "portInput").setText(String.valueOf(port));
            button(window, "connectButton").doClick();
            check(!button(window, "sendButton").isEnabled(), "Send enabled before login/room confirmation");
            return null;
        });
    }
    private static void join(ChatWindow window, String room) throws Exception {
        edt(() -> {
            input(window, "roomInput").setText(room);
            button(window, "joinButton").doClick();
            return null;
        });
        await(() -> room.equals(session(window).currentRoom()), "join " + room);
    }
    private static void chat(ChatWindow window, String message) throws Exception {
        edt(() -> {
            input(window, "messageInput").setText(message);
            input(window, "messageInput").postActionEvent();
            return null;
        });
    }
    private static void dispose(ChatWindow window) throws Exception {
        edt(() -> { window.dispatchEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSING)); return null; });
    }

    public static void main(String[] args) throws Exception {
        int port;
        try (ServerSocket reserve = new ServerSocket(0, 8, InetAddress.getLoopbackAddress())) { port = reserve.getLocalPort(); }
        Path log = Path.of("out-test", "backend-ui-test.log");
        Files.createDirectories(log.getParent());
        Process server = new ProcessBuilder("java", "-cp", System.getProperty("java.class.path"),
                "server.ChatServer", String.valueOf(port)).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        ChatWindow a = edt(() -> { ChatWindow w = new ChatWindow(); w.setVisible(true); return w; });
        ChatWindow b = edt(ChatWindow::new);
        ChatWindow duplicate = edt(ChatWindow::new);
        try {
            boolean started = false;
            for (int i = 0; i < 120; i++) {
                try (Socket probe = new Socket()) {
                    probe.connect(new InetSocketAddress("127.0.0.1", port), 100);
                    started = true;
                    break;
                } catch (IOException error) { Thread.sleep(25); }
            }
            check(started, "Actual backend failed to start; see " + log);
            edt(() -> {
                check(!button(a, "sendButton").isEnabled(), "Initial send enabled");
                input(a, "nicknameInput").setText("bad|nickname");
                button(a, "connectButton").doClick();
                check(!session(a).busy(), "Invalid nickname reached server");
                input(a, "nicknameInput").setText("연홍");
                input(a, "portInput").setText("70000");
                button(a, "connectButton").doClick();
                check(((JLabel) field(a, "status")).getText().contains("65535"), "Invalid port not explained");
                button(a, "localButton").doClick();
                input(a, "messageInput").setText("로컬 한글 확인");
                input(a, "messageInput").postActionEvent();
                check(text(a).contains("연홍: 로컬 한글 확인"), "Local Enter failed");
                check(!button(a, "fortuneButton").isEnabled(), "Offline fortune enabled");
                String before = text(a);
                input(a, "messageInput").setText(" ");
                button(a, "sendButton").doClick();
                check(before.equals(text(a)), "Blank message displayed");
                button(a, "disconnectButton").doClick();
                return null;
            });
            System.out.println("PASS local input, nickname/port validation, offline controls");

            connect(a, "연홍테스트", port);
            connect(b, "민주테스트", port);
            await(() -> session(a).loggedIn() && session(b).loggedIn(), "logins");
            edt(() -> {
                check(!button(a, "sendButton").isEnabled(), "Login alone enables chat");
                check(button(a, "joinButton").isEnabled(), "Room join unavailable");
                input(a, "roomInput").setText("잘못된,방");
                button(a, "joinButton").doClick();
                check(session(a).pendingJoin() == null, "Invalid room requested");
                return null;
            });
            join(a, "첫번째방");
            edt(() -> { button(b, "refreshButton").doClick(); return null; });
            await(() -> session(b).rooms().contains("첫번째방"), "room list refresh via request");
            join(b, "첫번째방");
            await(() -> session(a).currentMembers().size() == 2, "member list");
            edt(() -> {
                DefaultListModel<?> friends = (DefaultListModel<?>) field(a, "memberModel");
                check(friends.size() == 2 && friends.contains("민주테스트") && friends.contains("연홍테스트"),
                        "Buddy-style list differs from server room membership");
                check(!((JPanel) field(a, "connectionFields")).isVisible(), "Connection form did not collapse after login");
                button(a, "connectionSettingsButton").doClick();
                check(((JPanel) field(a, "connectionFields")).isVisible(), "Cannot reopen connection settings");
                button(a, "connectionSettingsButton").doClick();
                return null;
            });
            connect(duplicate, "연홍테스트", port);
            await(() -> !session(duplicate).busy(), "duplicate nickname rejection");
            edt(() -> {
                check(((JLabel) field(duplicate, "status")).getText().contains("이미 사용 중"), "Missing duplicate explanation");
                check(!button(duplicate, "sendButton").isEnabled(), "Duplicate client can send");
                return null;
            });
            chat(a, "한글|파이프: 내용 <html>그대로</html>");
            await(() -> text(a).contains("한글|파이프: 내용 <html>그대로</html>")
                    && text(b).contains("연홍테스트: 한글|파이프: 내용 <html>그대로</html>"), "broadcast and self echo");
            edt(() -> {
                ((JComboBox<?>) field(a, "emojiPicker")).setSelectedIndex(2);
                button(a, "emojiButton").doClick();
                button(a, "fortuneButton").doClick();
                return null;
            });
            await(() -> text(a).contains("[이모티콘 3 · 하트]") && text(b).contains("[이모티콘 3 · 하트]")
                    && text(a).contains("[오늘의 운세]") && text(b).contains("[오늘의 운세]"), "emoji and room-shared fortune");
            System.out.println("PASS actual server login/duplicate, join/members, UTF-8 payload, emoji, shared fortune");
            chat(b, "같이 인형뺏기 하러 갈래?");
            await(() -> text(a).contains("민주테스트: 같이 인형뺏기 하러 갈래?"), "received bubble and avatar");
            edt(() -> {
                JTabbedPane tabs = (JTabbedPane) field(a, "peopleTabs");
                tabs.setSelectedIndex(1);
                a.validate();
                check(((JList<?>) field(a, "memberList")).isShowing(), "Room friends tab hidden");
                capture(a, "connected-preview.png");
                tabs.setSelectedIndex(0);
                return null;
            });

            join(a, "두번째방");
            chat(a, "두번째방 전용");
            await(() -> text(a).contains("두번째방 전용"), "second room self echo");
            chat(b, "첫번째방 전용");
            await(() -> roomText(a, "첫번째방").contains("첫번째방 전용"), "inactive room history");
            edt(() -> {
                check(!text(a).contains("첫번째방 전용"), "Messages leaked between rooms");
                input(a, "messageInput").setText("두번째방 임시 입력");
                ((JList<?>) field(a, "roomList")).setSelectedValue("첫번째방", true);
                check(text(a).contains("첫번째방 전용"), "Switch lost history");
                ((JList<?>) field(a, "roomList")).setSelectedValue("두번째방", true);
                check(input(a, "messageInput").getText().equals("두번째방 임시 입력"), "Room draft lost");
                windowMinimumCheck(a);
                capture(a, "narrow-preview.png");
                return null;
            });
            chat(a, "긴 메시지 ".repeat(60));
            await(() -> text(a).contains("긴 메시지 ".repeat(59)), "long message");
            edt(() -> {
                ((JList<?>) field(a, "roomList")).setSelectedValue("첫번째방", true);
                ChatConnection connection = (ChatConnection) field(session(a), "connection");
                connection.send("CHAT|참여하지않은방||거부되어야함");
                return null;
            });
            await(() -> session(a).status().contains("참여하지 않은 방"), "server error");
            edt(() -> {
                check(button(a, "sendButton").isEnabled(), "Unrelated error disabled valid room");
                button(a, "leaveButton").doClick();
                return null;
            });
            await(() -> !session(b).currentMembers().contains("연홍테스트"), "leave broadcast");
            edt(() -> {
                check(((DefaultListModel<?>) field(b, "memberModel")).size() == 1,
                        "Room friend list did not update after departure");
                return null;
            });
            edt(() -> {
                check("두번째방".equals(session(a).currentRoom()), "Did not select remaining room");
                button(a, "disconnectButton").doClick();
                return null;
            });
            connect(a, "연홍재접속", port);
            await(() -> session(a).loggedIn(), "reconnect login");
            edt(() -> {
                check(!button(a, "sendButton").isEnabled(), "Previous room reused after reconnect");
                check(!text(a).contains("첫번째방 전용"), "Previous session history leaked");
                return null;
            });
            join(a, "재접속방");
            server.destroy();
            check(server.waitFor(5, TimeUnit.SECONDS), "Server did not stop");
            await(() -> !session(a).busy() && !session(b).busy(), "remote server shutdown");
            edt(() -> {
                check(!button(a, "sendButton").isEnabled() && button(a, "connectButton").isEnabled(), "Shutdown controls incorrect");
                return null;
            });
            System.out.println("PASS multiple-room isolation/drafts, long message/minimum layout, server error, leave, reconnect, server shutdown");
        } finally {
            dispose(a);
            dispose(b);
            dispose(duplicate);
            if (server.isAlive()) {
                server.destroy();
                if (!server.waitFor(5, TimeUnit.SECONDS)) { server.destroyForcibly().waitFor(); }
            }
        }
    }

    private static void windowMinimumCheck(ChatWindow window) {
        window.setSize(980, 740);
        window.validate();
        check(input(window, "messageInput").isShowing(), "Composer hidden at minimum size");
        check(input(window, "messageInput").getWidth() > 200, "Composer too narrow");
        check(!((JPanel) field(window, "activitiesPanel")).isVisible(), "Activity panel did not yield space at minimum width");
        check(button(window, "fortuneButton").isShowing(), "Fortune hidden at minimum size");
    }

    private static void capture(ChatWindow window, String filename) throws IOException {
        if (!Boolean.getBoolean("chatchat.capture")) { return; }
        window.validate();
        Container content = window.getContentPane();
        BufferedImage image = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        content.printAll(graphics);
        graphics.dispose();
        ImageIO.write(image, "png", Path.of("out-test", filename).toFile());
    }
}
