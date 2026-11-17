package client.ui;

import client.Session;
import common.Message;
import common.Protocol;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.CubicCurve;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Path;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.QuadCurveTo;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * 풀뽑기 타자 퀴즈 (한컴타자연습 '산성비' 방식).
 * 서버가 심은 단어(풀 씨앗)가 하늘에서 떨어진다. 땅에 닿기 전에 정확히 입력하면 뽑고 1점.
 * 같은 단어는 먼저 친 사람만 점수를 얻는다 (서버 판정).
 */
public class TypingView extends GameView {
    private static final double FW = 1080, FH = 560, GROUND = FH - 92;

    private final Pane field = new Pane();
    private final Pane wordLayer = new Pane();
    private final TextField input = new TextField();
    private final Map<Integer, Drop> drops = new HashMap<>();
    private double lifeSeconds = 8;

    /** 떨어지는 단어 하나 */
    private static final class Drop {
        final int id;
        final String word;
        final StackPane chip;
        final Text typed = new Text(), rest = new Text();
        Timeline fall;

        Drop(int id, String word) {
            this.id = id;
            this.word = word;
            typed.getStyleClass().add("word-typed");
            rest.getStyleClass().add("word-rest");
            rest.setText(word);
            TextFlow flow = new TextFlow(typed, rest);
            Circle seed = new Circle(4, Color.web("#7bd88f"));
            HBox content = new HBox(7, seed, flow);
            content.setAlignment(Pos.CENTER);
            chip = new StackPane(content);
            chip.getStyleClass().add("word-chip");
        }

        /** 입력 중인 글자와 앞부분이 같으면 그만큼 색을 바꾼다 */
        void highlight(String text) {
            int n = !text.isEmpty() && word.startsWith(text) ? text.length() : 0;
            typed.setText(word.substring(0, n));
            rest.setText(word.substring(n));
            if (n > 0) { if (!chip.getStyleClass().contains("word-chip-match")) chip.getStyleClass().add("word-chip-match"); }
            else chip.getStyleClass().remove("word-chip-match");
        }
    }

    public TypingView(Session session, Runnable onBack) {
        super(session, "풀뽑기 타자 퀴즈", onBack);
        buildField();

        input.setPromptText("떨어지는 단어를 입력하고 Enter");
        input.getStyleClass().add("typing-input");
        input.setMaxWidth(420);
        input.setOnAction(e -> {
            session.sendTypingAnswer(input.getText());
            input.clear();
        });
        input.textProperty().addListener((o, a, b) -> drops.values().forEach(d -> d.highlight(b.trim())));
        input.setDisable(true);

        StackPane board = new StackPane(field);
        board.setMaxSize(FW, FH);
        StackPane.setAlignment(input, Pos.BOTTOM_CENTER);
        StackPane.setMargin(input, new Insets(0, 0, 24, 0));
        board.getChildren().add(input);
        stage.getChildren().add(board);

        showLobby("풀뽑기 타자 퀴즈",
                "하늘에서 풀 씨앗(단어)이 떨어져요.\n땅에 닿기 전에 똑같이 입력하고 Enter를 누르면 뽑을 수 있어요.\n"
                        + "같은 단어는 먼저 친 사람이 1점! 제한 시간이 끝나면 점수가 가장 높은 사람이 우승해요.\n(2명 이상일 때 시작할 수 있어요)",
                session::startTypingGame);
    }

    // ===================== 서버 메시지 =====================

    @Override
    public void handle(Message m) {
        switch (m.getType()) {
            case Protocol.TYPING_START -> {
                String[] p = m.getPayload().split(",");
                lifeSeconds = p.length > 1 ? Double.parseDouble(p[1].trim()) : 8;
                drops.values().forEach(d -> { if (d.fall != null) d.fall.stop(); });
                drops.clear();
                wordLayer.getChildren().clear();
                beginRound(Integer.parseInt(p[0].trim()));
                input.setDisable(false);
                input.clear();
                Platform.runLater(input::requestFocus);
            }
            case Protocol.TYPING_WORD -> {
                int colon = m.getPayload().indexOf(':');
                spawn(Integer.parseInt(m.getPayload().substring(0, colon)), m.getPayload().substring(colon + 1));
            }
            case Protocol.TYPING_HIT -> {
                int id = Integer.parseInt(m.getPayload().substring(0, m.getPayload().indexOf(':')));
                addScore(m.getSender(), 1);
                pluck(id, m.getSender());
            }
            case Protocol.TYPING_MISS -> wilt(Integer.parseInt(m.getPayload().substring(0, m.getPayload().indexOf(':'))));
            case Protocol.TYPING_WRONG -> shake();
            case Protocol.TYPING_END -> {
                input.setDisable(true);
                drops.values().forEach(this::wiltNode);
                drops.clear();
                showResults(m.getSender(), m.getPayload(), session::startTypingGame);
            }
            default -> { }
        }
    }

    // ===================== 단어 연출 =====================

    private void spawn(int id, String word) {
        Drop d = new Drop(id, word);
        drops.put(id, d);
        d.highlight(input.getText().trim());
        wordLayer.getChildren().add(d.chip);
        d.chip.applyCss();
        d.chip.layout();
        double w = Math.max(80, d.chip.prefWidth(-1));
        double x = 40 + new Random(id * 7919L).nextDouble() * (FW - 80 - w);     // 번호로 위치를 정해서 모두의 화면이 비슷하다
        d.chip.setLayoutX(x);
        d.chip.setLayoutY(-50);
        d.chip.setOpacity(0);
        d.fall = new Timeline(
                new KeyFrame(Anim.ms(260), new KeyValue(d.chip.opacityProperty(), 1)),
                new KeyFrame(Anim.ms(lifeSeconds * 1000), new KeyValue(d.chip.layoutYProperty(), GROUND - 34, javafx.animation.Interpolator.LINEAR)));
        d.fall.play();
    }

    /** 누군가 뽑았다: 위로 쏙 뽑혀 올라가며 사라진다 */
    private void pluck(int id, String who) {
        Drop d = drops.remove(id);
        if (d == null) return;
        if (d.fall != null) d.fall.stop();
        Color c = Theme.avatarColor(who);
        d.chip.getStyleClass().add("word-chip-hit");
        Label tag = new Label("+1 " + who);
        tag.getStyleClass().add("float-score");
        tag.setTextFill(c.brighter());
        tag.setLayoutX(d.chip.getLayoutX());
        tag.setLayoutY(d.chip.getLayoutY() - 26);
        wordLayer.getChildren().add(tag);
        Timeline t = new Timeline(
                new KeyFrame(Anim.ms(120), new KeyValue(d.chip.scaleXProperty(), 1.15, Anim.EASE_OUT),
                        new KeyValue(d.chip.scaleYProperty(), 1.15, Anim.EASE_OUT)),
                new KeyFrame(Anim.ms(520), new KeyValue(d.chip.translateYProperty(), -60, Anim.EASE_IN),
                        new KeyValue(d.chip.opacityProperty(), 0, Anim.EASE_IN),
                        new KeyValue(tag.translateYProperty(), -40, Anim.EASE_OUT)),
                new KeyFrame(Anim.ms(900), new KeyValue(tag.opacityProperty(), 0)));
        t.setOnFinished(e -> wordLayer.getChildren().removeAll(d.chip, tag));
        t.play();
        if (who.equals(session.nickname())) flashInput("typing-input-good");
    }

    /** 아무도 못 뽑았다: 땅에 닿아 시든다 */
    private void wilt(int id) {
        Drop d = drops.remove(id);
        if (d != null) wiltNode(d);
    }

    private void wiltNode(Drop d) {
        if (d.fall != null) d.fall.stop();
        d.chip.getStyleClass().add("word-chip-wilt");
        Timeline t = new Timeline(new KeyFrame(Anim.ms(600),
                new KeyValue(d.chip.opacityProperty(), 0, Anim.EASE_IN),
                new KeyValue(d.chip.scaleYProperty(), 0.6, Anim.EASE_IN),
                new KeyValue(d.chip.translateYProperty(), 14, Anim.EASE_IN)));
        t.setOnFinished(e -> wordLayer.getChildren().remove(d.chip));
        t.play();
    }

    private void shake() {
        flashInput("typing-input-bad");
        new Timeline(
                new KeyFrame(Anim.ms(0), new KeyValue(input.translateXProperty(), 0)),
                new KeyFrame(Anim.ms(60), new KeyValue(input.translateXProperty(), -10)),
                new KeyFrame(Anim.ms(120), new KeyValue(input.translateXProperty(), 9)),
                new KeyFrame(Anim.ms(180), new KeyValue(input.translateXProperty(), -6)),
                new KeyFrame(Anim.ms(240), new KeyValue(input.translateXProperty(), 3)),
                new KeyFrame(Anim.ms(300), new KeyValue(input.translateXProperty(), 0))).play();
    }

    private void flashInput(String style) {
        input.getStyleClass().removeAll("typing-input-good", "typing-input-bad");
        input.getStyleClass().add(style);
        new Timeline(new KeyFrame(Anim.ms(450), e -> input.getStyleClass().remove(style))).play();
    }

    // ===================== 배경: 밤하늘과 풀밭 =====================

    private void buildField() {
        field.setPrefSize(FW, FH);
        field.setMaxSize(FW, FH);
        Rectangle clip = new Rectangle(FW, FH);
        clip.setArcWidth(40);
        clip.setArcHeight(40);
        field.setClip(clip);

        Rectangle sky = new Rectangle(FW, FH);
        sky.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#1b2140")), new Stop(0.7, Color.web("#2b2a55")), new Stop(1, Color.web("#3d3367"))));
        Group stars = new Group();
        Random r = new Random(7);
        for (int i = 0; i < 70; i++) {
            Circle s = new Circle(r.nextDouble() * FW, r.nextDouble() * (GROUND - 80), 0.6 + r.nextDouble() * 1.3,
                    Color.rgb(255, 255, 255, 0.25 + r.nextDouble() * 0.5));
            stars.getChildren().add(s);
            Timeline tw = new Timeline(
                    new KeyFrame(Anim.ms(0), new KeyValue(s.opacityProperty(), 1)),
                    new KeyFrame(Anim.ms(1200 + r.nextInt(2000)), new KeyValue(s.opacityProperty(), 0.25)));
            tw.setAutoReverse(true);
            tw.setCycleCount(Timeline.INDEFINITE);
            tw.play();
        }
        Circle moon = new Circle(FW - 120, 86, 34, Color.web("#fff3c4"));
        moon.setEffect(new DropShadow(50, Color.web("#fff3c4", 0.6)));

        Path farHill = hill(GROUND - 30, 70, Color.web("#2f5a4a"));
        Path nearHill = hill(GROUND + 4, 46, Color.web("#3f7d57"));
        Rectangle soil = new Rectangle(0, GROUND + 40, FW, FH);
        soil.setFill(Color.web("#3f7d57"));
        Group grass = new Group();
        for (int i = 0; i < 90; i++) {
            double x = r.nextDouble() * FW, h = 8 + r.nextDouble() * 16;
            CubicCurve blade = new CubicCurve(x, GROUND + 30, x - 2, GROUND + 30 - h / 2, x + 3, GROUND + 30 - h, x + 5 + r.nextDouble() * 4, GROUND + 26 - h);
            blade.setFill(null);
            blade.setStroke(Color.web(r.nextBoolean() ? "#5fae6e" : "#77c47f", 0.9));
            blade.setStrokeWidth(2.2);
            blade.setStrokeLineCap(StrokeLineCap.ROUND);
            grass.getChildren().add(blade);
        }
        Group flowers = new Group();
        for (int i = 0; i < 9; i++) {
            double x = 40 + r.nextDouble() * (FW - 80), y = GROUND + 36 + r.nextDouble() * 30;
            flowers.getChildren().addAll(new Ellipse(x, y, 4, 4), new Circle(x, y, 1.8, Color.web("#ffe08a")));
            ((Ellipse) flowers.getChildren().get(flowers.getChildren().size() - 2)).setFill(Color.web(i % 2 == 0 ? "#ffb3c8" : "#ffffff"));
        }

        field.getChildren().addAll(sky, stars, moon, farHill, wordLayer, nearHill, soil, grass, flowers);
    }

    private static Path hill(double y, double bump, Color color) {
        Path p = new Path(new MoveTo(0, y),
                new QuadCurveTo(FW * 0.2, y - bump, FW * 0.45, y - 6),
                new QuadCurveTo(FW * 0.72, y + bump * 0.4, FW, y - bump * 0.6),
                new javafx.scene.shape.LineTo(FW, FH), new javafx.scene.shape.LineTo(0, FH),
                new javafx.scene.shape.ClosePath());
        p.setFill(color);
        p.setStroke(null);
        return p;
    }
}
