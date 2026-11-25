package client.ui;

import client.Session;
import common.Message;
import javafx.animation.KeyFrame;
import javafx.animation.Animation;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 방 친구들과 함께 하는 미니게임 화면의 공통 틀.
 * 위쪽: 뒤로 가기, 제목, 남은 시간, 점수판 / 가운데: 게임판 + 시작 전 안내, 결과 화면
 */
public abstract class GameView extends BorderPane {
    protected final Session session;
    protected final String room;
    protected final Map<String, Integer> scores = new LinkedHashMap<>();
    protected final StackPane stage = new StackPane();
    protected boolean playing;

    private final Label timeLabel = new Label();
    private final HBox scoreBar = new HBox(8);
    private final StackPane overlay = new StackPane();
    private Timeline countdown;
    private int secondsLeft;
    private final List<Animation> animations = new ArrayList<>();

    protected GameView(Session session, String title, Runnable onBack) {
        this(session, title, session.currentRoom.get(), onBack);
    }

    protected GameView(Session session, String title, String room, Runnable onBack) {
        this.session = session;
        this.room = room;
        getStyleClass().add("game-view");

        Button back = new Button("‹  채팅으로");
        back.getStyleClass().add("ghost-button");
        back.setFocusTraversable(false);
        back.setOnAction(e -> onBack.run());
        javafx.scene.Node titleLabel = Theme.candyTitle(title, 28);
        Label roomLabel = new Label("#" + room);
        roomLabel.getStyleClass().add("muted");
        VBox titleBox = new VBox(-6, titleLabel, roomLabel);
        titleBox.setAlignment(Pos.CENTER_LEFT);
        ((javafx.scene.layout.HBox) titleLabel).setAlignment(Pos.CENTER_LEFT);
        timeLabel.getStyleClass().add("game-timer");
        timeLabel.setVisible(false);
        scoreBar.setAlignment(Pos.CENTER_RIGHT);
        HBox left = new HBox(18, back, titleBox);
        left.setAlignment(Pos.CENTER_LEFT);
        left.setMinWidth(330);
        scoreBar.setMinWidth(330);
        BorderPane top = new BorderPane(timeLabel, null, scoreBar, null, left);
        BorderPane.setAlignment(timeLabel, Pos.CENTER);
        BorderPane.setAlignment(scoreBar, Pos.CENTER_RIGHT);
        top.setPadding(new Insets(14, 24, 10, 24));
        setTop(top);

        overlay.setPickOnBounds(true);
        StackPane center = new StackPane(stage, overlay);
        center.setPadding(new Insets(4, 24, 22, 24));
        setCenter(center);
    }

    /** 이 게임 종류의 서버 메시지 (이 방 것만 온다) */
    public abstract void handle(Message m);

    public void onShow(Scene scene) {}

    public void onHide(Scene scene) {}

    /** 방 퇴장 또는 연결 종료 때 해당 게임의 진행과 연출을 정리한다. */
    public void dispose() {
        playing = false;
        stopCountdown();
        animations.forEach(Animation::stop);
        animations.clear();
    }

    protected void playAnimation(Animation animation) {
        animations.add(animation);
        var onFinished = animation.getOnFinished();
        animation.setOnFinished(event -> {
            animations.remove(animation);
            if (onFinished != null) onFinished.handle(event);
        });
        animation.play();
    }

    // ===================== 공통 기능 =====================

    /** 시작 전 안내 화면 */
    protected void showLobby(String heading, String rules, Runnable onStart) {
        javafx.scene.Node h = Theme.candyTitle(heading, 34);
        Label r = new Label(rules);
        r.getStyleClass().add("overlay-text");
        r.setWrapText(true);
        r.setMaxWidth(460);
        Button start = new Button("게임 시작");
        start.getStyleClass().add("primary-button");
        start.setPrefWidth(200);
        start.setOnAction(e -> onStart.run());
        Label hint = new Label("방에 있는 사람 모두가 함께 참가해요");
        hint.getStyleClass().add("muted");
        showOverlay(card(h, r, start, hint));
    }

    /** 결과 화면. winners는 쉼표 구분, scoreText는 "민주:7,연홍:5" */
    protected void showResults(String winners, String scoreText, Runnable onRestart) {
        stopCountdown();
        secondsLeft = 0;
        timeLabel.setText("종료");
        playing = false;
        Label h = new Label("우승 " + winners.replace(",", ", "));
        h.getStyleClass().add("overlay-title");
        VBox ranking = new VBox(8);
        List<String> rows = scoreText.isBlank() ? List.of() : Arrays.asList(scoreText.split(","));
        int rank = 1;
        for (String row : rows) {
            int colon = row.lastIndexOf(':');
            if (colon < 0) continue;
            String name = row.substring(0, colon);
            Label place = new Label(rank++ + "");
            place.getStyleClass().add("rank-number");
            Label n = new Label(name.equals(session.nickname()) ? name + " (나)" : name);
            n.getStyleClass().add("rank-name");
            Region grow = new Region();
            HBox.setHgrow(grow, Priority.ALWAYS);
            Label pts = new Label(row.substring(colon + 1) + "점");
            pts.getStyleClass().add("rank-score");
            HBox line = new HBox(12, place, avatar(name, 13), n, grow, pts);
            line.setAlignment(Pos.CENTER_LEFT);
            line.getStyleClass().add("rank-row");
            if (rank == 2) line.getStyleClass().add("rank-row-first");
            ranking.getChildren().add(line);
        }
        ranking.setPrefWidth(340);
        Button again = new Button("다시 하기");
        again.getStyleClass().add("primary-button");
        again.setPrefWidth(200);
        again.setOnAction(e -> onRestart.run());
        showOverlay(card(h, ranking, again));
    }

    protected void hideOverlay() {
        Timeline out = new Timeline(new KeyFrame(Anim.ms(200), new KeyValue(overlay.opacityProperty(), 0, Anim.EASE_IN)));
        out.setOnFinished(e -> { overlay.getChildren().clear(); overlay.setMouseTransparent(true); });
        out.play();
        animateBlur(0);
    }

    /** 안내/결과 창이 뜨면 뒤의 게임판을 흐리고 어둡게 한다 */
    private final javafx.scene.effect.GaussianBlur blur = new javafx.scene.effect.GaussianBlur(0);
    private final javafx.scene.effect.ColorAdjust dim = new javafx.scene.effect.ColorAdjust();

    private void animateBlur(double amount) {
        dim.setInput(blur);
        stage.setEffect(dim);
        new Timeline(new KeyFrame(Anim.ms(320),
                new KeyValue(blur.radiusProperty(), amount * 12, Anim.EASE_OUT),
                new KeyValue(dim.brightnessProperty(), amount * 0.25, Anim.EASE_OUT),
                new KeyValue(dim.saturationProperty(), -amount * 0.2, Anim.EASE_OUT))).play();
    }

    private void showOverlay(Node content) {
        overlay.getChildren().setAll(content);
        overlay.setMouseTransparent(false);
        overlay.getStyleClass().setAll("game-overlay");
        overlay.setOpacity(0);
        animateBlur(1);
        content.setScaleX(0.92);
        content.setScaleY(0.92);
        new Timeline(new KeyFrame(Anim.ms(320),
                new KeyValue(overlay.opacityProperty(), 1, Anim.EASE_OUT),
                new KeyValue(content.scaleXProperty(), 1, Anim.BACK_OUT),
                new KeyValue(content.scaleYProperty(), 1, Anim.BACK_OUT))).play();
    }

    private static VBox card(Node... nodes) {
        VBox box = new VBox(16, nodes);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("overlay-card");
        box.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        box.setPadding(new Insets(28, 36, 28, 36));
        return box;
    }

    /** 게임 시작: 점수판을 방 참여자로 채우고 시간을 센다 */
    protected void beginRound(int seconds) {
        scores.clear();
        Session.RoomState rs = session.room(room);
        if (rs != null) for (String u : rs.users) scores.put(u, 0);
        refreshScores(null);
        playing = true;
        hideOverlay();
        stopCountdown();
        secondsLeft = seconds;
        timeLabel.setText(format(secondsLeft));
        timeLabel.setVisible(true);
        timeLabel.getStyleClass().remove("urgent");
        countdown = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            secondsLeft = Math.max(0, secondsLeft - 1);
            timeLabel.setText(format(secondsLeft));
            if (secondsLeft <= 10 && !timeLabel.getStyleClass().contains("urgent")) timeLabel.getStyleClass().add("urgent");
        }));
        countdown.setCycleCount(seconds);
        countdown.play();
    }

    private void stopCountdown() {
        if (countdown != null) countdown.stop();
    }

    private static String format(int s) { return String.format("%d:%02d", s / 60, s % 60); }

    protected void addScore(String name, int points) {
        scores.merge(name, points, Integer::sum);
        refreshScores(name);
    }

    private void refreshScores(String bumped) {
        scoreBar.getChildren().clear();
        scores.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(e -> {
            Label n = new Label(e.getKey());
            n.getStyleClass().add("score-name");
            Label v = new Label(String.valueOf(e.getValue()));
            v.getStyleClass().add("score-value");
            HBox chip = new HBox(8, avatar(e.getKey(), 11), n, v);
            chip.setAlignment(Pos.CENTER_LEFT);
            chip.getStyleClass().add("score-chip");
            chip.setMaxHeight(Region.USE_PREF_SIZE);
            if (e.getKey().equals(session.nickname())) chip.getStyleClass().add("score-chip-me");
            scoreBar.getChildren().add(chip);
            if (e.getKey().equals(bumped)) {
                chip.setScaleX(1.18);
                chip.setScaleY(1.18);
                new Timeline(new KeyFrame(Anim.ms(380),
                        new KeyValue(chip.scaleXProperty(), 1, Anim.BACK_OUT),
                        new KeyValue(chip.scaleYProperty(), 1, Anim.BACK_OUT))).play();
            }
        });
    }

    protected static StackPane avatar(String name, double r) {
        Circle c = new Circle(r, Theme.avatarColor(name));
        Label l = new Label(name.isEmpty() ? "?" : name.substring(0, 1));
        l.getStyleClass().add("avatar-letter-small");
        return new StackPane(c, l);
    }
}
