package client;

import client.net.Connection;
import client.ui.LoginView;
import client.ui.MainView;
import client.ui.Theme;
import common.InputRules;
import common.Message;
import common.Protocol;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** 입장 응답을 제어해 UI에 미확인 방이 생기는 회귀와 입력 경계값을 검증한다. */
public class InputTest {
    private static final class RecordingConnection extends Connection {
        final List<Message> sent = new ArrayList<>();
        @Override public synchronized void send(Message message) { sent.add(message); }
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        System.out.println("OK " + message);
    }

    private static Object field(Object object, String name) throws Exception {
        var field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        var future = new FutureTask<>(action);
        Platform.runLater(future);
        return future.get(10, TimeUnit.SECONDS);
    }

    private static void model() {
        RecordingConnection connection = new RecordingConnection();
        Session session = new Session(connection);
        List<String> notices = new ArrayList<>();
        session.setNoticeListener(notices::add);
        session.handle(new Message(Protocol.LOGIN_OK, "", "연홍", ""));
        session.joinRoom("첫방");
        check(session.joinedRooms.isEmpty() && !session.hasRoom(), "입장 요청만으로 방을 추가하지 않음");
        session.handle(new Message(Protocol.SYSTEM, "첫방", "", "입장 알림"));
        session.handle(new Message(Protocol.USER_LIST, "첫방", "", "다른사람"));
        check(session.joinedRooms.isEmpty(), "내 닉네임이 없는 참여자 목록으로 입장하지 않음");
        session.handle(new Message(Protocol.USER_LIST, "첫방", "", "연홍"));
        check(session.hasRoom() && session.currentRoom.get().equals("첫방"), "내 참여 확인 후 방 선택");
        check(session.room("첫방").items.get(0).text().equals("입장 알림"), "입장 확인 전 수신한 알림 보존");

        int sent = connection.sent.size();
        session.joinRoom("잘못된:방");
        check(connection.sent.size() == sent && notices.get(notices.size() - 1).equals(InputRules.ROOM_NAME_ERROR), "잘못된 방 이름은 요청 전에 안내");
        session.joinRoom("거절방");
        session.handle(new Message(Protocol.ERROR, "거절방", "", "입장 거절"));
        session.handle(new Message(Protocol.USER_LIST, "거절방", "", "연홍"));
        check(session.room("거절방") == null, "거절된 요청으로 유령 방을 만들지 않음");
        sent = connection.sent.size();
        session.joinRoom("거절방");
        check(connection.sent.size() == sent + 1, "거절 후 입장 재시도 가능");
        session.handle(new Message(Protocol.USER_LIST, "거절방", "", "연홍"));

        session.joinRoom("대기A");
        session.joinRoom("대기B");
        session.handle(new Message(Protocol.USER_LIST, "대기A", "", "연홍"));
        session.handle(new Message(Protocol.USER_LIST, "대기B", "", "연홍"));
        check(session.currentRoom.get().equals("대기B"), "여러 입장 요청 중 마지막 선택 유지");
        session.joinRoom("대기C");
        session.currentRoom.set("첫방");
        session.handle(new Message(Protocol.USER_LIST, "대기C", "", "연홍"));
        check(session.currentRoom.get().equals("첫방"), "늦은 입장 확인이 사용자의 방 선택을 덮어쓰지 않음");

        session.joinRoom("취소방");
        session.leaveRoom("취소방");
        session.handle(new Message(Protocol.USER_LIST, "취소방", "", "연홍"));
        check(session.room("취소방") == null, "취소한 입장 요청의 늦은 응답 무시");
        session.joinRoom("오류방");
        session.handle(new Message(Protocol.ERROR, "", "", "실패"));
        sent = connection.sent.size();
        session.joinRoom("오류방");
        check(connection.sent.size() == sent + 1, "기존 형식의 방 이름 없는 오류 후 재시도 가능");
        session.sendChat("가".repeat(201));
        check(notices.get(notices.size() - 1).equals(InputRules.CHAT_ERROR), "UI 밖의 긴 채팅 요청도 차단");
        connection.close();
    }

    private static void controls() throws Exception {
        Theme.loadFonts();
        List<String> logins = new ArrayList<>();
        LoginView login = new LoginView((host, port, nickname) -> logins.add(nickname));
        TextField nickname = (TextField) field(login, "nickname");
        Button connect = (Button) field(login, "connect");
        Label error = (Label) field(login, "error");
        for (String invalid : new String[]{"a:b", "a b", "가".repeat(13)}) {
            nickname.setText(invalid);
            connect.fire();
            check(logins.isEmpty() && error.isVisible() && error.getText().equals(InputRules.NICKNAME_ERROR), "닉네임 오류를 로그인 화면에서 안내");
        }
        nickname.setText("정상_123");
        connect.fire();
        check(logins.equals(List.of("정상_123")), "정상 닉네임 접속 요청");

        RecordingConnection connection = new RecordingConnection();
        Session session = new Session(connection);
        session.handle(new Message(Protocol.LOGIN_OK, "", "연홍", ""));
        List<String> notices = new ArrayList<>();
        session.setNoticeListener(notices::add);
        MainView main = new MainView(session, () -> {}, () -> {}, () -> {});
        Stage stage = new Stage();
        Scene scene = new Scene(main, 1180, 780);
        scene.getStylesheets().add(Theme.stylesheet());
        stage.setScene(scene);
        stage.show();
        try {
            TextField roomInput = (TextField) main.lookupAll(".text-field").stream()
                    .filter(node -> node instanceof TextField text && "새 방 이름".equals(text.getPromptText()))
                    .findFirst().orElseThrow();
            roomInput.setText("잘못된 방");
            roomInput.fireEvent(new ActionEvent());
            check(roomInput.getText().equals("잘못된 방") && notices.contains(InputRules.ROOM_NAME_ERROR), "방 이름 오류 안내 후 수정할 입력 보존");
            roomInput.setText("정상방");
            roomInput.fireEvent(new ActionEvent());
            check(session.joinedRooms.isEmpty(), "화면에서도 입장 확인 전 방 목록 유지");
            session.handle(new Message(Protocol.USER_LIST, "정상방", "", "연홍"));
            check(session.currentRoom.get().equals("정상방"), "입장 확인 후 채팅 화면 활성화");

            TextField input = (TextField) field(main, "input");
            input.setText("가".repeat(200));
            input.setText("가".repeat(201));
            check(input.getText().equals("가".repeat(200)), "한글 200자 허용 및 201자 거절");
            input.selectAll();
            input.replaceSelection("붙".repeat(201));
            check(input.getText().equals("가".repeat(200)), "붙여넣기와 같은 다중 문자 입력에도 제한 적용");
            input.setText("😀".repeat(200));
            input.appendText("😀");
            check(InputRules.chatLength(input.getText()) == 200, "이모지 200자 경계에서 서로게이트 보존");
            check(main.lookupAll(".label").stream().anyMatch(node -> node instanceof Label label
                    && label.getText().equals("200 / 200")), "실제 입력 글자 수 표시");
            input.fireEvent(new ActionEvent());
            Message last = connection.sent.get(connection.sent.size() - 1);
            check(last.getType().equals(Protocol.CHAT) && last.getPayload().equals("😀".repeat(200))
                    && input.getText().isEmpty(), "경계값 메시지 전송 후 입력창 비우기");
        } finally {
            stage.close();
            connection.close();
        }
    }

    public static void main(String[] args) throws Exception {
        Platform.startup(() -> Platform.setImplicitExit(false));
        try {
            fx(() -> { model(); controls(); return null; });
            System.out.println("모든 클라이언트 입력·입장 확인 점검 통과");
        } finally {
            Platform.exit();
        }
    }
}
