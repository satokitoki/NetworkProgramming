package client;

import client.net.Connection;
import client.ui.Anim;
import client.ui.ClawView;
import client.ui.LoginView;
import client.ui.MainView;
import client.ui.Theme;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * JavaFX 앱. 화면 전환(로그인 → 채팅 ↔ 인형뽑기)과 알림(토스트)을 맡는다.
 */
public class ChatApp extends Application {
    private final StackPane root = new StackPane();
    private final StackPane content = new StackPane();
    private final Label toast = new Label();
    private SequentialTransition toastAnim;

    private Stage stage;
    private Connection connection;
    private Session session;
    private MainView mainView;
    private Timeline roomPoll;
    private ClawView clawView;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        toast.getStyleClass().add("toast");
        toast.setMouseTransparent(true);
        toast.setOpacity(0);
        StackPane.setAlignment(toast, Pos.TOP_CENTER);
        StackPane.setMargin(toast, new Insets(18, 0, 0, 0));
        root.getChildren().addAll(content, toast);
        root.getStyleClass().add("app-root");
        root.setStyle("-fx-font-family: '" + Theme.fontFamily() + "';");

        Scene scene = new Scene(root, 1180, 780);
        scene.getStylesheets().add(getClass().getResource("/client/app.css").toExternalForm());
        stage.setScene(scene);
        stage.setTitle("치이카와톡");
        stage.setMinWidth(1000);
        stage.setMinHeight(720);
        showLogin(null);
        stage.show();
    }

    @Override
    public void stop() {
        if (connection != null) connection.close();
    }

    private void showLogin(String error) {
        LoginView login = new LoginView(this::connect);
        swap(login);
        if (error != null) login.showError(error);
        Platform.runLater(login::focus);
    }

    /** 접속은 시간이 걸릴 수 있으므로 별도 스레드에서 한다 */
    private void connect(String host, int port, String nickname) {
        LoginView login = (LoginView) content.getChildren().get(content.getChildren().size() - 1);
        Connection conn = new Connection();
        Session s = new Session(conn);
        s.setLoginListener(error -> {
            if (error == null) onLoggedIn();
            else {
                conn.close();
                login.showError(error);
            }
        });
        Thread t = new Thread(() -> {
            try {
                conn.connect(host, port, s::handle, () -> onDisconnected(conn));
                Platform.runLater(() -> {
                    connection = conn;
                    session = s;
                    s.login(nickname);
                });
            } catch (Exception e) {
                Platform.runLater(() -> login.showError("서버에 연결할 수 없어요. 서버가 켜져 있는지 확인해 주세요."));
            }
        }, "connect");
        t.setDaemon(true);
        t.start();
    }

    private void onLoggedIn() {
        session.setNoticeListener(this::showToast);
        mainView = new MainView(session, this::openClaw);
        clawView = null;
        swap(mainView);
        stage.setTitle("치이카와톡 — " + session.nickname());

        // 다른 사람이 만든 방이 목록에 보이도록 주기적으로 새로 받는다
        if (roomPoll != null) roomPoll.stop();
        roomPoll = new Timeline(new KeyFrame(Duration.seconds(5), e -> {
            if (session != null) session.requestRoomList();
        }));
        roomPoll.setCycleCount(Timeline.INDEFINITE);
        roomPoll.play();
    }

    private void onDisconnected(Connection conn) {
        if (conn != connection) return;
        connection = null;
        session = null;
        if (roomPoll != null) roomPoll.stop();
        if (clawView != null) clawView.onHide(stage.getScene());
        showLogin("서버와 연결이 끊어졌어요.");
    }

    private void openClaw() {
        if (clawView == null) clawView = new ClawView(session, this::closeClaw);
        swap(clawView);
        clawView.onShow(stage.getScene());
    }

    private void closeClaw() {
        clawView.onHide(stage.getScene());
        swap(mainView);
    }

    /** 화면을 부드럽게 바꾼다 (살짝 떠오르며 나타남) */
    private void swap(Node next) {
        Node prev = content.getChildren().isEmpty() ? null : content.getChildren().get(content.getChildren().size() - 1);
        if (prev == next) return;
        if (!content.getChildren().contains(next)) content.getChildren().add(next);
        else next.toFront();
        next.setOpacity(0);
        next.setTranslateY(12);
        Timeline in = new Timeline(new KeyFrame(Anim.ms(260),
                new KeyValue(next.opacityProperty(), 1, Anim.EASE_OUT),
                new KeyValue(next.translateYProperty(), 0, Anim.EASE_OUT)));
        in.setOnFinished(e -> {
            if (prev != null && prev != next) content.getChildren().remove(prev);
        });
        in.play();
    }

    /** 위쪽 가운데에 잠깐 떴다 사라지는 알림 */
    private void showToast(String text) {
        toast.setText(text);
        toast.toFront();
        if (toastAnim != null) toastAnim.stop();
        Timeline in = new Timeline(new KeyFrame(Anim.ms(200),
                new KeyValue(toast.opacityProperty(), 1, Anim.EASE_OUT),
                new KeyValue(toast.translateYProperty(), 0, Anim.EASE_OUT)));
        Timeline out = new Timeline(new KeyFrame(Anim.ms(300),
                new KeyValue(toast.opacityProperty(), 0, Anim.EASE_IN),
                new KeyValue(toast.translateYProperty(), -8, Anim.EASE_IN)));
        toast.setTranslateY(-8);
        toastAnim = new SequentialTransition(in, new PauseTransition(Duration.millis(2600)), out);
        toastAnim.play();
    }
}
