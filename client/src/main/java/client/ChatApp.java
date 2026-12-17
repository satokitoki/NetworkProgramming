package client;

import client.net.Connection;
import client.ui.Anim;
import client.ui.ClawView;
import client.ui.LoginView;
import client.ui.MainView;
import client.ui.MessengerView;
import client.ui.CollectionView;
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
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import javafx.util.Duration;
import java.util.HashMap;
import java.util.Map;

public class ChatApp extends Application {
    private final StackPane root = new StackPane();
    private final StackPane content = new StackPane();
    private final Label toast = new Label();
    private SequentialTransition toastAnim;

    private Stage stage;
    private Connection connection;
    private Session session;
    private MessengerView mainView;
    private Timeline roomPoll;
    private ClawView clawView;
    private final Map<String, client.ui.GameView> games = new HashMap<>();
    private final Map<String, Stage> conversations = new HashMap<>();
    private final Map<String, MainView> conversationViews = new HashMap<>();
    private final Map<String, Stage> gameWindows = new HashMap<>();
    private Stage clawWindow, collectionWindow, settingsWindow;
    private CollectionView collectionView;
    private String stylesheet;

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

        stylesheet = Theme.stylesheet();
        Scene scene = new Scene(root, 440, 780);
        scene.getStylesheets().add(stylesheet);
        hideCaretWhileComposing(scene);
        addInputSounds(scene);
        stage.setScene(scene);
        stage.initStyle(javafx.stage.StageStyle.UNDECORATED);
        javafx.scene.layout.BorderPane frame = new javafx.scene.layout.BorderPane(root);
        frame.setTop(new client.ui.WindowChrome(stage));
        frame.getStyleClass().add("retro-window-frame");
        scene.setRoot(frame);
        Region resize = new Region();
        resize.setPrefSize(12, 12);
        resize.setMaxSize(12, 12);
        resize.setCursor(javafx.scene.Cursor.SE_RESIZE);
        StackPane.setAlignment(resize, Pos.BOTTOM_RIGHT);
        root.getChildren().add(resize);
        resize.setOnMouseDragged(e -> {
            if (!stage.isMaximized()) {
                stage.setWidth(Math.max(stage.getMinWidth(), e.getScreenX() - stage.getX() + 5));
                stage.setHeight(Math.max(stage.getMinHeight(), e.getScreenY() - stage.getY() + 5));
            }
        });
        stage.setTitle("왁뿌톡 (WakppuTalk)");

        for (int size : new int[]{16, 32, 48, 64, 128, 256}) {
            stage.getIcons().add(client.ui.ToyArt.image(5, size / 2.0));
        }
        stage.setMinWidth(420);
        stage.setMinHeight(720);
        stage.setOnCloseRequest(e -> stop());
        showLogin(null);
        stage.show();
    }

    @Override
    public void stop() {
        closeChildWindows();
        if (roomPoll != null) roomPoll.stop();
        if (connection != null) connection.close();
    }

    private void showLogin(String error) {
        LoginView login = new LoginView(this::connect);
        swap(login);
        if (error != null) login.showError(error);
        Platform.runLater(login::focus);
    }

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
        closeChildWindows();
        session.setNoticeListener(this::showToast);
        mainView = new MessengerView(session, this::requestRoom, this::openClaw, this::openCollection, this::openSettings,
                () -> openGame(session.currentRoom.get(), true), () -> openGame(session.currentRoom.get(), false));
        session.setRoomReadPredicate(room -> {
            Stage window = conversations.get(room);
            return window != null && window.isShowing() && window.isFocused() && !window.isIconified();
        });
        session.currentRoom.addListener((o, before, after) -> {
            if (session != null && session.room(after) != null) openConversation(after);
        });
        session.setGameListener(this::onGameMessage);
        session.joinedRooms.addListener((ListChangeListener<Session.RoomState>) change -> {
            while (change.next()) {
                for (Session.RoomState removed : change.getRemoved()) {
                    if (clawWindow != null) clawWindow.hide();
                    Stage chat = conversations.remove(removed.name);
                    if (chat != null) chat.close();
                    MainView chatView = conversationViews.remove(removed.name);
                    if (chatView != null) chatView.dispose();
                    Stage game = gameWindows.remove(removed.name);
                    if (game != null) game.close();
                    client.ui.GameView view = games.remove(removed.name);
                    if (view != null) {
                        view.dispose();
                    }
                }
            }
        });
        clawView = null;
        swap(mainView);
        stage.setTitle("왁뿌톡 — " + session.nickname());
        stage.setMinWidth(460);
        stage.setMinHeight(560);
        stage.setWidth(520);
        stage.setHeight(640);
        session.requestRoomList();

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
        if (roomPoll != null) roomPoll.stop();
        closeChildWindows();
        session = null;
        stage.setTitle("왁뿌톡 (WakppuTalk)");
        stage.setMinWidth(420);
        stage.setMinHeight(720);
        stage.setWidth(440);
        stage.setHeight(800);
        showLogin("서버와 연결이 끊어졌어요.");
    }

    private void closeChildWindows() {
        new java.util.ArrayList<>(conversations.values()).forEach(Stage::close);
        conversations.clear();
        conversationViews.values().forEach(MainView::dispose);
        conversationViews.clear();
        gameWindows.values().forEach(Stage::close);
        gameWindows.clear();
        games.values().forEach(client.ui.GameView::dispose);
        games.clear();
        if (clawWindow != null) clawWindow.close();
        if (collectionWindow != null) collectionWindow.close();
        if (settingsWindow != null) settingsWindow.close();
        clawWindow = null;
        clawView = null;
        collectionWindow = null;
        settingsWindow = null;
        if (mainView != null) mainView.dispose();
        mainView = null;
    }

    private void requestRoom(String room) {
        if (session == null) return;
        session.joinRoom(room);
        if (session.room(room) != null) openConversation(room);
    }

    private void openConversation(String room) {
        Stage existing = conversations.get(room);
        if (existing != null) {
            existing.setIconified(false);
            existing.show();
            existing.toFront();
            return;
        }
        MainView view = new MainView(session, () -> openClaw(room),
                () -> openGame(room, true), () -> openGame(room, false), room);
        Stage window = child("대화 · " + room + " — " + session.nickname(), view, 820, 640, 740, 530);
        conversations.put(room, window);
        conversationViews.put(room, view);
        window.focusedProperty().addListener((o, before, focused) -> {
            if (focused && session != null && session.room(room) != null) {
                session.currentRoom.set(room);
                session.room(room).unread.set(0);
            }
        });
        window.setOnHidden(e -> {
            conversations.remove(room, window);
            conversationViews.remove(room, view);
            view.dispose();
        });
        window.show();
    }

    private Stage child(String title, Node node, double width, double height, double minWidth, double minHeight) {
        Stage window = new Stage();
        window.initOwner(stage);
        window.setTitle(title);
        window.getIcons().addAll(stage.getIcons());
        StackPane pane = new StackPane(node);
        pane.getStyleClass().add("app-root");
        pane.setStyle("-fx-font-family: '" + Theme.fontFamily() + "';");
        Scene scene = new Scene(pane, width, height);
        scene.getStylesheets().add(stylesheet);
        hideCaretWhileComposing(scene);
        addInputSounds(scene);
        window.setScene(scene);
        window.setMinWidth(minWidth);
        window.setMinHeight(minHeight);
        javafx.geometry.Rectangle2D bounds = javafx.stage.Screen.getScreensForRectangle(stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight())
                .stream().findFirst().orElse(javafx.stage.Screen.getPrimary()).getVisualBounds();
        double offset = conversations.size() * 24;
        window.setX(Math.max(bounds.getMinX(), Math.min(stage.getX() + stage.getWidth() + 16 + offset, bounds.getMaxX() - width - 16)));
        window.setY(Math.max(bounds.getMinY(), Math.min(stage.getY() + offset, bounds.getMaxY() - height - 40)));
        return window;
    }

    private void openCollection() {
        if (collectionWindow == null) {
            collectionView = new CollectionView(session);
            collectionWindow = child("내 도감 — " + session.nickname(), collectionView, 640, 560, 610, 520);
            collectionWindow.setOnHidden(e -> {
                collectionView.dispose();
                collectionView = null;
                collectionWindow = null;
            });
        }
        collectionWindow.show();
        collectionWindow.toFront();
    }

    private void openSettings() {
        if (settingsWindow == null) {
            javafx.scene.control.CheckBox sound = new javafx.scene.control.CheckBox("효과음 켜기");
            sound.setSelected(client.ui.SoundFx.isEnabled());
            sound.selectedProperty().addListener((o, before, after) -> client.ui.SoundFx.setEnabled(after));
            Label title = new Label("소리 설정");
            title.getStyleClass().add("card-title");
            Label hint = new Label("뽑기 · 게임 · 클릭 · 타자 효과음을 켜고 꺼요");
            hint.setWrapText(true);
            hint.getStyleClass().add("muted");
            javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(12, title, sound, hint);
            box.setPadding(new Insets(24));
            settingsWindow = child("설정 — " + session.nickname(), box, 390, 220, 360, 220);
            settingsWindow.setOnHidden(e -> settingsWindow = null);
        }
        settingsWindow.show();
        settingsWindow.toFront();
    }

    private void openClaw() {
        openClaw(session.hasRoom() ? session.currentRoom.get() : "");
    }

    private void openClaw(String room) {
        if (clawWindow != null && clawWindow.isShowing()) {
            clawWindow.toFront();
            return;
        }
        if (!room.isBlank()) session.currentRoom.set(room);
        if (clawView == null) clawView = new ClawView(session, () -> clawWindow.hide());
        if (clawWindow == null) {
            clawWindow = child("왁뿌 뽑기 — " + session.nickname(), clawView, 1180, 780, 1120, 740);
            clawWindow.setOnHidden(e -> clawView.onHide(clawWindow.getScene()));
        }
        clawView.onShow(clawWindow.getScene());
        clawWindow.show();
        clawWindow.toFront();
    }

    private client.ui.GameView openGame(String room, boolean arrow) {
        if (session.room(room) == null) {
            showToast("먼저 채팅방에 들어가 주세요. 같은 방 친구들과 함께 하는 게임이에요.");
            return null;
        }
        client.ui.GameView running = games.get(room);
        if (running != null && running.isPlaying()
                && (arrow != (running instanceof client.ui.ArrowView))) {
            showToast("이 방에서 진행 중인 게임을 먼저 마쳐 주세요.");
            arrow = running instanceof client.ui.ArrowView;
        }
        client.ui.GameView view = gameFor(room, arrow);
        Stage window = gameWindows.get(room);
        if (window == null) {
            window = child((arrow ? "화살 표적" : "왁스 깨기") + " · " + room + " — " + session.nickname(), view, 1180, 780, 1000, 720);
            Stage gameWindow = window;
            window.setOnHidden(e -> view.onHide(gameWindow.getScene()));
            gameWindows.put(room, window);
        }
        if (!window.isShowing()) view.onShow(window.getScene());
        window.show();
        window.toFront();
        return view;
    }

    private client.ui.GameView gameFor(String room, boolean arrow) {
        client.ui.GameView view = games.get(room);
        boolean same = view != null && (arrow ? view instanceof client.ui.ArrowView : view instanceof client.ui.TypingView);
        if (!same) {
            if (view != null) {
                Stage window = gameWindows.remove(room);
                if (window != null) window.close();
                view.dispose();
            }
            Runnable back = () -> {
                Stage window = gameWindows.get(room);
                if (window != null) window.hide();
                if (session.room(room) != null) openConversation(room);
            };
            view = arrow ? new client.ui.ArrowView(session, room, back)
                    : new client.ui.TypingView(session, room, back);
            games.put(room, view);
        }
        return view;
    }

    // 다른 방을 보고 있어도 참가 중인 게임의 점수와 종료 상태는 갱신한다.
    private void onGameMessage(common.Message m) {
        if (session == null || session.room(m.getRoom()) == null) return;
        boolean arrow = m.getType().startsWith("ARROW_");
        boolean isStart = m.getType().equals(common.Protocol.ARROW_START) || m.getType().equals(common.Protocol.TYPING_START);
        client.ui.GameView view = games.get(m.getRoom());
        if (isStart) {
            view = gameFor(m.getRoom(), arrow);
            if (conversations.containsKey(m.getRoom())) openGame(m.getRoom(), arrow);
        }

        if (view != null) view.handle(m);
    }

    private static void hideCaretWhileComposing(Scene scene) {
        scene.addEventFilter(javafx.scene.input.InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, e -> {
            if (e.getTarget() instanceof javafx.scene.control.TextInputControl field) {
                boolean composing = !e.getComposed().isEmpty();
                field.getStyleClass().remove("composing");
                if (composing) field.getStyleClass().add("composing");
            }
        });

        scene.focusOwnerProperty().addListener((o, before, now) -> {
            if (before != null) before.getStyleClass().remove("composing");
        });
    }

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

    private void showToast(String text) {
        if (mainView != null) mainView.showNotice(text);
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
