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
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * JavaFX 앱. 화면 전환(로그인 → 채팅 ↔ 왁뿌 뽑기)과 알림(토스트)을 맡는다.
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
    private client.ui.GameView gameView;      // 지금 열려 있는 미니게임 (화살/타자)
    private final Map<String, client.ui.GameView> games = new HashMap<>();

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        Theme.loadFonts();
        toast.getStyleClass().add("toast");
        toast.setMouseTransparent(true);
        toast.setOpacity(0);
        StackPane.setAlignment(toast, Pos.TOP_CENTER);
        StackPane.setMargin(toast, new Insets(18, 0, 0, 0));
        root.getChildren().addAll(content, toast);
        root.getStyleClass().add("app-root");
        root.setStyle("-fx-font-family: '" + Theme.fontFamily() + "';");

        Scene scene = new Scene(root, 1180, 780);
        scene.getStylesheets().add(Theme.stylesheet());
        hideCaretWhileComposing(scene);
        addInputSounds(scene);
        stage.setScene(scene);
        stage.setTitle("왁뿌톡 (WakppuTalk)");
        // 작업 표시줄/창 아이콘: 기본 자바(Duke) 아이콘 대신 무지개 왁뿌볼
        for (int size : new int[]{16, 32, 48, 64, 128, 256}) {
            stage.getIcons().add(client.ui.ToyArt.image(5, size / 2.0));
        }
        stage.setMinWidth(1000);
        stage.setMinHeight(720);
        showLogin(null);
        stage.show();
    }

    @Override
    public void stop() {
        clearGames();
        if (roomPoll != null) roomPoll.stop();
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
        clearGames();
        session.setNoticeListener(this::showToast);
        mainView = new MainView(session, this::openClaw, () -> openGame(true), () -> openGame(false));
        session.setGameListener(this::onGameMessage);
        session.joinedRooms.addListener((ListChangeListener<Session.RoomState>) change -> {
            while (change.next()) {
                for (Session.RoomState removed : change.getRemoved()) {
                    client.ui.GameView view = games.remove(removed.name);
                    if (view != null) {
                        view.onHide(stage.getScene());
                        view.dispose();
                        if (view == gameView) {
                            gameView = null;
                            swap(mainView);
                        }
                    }
                }
            }
        });
        clawView = null;
        swap(mainView);
        stage.setTitle("왁뿌톡 — " + session.nickname());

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
        clearGames();
        clawView = null;
        showLogin("서버와 연결이 끊어졌어요.");
    }

    private void clearGames() {
        if (gameView != null) gameView.onHide(stage.getScene());
        games.values().forEach(client.ui.GameView::dispose);
        games.clear();
        gameView = null;
    }

    private void openClaw() {
        if (gameView != null) gameView.onHide(stage.getScene());
        if (clawView == null) clawView = new ClawView(session, this::closeClaw);
        swap(clawView);
        clawView.onShow(stage.getScene());
    }

    private void closeClaw() {
        clawView.onHide(stage.getScene());
        swap(mainView);
    }

    /** 화살(arrow=true) 또는 타자 퀴즈 화면을 연다. 지금 보고 있는 방에서 진행된다. */
    private client.ui.GameView openGame(boolean arrow) {
        if (!session.hasRoom()) {
            showToast("먼저 채팅방에 들어가 주세요. 같은 방 친구들과 함께 하는 게임이에요.");
            return null;
        }
        client.ui.GameView view = gameFor(session.currentRoom.get(), arrow);
        if (gameView != null) gameView.onHide(stage.getScene());
        gameView = view;
        if (clawView != null) clawView.onHide(stage.getScene());
        swap(gameView);
        gameView.onShow(stage.getScene());
        return gameView;
    }

    private client.ui.GameView gameFor(String room, boolean arrow) {
        client.ui.GameView view = games.get(room);
        boolean same = view != null && (arrow ? view instanceof client.ui.ArrowView : view instanceof client.ui.TypingView);
        if (!same) {
            if (view != null) {
                view.onHide(stage.getScene());
                view.dispose();
            }
            view = arrow ? new client.ui.ArrowView(session, room, this::closeGame)
                    : new client.ui.TypingView(session, room, this::closeGame);
            games.put(room, view);
        }
        return view;
    }

    private void closeGame() {
        if (gameView != null) gameView.onHide(stage.getScene());
        swap(mainView);
    }

    /** 게임 메시지: 지금 방의 게임이 시작되면 모두의 화면을 게임으로 바꾼다 */
    private void onGameMessage(common.Message m) {
        if (session == null || session.room(m.getRoom()) == null) return;
        boolean arrow = m.getType().startsWith("ARROW_");
        boolean isStart = m.getType().equals(common.Protocol.ARROW_START) || m.getType().equals(common.Protocol.TYPING_START);
        client.ui.GameView view = games.get(m.getRoom());
        if (isStart) {
            view = gameFor(m.getRoom(), arrow);
            if (m.getRoom().equals(session.currentRoom.get())) openGame(arrow);
        }
        // 게임 화면을 잠시 닫아 둔 상태에서도 점수와 결과는 계속 받아 둔다
        if (view != null) view.handle(m);
    }

    /**
     * 한글 입력 중(조합 중)에는 커서(세로 막대)를 숨긴다.
     * JavaFX는 조합 중인 글자 '앞'에 커서를 그려서 거슬리기 때문에, 조합이 끝날 때까지 감췄다가 다시 보인다.
     * 장면(scene) 전체에 한 번만 걸어 두면 모든 입력칸에 적용된다.
     */
    private static void hideCaretWhileComposing(Scene scene) {
        scene.addEventFilter(javafx.scene.input.InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, e -> {
            if (e.getTarget() instanceof javafx.scene.control.TextInputControl field) {
                boolean composing = !e.getComposed().isEmpty();
                field.getStyleClass().remove("composing");
                if (composing) field.getStyleClass().add("composing");
            }
        });
        // 조합 중에 다른 곳을 누르면 커서를 다시 보이게 한다
        scene.focusOwnerProperty().addListener((o, before, now) -> {
            if (before != null) before.getStyleClass().remove("composing");
        });
    }

    /**
     * 효과음: 입력칸에서 타자를 칠 때마다 키보드 소리, 마우스를 누를 때마다 작은 왁스 '바삭'.
     * 장면(scene) 전체에 걸어 두어서 채팅, 닉네임, 게임 입력칸과 모든 버튼에 똑같이 적용된다.
     */
    private static void addInputSounds(Scene scene) {
        scene.addEventFilter(javafx.scene.input.InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, e -> client.ui.SoundFx.key());
        scene.addEventFilter(javafx.scene.input.KeyEvent.KEY_TYPED, e -> {
            if (!(e.getTarget() instanceof javafx.scene.control.TextInputControl)) return;
            String ch = e.getCharacter();
            if (!ch.isEmpty() && ch.charAt(0) >= ' ' && ch.charAt(0) != 127) client.ui.SoundFx.key();
        });
        scene.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.BACK_SPACE && e.getTarget() instanceof javafx.scene.control.TextInputControl) {
                client.ui.SoundFx.key();
            }
        });
        scene.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
            if (e.isPrimaryButtonDown()) client.ui.SoundFx.click();
        });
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
