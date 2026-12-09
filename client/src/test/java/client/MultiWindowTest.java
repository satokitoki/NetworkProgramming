package client;

import client.net.Connection;
import client.ui.MainView;
import common.Message;
import common.Protocol;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

public class MultiWindowTest {
    private static class Wire extends Connection {
        final List<Message> sent = new ArrayList<>();
        boolean closed;
        @Override public synchronized void send(Message message) { sent.add(message); }
        @Override public void close() { closed = true; super.close(); }
    }

    private static Object field(Object object, String name) throws Exception {
        var field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static void set(Object object, String name, Object value) throws Exception {
        var field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }

    private static Object invoke(Object object, String name, Class<?>[] types, Object... args) throws Exception {
        var method = object.getClass().getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(object, args);
    }

    private static void check(boolean condition, String text) {
        if (!condition) throw new AssertionError(text);
        System.out.println("OK " + text);
    }

    private static void fx(java.util.concurrent.Callable<Void> action) throws Exception {
        FutureTask<Void> future = new FutureTask<>(action);
        Platform.runLater(future);
        future.get(15, TimeUnit.SECONDS);
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Platform.startup(() -> Platform.setImplicitExit(false));
        try {
            fx(() -> {
                Wire wire = new Wire();
                Session session = new Session(wire);
                session.handle(new Message(Protocol.LOGIN_OK, "", "연홍", ""));
                ChatApp app = new ChatApp();
                Stage main = new Stage();
                app.start(main);
                set(app, "connection", wire);
                set(app, "session", session);
                try {
                    invoke(app, "onLoggedIn", new Class<?>[]{});
                    session.joinRoom("첫방");
                    session.handle(new Message(Protocol.USER_LIST, "첫방", "", "연홍,민주"));
                    session.joinRoom("둘째방");
                    session.handle(new Message(Protocol.USER_LIST, "둘째방", "", "연홍,사토키"));
                    Map<String, Stage> windows = (Map<String, Stage>) field(app, "conversations");
                    Map<String, MainView> views = (Map<String, MainView>) field(app, "conversationViews");
                    check(main.getWidth() <= 560 && windows.size() == 2, "메신저 메인창과 방별 대화창 두 개 생성");
                    javafx.scene.control.TreeView<?> roomTree = (javafx.scene.control.TreeView<?>) main.getScene().lookup("#room-tree");
                    check(roomTree != null && roomTree.getRoot().getChildren().size() == 2
                            && main.getScene().lookup(".buddy-rail") != null, "메인창의 세로 탭과 그룹별 트리 목록 표시");
                    check(views.get("첫방").getRight() != null && views.get("첫방").lookupAll(".buddy-user-row").size() == 2,
                            "대화창 오른쪽 패널에 실제 참여자 두 명 표시");
                    invoke(app, "requestRoom", new Class<?>[]{String.class}, "첫방");
                    check(windows.size() == 2, "같은 방을 다시 열면 기존 창 사용");
                    session.currentRoom.set("둘째방");
                    TextField firstInput = (TextField) field(views.get("첫방"), "input");
                    firstInput.setText("첫방 전용 메시지");
                    firstInput.fireEvent(new ActionEvent());
                    Message sent = wire.sent.get(wire.sent.size() - 1);
                    check(sent.getType().equals(Protocol.CHAT) && sent.getRoom().equals("첫방"), "다른 방을 선택해도 입력한 창의 방으로 전송");
                    Button fortune = (Button) views.get("첫방").lookupAll(".button").stream()
                            .filter(node -> node instanceof Button button && button.getText().equals("오늘의 운세"))
                            .findFirst().orElseThrow();
                    fortune.fire();
                    sent = wire.sent.get(wire.sent.size() - 1);
                    check(sent.getType().equals(Protocol.FORTUNE) && sent.getRoom().equals("첫방"), "운세도 클릭한 대화창의 방으로 요청");
                    session.sendEmoji("첫방", 0);
                    check(wire.sent.get(wire.sent.size() - 1).getRoom().equals("첫방"), "이모티콘 전송 대상 유지");
                    long exits = wire.sent.stream().filter(m -> m.getType().equals(Protocol.ROOM_EXIT)).count();
                    windows.get("첫방").close();
                    check(session.room("첫방") != null && windows.size() == 1
                            && wire.sent.stream().filter(m -> m.getType().equals(Protocol.ROOM_EXIT)).count() == exits,
                            "대화창 닫기는 방 퇴장과 구분");
                    session.room("첫방").unread.set(0);
                    session.handle(new Message(Protocol.CHAT, "첫방", "민주", "닫힌 창에도 도착"));
                    check(session.room("첫방").unread.get() == 1, "닫힌 대화창의 새 메시지 배지 증가");
                    invoke(app, "requestRoom", new Class<?>[]{String.class}, "첫방");
                    MainView reopened = views.get("첫방");
                    check(windows.size() == 2 && reopened.lookupAll(".transcript-text").stream().anyMatch(node ->
                            node instanceof javafx.scene.control.Label label && label.getText().equals("닫힌 창에도 도착")),
                            "다시 연 대화창에 수신한 메시지 복원");
                    session.handle(new Message(Protocol.TYPING_START, "첫방", "민주", "60,8"));
                    Map<String, client.ui.GameView> games = (Map<String, client.ui.GameView>) field(app, "games");
                    Map<String, Stage> gameWindows = (Map<String, Stage>) field(app, "gameWindows");
                    client.ui.GameView typing = games.get("첫방");
                    check(typing instanceof client.ui.TypingView && typing.isPlaying()
                            && gameWindows.get("첫방").isShowing() && windows.size() == 2,
                            "게임을 별도 창에서 시작해도 대화창 유지");
                    invoke(app, "openGame", new Class<?>[]{String.class, boolean.class}, "첫방", true);
                    check(games.get("첫방") == typing && typing.isPlaying(), "다른 게임 버튼이 진행 중인 게임을 지우지 않음");
                    gameWindows.get("첫방").hide();
                    session.handle(new Message(Protocol.TYPING_WORD, "첫방", "", "0:왁뿌"));
                    session.handle(new Message(Protocol.TYPING_HIT, "첫방", "연홍", "0:왁뿌"));
                    session.handle(new Message(Protocol.TYPING_END, "첫방", "연홍", "연홍:1,민주:0"));
                    check(!typing.isPlaying(), "숨긴 게임창에도 서버 종료 결과 반영");
                    invoke(app, "openGame", new Class<?>[]{String.class, boolean.class}, "첫방", false);
                    check(games.get("첫방") == typing && typing.lookupAll(".rank-score").stream().anyMatch(node ->
                                    node instanceof javafx.scene.control.Label label && label.getText().equals("1점")),
                            "게임창을 다시 열어도 결과와 점수 유지");
                    invoke(app, "openGame", new Class<?>[]{String.class, boolean.class}, "첫방", true);
                    check(games.get("첫방") instanceof client.ui.ArrowView, "게임 종료 후 다른 게임 창으로 전환 가능");
                    session.leaveRoom("첫방");
                    check(session.room("첫방") == null && !windows.containsKey("첫방") && !games.containsKey("첫방")
                            && !gameWindows.containsKey("첫방"), "명시적 나가기에서 방과 대화창 및 게임 정리");
                    invoke(app, "openClaw", new Class<?>[]{String.class}, "둘째방");
                    Stage claw = (Stage) field(app, "clawWindow");
                    claw.hide();
                    invoke(app, "openClaw", new Class<?>[]{String.class}, "둘째방");
                    check(claw.isShowing() && windows.containsKey("둘째방"), "뽑기창을 닫고 다시 열어도 대화창 유지");
                    invoke(app, "openCollection", new Class<?>[]{});
                    check(((Stage) field(app, "collectionWindow")).isShowing(), "도감은 별도 창에서 열기");
                    ((Stage) field(app, "collectionWindow")).close();
                    invoke(app, "openCollection", new Class<?>[]{});
                    invoke(app, "openSettings", new Class<?>[]{});
                    check(((Stage) field(app, "settingsWindow")).isShowing(), "닫은 도감 재열기와 소리 설정 열기");
                    Button close = (Button) main.getScene().getRoot().lookupAll(".retro-window-control").stream()
                            .filter(node -> node instanceof Button button && "닫기".equals(button.getAccessibleText()))
                            .findFirst().orElseThrow();
                    close.fire();
                    check(!main.isShowing() && wire.closed && windows.isEmpty() && ((Map<?, ?>) field(app, "games")).isEmpty(),
                            "제목줄 닫기 버튼으로 접속과 자식 창 및 게임 상태 정리");
                } finally {
                    app.stop();
                    main.close();
                }
                return null;
            });
            System.out.println("다중 대화창 점검 통과");
        } finally { Platform.exit(); }
    }
}
