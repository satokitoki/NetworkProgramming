package chatchat.client;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import javax.swing.*;

/** 실제 인형 서버와 Swing 3개: 선점 경쟁/드래그/중도 입장/공동 우승/재시작/종료 검증. */
public final class DollGameIntegrationTest {
    private static final String A = "연홍:테스트";
    private static final String B = "민주테스트";
    private static final String ROOM = "인형실험실";

    private static <T> T edt(Callable<T> task) throws Exception {
        FutureTask<T> future = new FutureTask<>(task);
        SwingUtilities.invokeAndWait(future);
        return future.get();
    }
    private static Object field(Object object, String name) {
        try {
            Field field = object.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(object);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
    }
    private static ChatSession session(ChatWindow window) { return (ChatSession) field(window, "session"); }
    private static DollGameState game(ChatWindow window) { return session(window).dollGame(ROOM); }
    private static JButton button(Object target, String name) { return (JButton) field(target, name); }
    private static JTextField input(ChatWindow window, String name) { return (JTextField) field(window, name); }
    private static DollGameDialog dialog(ChatWindow window) { return (DollGameDialog) field(window, "dollDialog"); }
    @SuppressWarnings("unchecked")
    private static JButton tile(ChatWindow window, int id) {
        return ((Map<Integer, JButton>) field(dialog(window), "tiles")).get(id);
    }
    private static void check(boolean condition, String label) {
        if (!condition) { throw new AssertionError(label); }
    }
    private static void await(BooleanSupplier condition, String label) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(7);
        while (!edt(condition::getAsBoolean)) {
            if (System.nanoTime() > deadline) { throw new AssertionError("Timeout: " + label); }
            Thread.sleep(20);
        }
    }
    private static void connect(ChatWindow window, String name, int port) throws Exception {
        edt(() -> {
            input(window, "nicknameInput").setText(name);
            input(window, "portInput").setText(String.valueOf(port));
            button(window, "connectButton").doClick();
            return null;
        });
        await(() -> session(window).loggedIn(), "login");
    }
    private static void join(ChatWindow window, String room) throws Exception {
        edt(() -> {
            input(window, "roomInput").setText(room);
            button(window, "joinButton").doClick();
            return null;
        });
        await(() -> room.equals(session(window).currentRoom()), "join");
    }
    private static void raw(ChatWindow window, String line) {
        ((ChatConnection) field(session(window), "connection")).send(line);
    }
    private static void capture(DollGameDialog dialog, String filename) throws IOException {
        if (!Boolean.getBoolean("chatchat.capture")) { return; }
        dialog.validate();
        Container content = dialog.getContentPane();
        BufferedImage image = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        content.printAll(graphics);
        graphics.dispose();
        ImageIO.write(image, "png", Path.of("out-test", filename).toFile());
    }

    public static void main(String[] args) throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) { port = socket.getLocalPort(); }
        Process server = new ProcessBuilder("java", "-cp", System.getProperty("java.class.path"), "server.ChatServer",
                String.valueOf(port)).redirectErrorStream(true).redirectOutput(Path.of("out-test", "doll-server.log").toFile()).start();
        ChatWindow a = edt(() -> { ChatWindow w = new ChatWindow(); w.setVisible(true); return w; });
        ChatWindow b = edt(ChatWindow::new);
        ChatWindow c = edt(ChatWindow::new);
        try {
            boolean ready = false;
            for (int i = 0; i < 120; i++) {
                try (Socket probe = new Socket()) {
                    probe.connect(new InetSocketAddress("127.0.0.1", port), 100);
                    ready = true;
                    break;
                } catch (IOException exception) { Thread.sleep(25); }
            }
            check(ready, "Server did not start");
            connect(a, A, port);
            join(a, ROOM);
            edt(() -> {
                button(a, "dollButton").doClick();
                check(!button(dialog(a), "startButton").isEnabled(), "Solo start enabled");
                raw(a, "DOLL_START|" + ROOM + "||");
                return null;
            });
            await(() -> game(a).status().contains("2명 이상"), "server minimum player error");
            connect(b, B, port);
            join(b, ROOM);
            await(() -> session(a).members(ROOM).size() == 2, "two members");
            edt(() -> {
                button(b, "dollButton").doClick();
                button(dialog(a), "startButton").doClick();
                check(game(a).starting() && game(a).shelf().isEmpty(), "Optimistic start before server");
                return null;
            });
            await(() -> game(a).active() && game(b).active(), "game starts");
            edt(() -> {
                check(game(a).shelf().size() == 12 && game(a).shelf().equals(game(b).shelf()), "Shelves differ");
                tile(a, 0).doClick();
                tile(b, 0).doClick();
                check(game(a).owners().isEmpty() && game(b).owners().isEmpty(), "Optimistic ownership");
                check(game(a).pending(0) && game(b).pending(0), "Pending request not shown");
                return null;
            });
            await(() -> game(a).owners().containsKey(0) && game(b).owners().containsKey(0)
                    && !game(a).pending(0) && !game(b).pending(0), "competing grab resolved");
            edt(() -> {
                check(game(a).owners().equals(game(b).owners()), "Winner not synchronized");
                check(game(a).scores().values().stream().mapToInt(Integer::intValue).sum() == 1, "Duplicate score");
                return null;
            });
            System.out.println("PASS actual server start/minimum players, identical shelf, competing grab, no optimistic score");

            edt(() -> {
                JButton tile = tile(a, 1);
                JPanel basket = (JPanel) field(dialog(a), "basket");
                Point drop = SwingUtilities.convertPoint(basket, new Point(20, 20), tile);
                long now = System.currentTimeMillis();
                tile.dispatchEvent(new MouseEvent(tile, MouseEvent.MOUSE_PRESSED, now, InputEvent.BUTTON1_DOWN_MASK,
                        20, 30, 1, false, MouseEvent.BUTTON1));
                tile.dispatchEvent(new MouseEvent(tile, MouseEvent.MOUSE_DRAGGED, now + 1, InputEvent.BUTTON1_DOWN_MASK,
                        drop.x, drop.y, 0, false, MouseEvent.NOBUTTON));
                tile.dispatchEvent(new MouseEvent(tile, MouseEvent.MOUSE_RELEASED, now + 2, 0,
                        drop.x, drop.y, 1, false, MouseEvent.BUTTON1));
                return null;
            });
            await(() -> A.equals(game(a).owners().get(1)) && A.equals(game(b).owners().get(1)), "drag to basket");

            connect(c, "새친구", port);
            join(c, ROOM);
            edt(() -> {
                button(c, "dollButton").doClick();
                check(!game(c).observedStart() && game(c).shelf().isEmpty(), "Invented midgame snapshot");
                button(dialog(c), "startButton").doClick();
                return null;
            });
            await(() -> game(c).status().contains("이미 게임이 진행 중"), "midgame restart rejected");
            edt(() -> { raw(c, "DOLL_GRAB|" + ROOM + "||2"); return null; });
            await(() -> game(c).status().contains("인정되지"), "spectator grab rejected");
            edt(() -> {
                check(!game(a).owners().containsKey(2), "Spectator stole doll");
                return null;
            });
            join(a, "다른방");
            edt(() -> {
                button(a, "dollButton").doClick();
                check("다른방".equals(dialog(a).room()), "Wrong room dialog");
                check(session(a).dollGame("다른방").shelf().isEmpty(), "Game state leaked to another room");
                tile(b, 2).doClick();
                return null;
            });
            await(() -> B.equals(game(a).owners().get(2)), "background room game update");
            edt(() -> {
                session(a).select(ROOM);
                button(a, "dollButton").doClick();
                check(game(a).owners().size() == 3, "Game lost when reopening");
                capture(dialog(a), "doll-playing.png");
                return null;
            });
            System.out.println("PASS drag-to-basket, midgame spectator limitation, denied grab, room isolation and reopen");

            for (int id = 3; id < 12; id++) {
                final int dollId = id;
                edt(() -> {
                    ChatWindow player = game(a).scores().getOrDefault(A, 0) < 6 ? a : b;
                    tile(player, dollId).doClick();
                    return null;
                });
                await(() -> game(a).owners().containsKey(dollId) && game(b).owners().containsKey(dollId), "grab " + id);
            }
            await(() -> game(a).finished() && game(b).finished() && game(c).finished(), "all receive end");
            edt(() -> {
                check(game(a).scores().equals(Map.of(A, 6, B, 6)), "Final scores wrong");
                check(new HashSet<>(game(a).winners()).equals(Set.of(A, B)), "Joint winners wrong");
                check(game(a).scores().equals(game(c).scores()), "Spectator final results wrong");
                check(game(a).remaining() == 0, "Remaining count");
                for (int id : game(a).shelf().keySet()) { check(!tile(a, id).isEnabled(), "Finished tile enabled"); }
                capture(dialog(a), "doll-result.png");
                raw(b, "DOLL_GRAB|" + ROOM + "||11");
                return null;
            });
            // 같은 연결의 후속 CHAT가 돌아오면 앞선 DOLL_FAIL 처리도 완료된 상태입니다.
            edt(() -> { session(b).chat("결과 유지 확인"); return null; });
            await(() -> ((ChatTimeline) field(b, "conversation")).getText().contains("결과 유지 확인"), "late failure barrier");
            edt(() -> {
                check(game(b).finished() && game(b).winners().size() == 2, "Late failure overwrote result");
                check(game(b).status().contains("공동 우승"), "Late failure replaced winner banner");
                button(dialog(a), "startButton").doClick();
                check(game(a).owners().size() == 12, "Restart reset before server confirmation");
                return null;
            });
            await(() -> game(a).round() == 2 && game(b).round() == 2 && game(c).round() == 1, "replay includes former spectator");
            edt(() -> {
                check(game(a).owners().isEmpty() && game(a).scores().values().stream().allMatch(score -> score == 0), "Replay did not reset");
                tile(c, 0).doClick();
                return null;
            });
            await(() -> "새친구".equals(game(a).owners().get(0)), "former spectator plays new round");
            edt(() -> {
                button(c, "leaveButton").doClick();
                check(!session(c).canPlayDolls(ROOM), "Exited player retained permission");
                check(!button(dialog(c), "startButton").isEnabled(), "Exited dialog still active");
                return null;
            });
            server.destroy();
            check(server.waitFor(5, TimeUnit.SECONDS), "Server did not exit");
            await(() -> !session(a).busy() && !session(b).busy(), "disconnect clears games");
            edt(() -> {
                check(!button(dialog(a), "startButton").isEnabled(), "Disconnected game enabled");
                return null;
            });
            System.out.println("PASS authoritative final/joint scores with colon nickname, replay/new participant, exit and disconnect");
        } finally {
            for (ChatWindow window : new ChatWindow[]{a, b, c}) {
                edt(() -> { window.dispatchEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSING)); return null; });
            }
            if (server.isAlive()) {
                server.destroy();
                if (!server.waitFor(5, TimeUnit.SECONDS)) { server.destroyForcibly().waitFor(); }
            }
        }
    }
}
