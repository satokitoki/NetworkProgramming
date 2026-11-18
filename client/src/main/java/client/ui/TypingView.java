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
import javafx.scene.Node;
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
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.ClosePath;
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
 * 왁스 깨기 타자 퀴즈 (한컴타자연습 '산성비' 방식).
 * 서버가 보낸 단어가 하늘에서 떨어진다. 땅에 닿기 전에 정확히 입력하면 뽑고 1점.
 * 같은 단어는 먼저 친 사람만 점수를 얻는다 (서버 판정).
 */
public class TypingView extends GameView {
    private static final double FW = 1080, FH = 560, GROUND = FH - 92;
    private static final int TOY_KINDS = common.ToyCatalog.size();

    private final Pane field = new Pane();
    private final Pane wordLayer = new Pane();
    private final TextField input = new TextField();
    private final Map<Integer, Drop> drops = new HashMap<>();
    private double lifeSeconds = 8;

    /** 떨어지는 단어 하나: 말랑한 왁뿌 말랑이 위에 단어가 적혀 있다 */
    private static final class Drop {
        final int id;
        final String word;
        final StackPane chip;
        final Path blob;
        final Text typed = new Text(), rest = new Text();
        final Color color;
        Timeline fall, jiggle;

        Drop(int id, String word) {
            this.id = id;
            this.word = word;
            this.color = ToyArt.color(Math.floorMod(id * 7, TOY_KINDS));
            for (Text t : new Text[]{typed, rest}) t.setFont(Theme.display(24));
            typed.setFill(Color.web("#ff4f93"));
            rest.setFill(Color.web("#4b3552"));
            rest.setText(word);
            TextFlow flow = new TextFlow(typed, rest);

            Text measure = new Text(word);          // 단어 크기를 재서 말랑이 크기를 정한다
            measure.setFont(Theme.display(24));
            double textW = measure.getLayoutBounds().getWidth();
            double textH = measure.getLayoutBounds().getHeight();
            double w = textW + 80, h = Math.max(56, textH + 24);
            blob = mochi(w, h, color);

            Group face = new Group(
                    new Ellipse(4, 0, 2.4, 3), new Ellipse(16, 0, 2.4, 3),
                    new Ellipse(0, 6, 3.6, 2.1), new Ellipse(20, 6, 3.6, 2.1));
            ((Ellipse) face.getChildren().get(0)).setFill(Color.web("#4b3552"));
            ((Ellipse) face.getChildren().get(1)).setFill(Color.web("#4b3552"));
            ((Ellipse) face.getChildren().get(2)).setFill(Color.web("#ff7fa8", 0.45));
            ((Ellipse) face.getChildren().get(3)).setFill(Color.web("#ff7fa8", 0.45));
            flow.setMaxWidth(textW + 4);
            flow.setPrefWidth(textW + 4);
            HBox content = new HBox(8, face, flow);       // 왼쪽에 말랑이 얼굴, 오른쪽에 단어
            content.setAlignment(Pos.CENTER);
            flow.setTranslateY(6);   // 동글 글꼴의 윗여백만큼 글자를 살짝 내린다

            chip = new StackPane(blob, content);
            chip.setPrefSize(w, h);
            chip.setMaxSize(w, h);
            chip.getStyleClass().add("word-chip");
        }

        /** 말랑이 모양: 위는 둥글고 아래는 살짝 퍼진 모찌 모양 + 왁스 광택 */
        private static Path mochi(double w, double h, Color c) {
            Path p = new Path(
                    new MoveTo(w * 0.2, h * 0.04),
                    new CubicCurveTo(w * 0.45, -h * 0.04, w * 0.55, -h * 0.04, w * 0.8, h * 0.04),
                    new CubicCurveTo(w * 1.0, h * 0.12, w * 1.03, h * 0.72, w * 0.92, h * 0.9),
                    new CubicCurveTo(w * 0.8, h * 1.03, w * 0.2, h * 1.03, w * 0.08, h * 0.9),
                    new CubicCurveTo(-w * 0.03, h * 0.72, 0, h * 0.12, w * 0.2, h * 0.04),
                    new ClosePath());
            p.setFill(ToyArt.wax(c));
            p.setStroke(c.deriveColor(0, 1.1, 0.88, 1));
            p.setStrokeWidth(2);
            p.setEffect(new DropShadow(12, 0, 5, c.deriveColor(0, 1, 0.7, 0.45)));
            return p;
        }

        /** 입력 중인 글자와 앞부분이 같으면 그만큼 색을 바꾸고 말랑이를 반짝이게 한다 */
        void highlight(String text) {
            int n = !text.isEmpty() && word.startsWith(text) ? text.length() : 0;
            typed.setText(word.substring(0, n));
            rest.setText(word.substring(n));
            blob.setStroke(n > 0 ? Color.web("#ffbf3d") : color.deriveColor(0, 1.1, 0.88, 1));
            blob.setStrokeWidth(n > 0 ? 4 : 2);
        }
    }

    public TypingView(Session session, Runnable onBack) {
        super(session, "왁스 깨기 타자 퀴즈", onBack);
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
        // 타자를 칠 때마다 '보글' 소리. 한글은 조합 중 이벤트로, 영어·숫자는 KEY_TYPED로 알 수 있다.
        input.addEventFilter(javafx.scene.input.InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, e -> SoundFx.bubble());
        input.addEventFilter(javafx.scene.input.KeyEvent.KEY_TYPED, e -> {
            String ch = e.getCharacter();
            if (!ch.isEmpty() && ch.charAt(0) >= ' ' && ch.charAt(0) != 127) SoundFx.bubble();
        });
        input.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.BACK_SPACE) SoundFx.bubble();
        });

        StackPane board = new StackPane(field);
        board.setMaxSize(FW, FH);
        StackPane.setAlignment(input, Pos.BOTTOM_CENTER);
        StackPane.setMargin(input, new Insets(0, 0, 24, 0));
        board.getChildren().add(input);
        stage.getChildren().add(board);

        showLobby("왁스 깨기 타자 퀴즈",
                "하늘에서 단어가 적힌 왁뿌볼이 떨어져요.\n바닥에 닿기 전에 똑같이 입력하고 Enter를 누르면 '파삭' 깨져요.\n"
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
        double w = d.chip.getPrefWidth();
        double x = 40 + new Random(id * 7919L).nextDouble() * (FW - 80 - w);     // 번호로 위치를 정해서 모두의 화면이 비슷하다
        d.chip.setLayoutX(x);
        d.chip.setLayoutY(-50);
        d.chip.setOpacity(0);
        d.fall = new Timeline(
                new KeyFrame(Anim.ms(260), new KeyValue(d.chip.opacityProperty(), 1)),
                new KeyFrame(Anim.ms(lifeSeconds * 1000), new KeyValue(d.chip.layoutYProperty(), GROUND - 34, javafx.animation.Interpolator.LINEAR)));
        d.fall.play();
        // 떨어지는 동안 말랑말랑 흔들린다
        d.jiggle = new Timeline(
                new KeyFrame(Anim.ms(0), new KeyValue(d.chip.scaleXProperty(), 1), new KeyValue(d.chip.scaleYProperty(), 1)),
                new KeyFrame(Anim.ms(520), new KeyValue(d.chip.scaleXProperty(), 1.06, javafx.animation.Interpolator.EASE_BOTH),
                        new KeyValue(d.chip.scaleYProperty(), 0.94, javafx.animation.Interpolator.EASE_BOTH)));
        d.jiggle.setAutoReverse(true);
        d.jiggle.setCycleCount(Timeline.INDEFINITE);
        d.jiggle.play();
    }

    /** 누군가 깼다: 왁스가 파삭 깨지며 조각이 튄다 */
    private void pluck(int id, String who) {
        Drop d = drops.remove(id);
        if (d == null) return;
        if (d.fall != null) d.fall.stop();
        if (d.jiggle != null) d.jiggle.stop();
        Color c = Theme.avatarColor(who);
        double cx = d.chip.getLayoutX() + d.chip.getWidth() / 2, cy = d.chip.getLayoutY() + d.chip.getHeight() / 2;
        WaxBurst.burst(wordLayer, cx, cy, d.color, 52);
        SoundFx.crack();
        Label tag = new Label("+1 " + who);
        tag.getStyleClass().add("float-score");
        tag.setTextFill(c.deriveColor(0, 1.2, 0.72, 1));
        tag.setLayoutX(d.chip.getLayoutX());
        tag.setLayoutY(d.chip.getLayoutY() - 26);
        wordLayer.getChildren().add(tag);
        Timeline t = new Timeline(
                new KeyFrame(Anim.ms(90), new KeyValue(d.chip.scaleXProperty(), 1.25, Anim.EASE_OUT),
                        new KeyValue(d.chip.scaleYProperty(), 0.8, Anim.EASE_OUT)),
                new KeyFrame(Anim.ms(220), new KeyValue(d.chip.scaleXProperty(), 1.5, Anim.EASE_IN),
                        new KeyValue(d.chip.scaleYProperty(), 1.5, Anim.EASE_IN),
                        new KeyValue(d.chip.opacityProperty(), 0, Anim.EASE_IN)),
                new KeyFrame(Anim.ms(520),
                        new KeyValue(tag.translateYProperty(), -40, Anim.EASE_OUT)),
                new KeyFrame(Anim.ms(900), new KeyValue(tag.opacityProperty(), 0)));
        t.setOnFinished(e -> wordLayer.getChildren().removeAll(d.chip, tag));
        t.play();
        if (who.equals(session.nickname())) flashInput("typing-input-good");
    }

    /** 아무도 못 깼다: 바닥에 닿아 말랑하게 찌그러진다 */
    private void wilt(int id) {
        Drop d = drops.remove(id);
        if (d != null) wiltNode(d);
    }

    private void wiltNode(Drop d) {
        if (d.fall != null) d.fall.stop();
        if (d.jiggle != null) d.jiggle.stop();
        d.chip.setOpacity(0.85);
        Timeline t = new Timeline(
                new KeyFrame(Anim.ms(160), new KeyValue(d.chip.scaleYProperty(), 0.6, Anim.EASE_OUT),
                        new KeyValue(d.chip.scaleXProperty(), 1.2, Anim.EASE_OUT),
                        new KeyValue(d.chip.translateYProperty(), 10, Anim.EASE_OUT)),
                new KeyFrame(Anim.ms(700), new KeyValue(d.chip.opacityProperty(), 0, Anim.EASE_IN)));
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

    // ===================== 배경: 파스텔 하늘과 사탕 언덕 =====================

    private void buildField() {
        field.setPrefSize(FW, FH);
        field.setMaxSize(FW, FH);
        Rectangle clip = new Rectangle(FW, FH);
        clip.setArcWidth(44);
        clip.setArcHeight(44);
        field.setClip(clip);
        field.setEffect(new DropShadow(26, 0, 8, Color.web("#e7a9cb", 0.45)));

        Rectangle sky = new Rectangle(FW, FH);
        sky.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#cfe9ff")), new Stop(0.6, Color.web("#f3e8ff")), new Stop(1, Color.web("#ffe3f0"))));
        Circle sun = new Circle(FW - 120, 90, 44, Color.web("#fff3b8"));
        sun.setEffect(new DropShadow(60, Color.web("#ffe08a", 0.9)));

        Random r = new Random(7);
        Group clouds = new Group();
        for (int i = 0; i < 6; i++) {
            Group cl = cloud(r.nextDouble() * FW, 40 + r.nextDouble() * 220, 0.6 + r.nextDouble() * 0.7);
            clouds.getChildren().add(cl);
            Timeline drift = new Timeline(
                    new KeyFrame(Anim.ms(0), new KeyValue(cl.translateXProperty(), 0)),
                    new KeyFrame(Anim.ms(9000 + r.nextInt(7000)), new KeyValue(cl.translateXProperty(), 40 + r.nextInt(50), javafx.animation.Interpolator.EASE_BOTH)));
            drift.setAutoReverse(true);
            drift.setCycleCount(Timeline.INDEFINITE);
            drift.play();
        }
        Group sparkles = new Group();
        for (int i = 0; i < 24; i++) {
            Node star = ToyArt.star(r.nextDouble() * FW, r.nextDouble() * (GROUND - 90), 2 + r.nextDouble() * 3);
            star.setOpacity(0.6);
            ((javafx.scene.shape.Shape) star).setFill(Color.WHITE);
            sparkles.getChildren().add(star);
            Timeline tw = new Timeline(
                    new KeyFrame(Anim.ms(0), new KeyValue(star.opacityProperty(), 0.9)),
                    new KeyFrame(Anim.ms(900 + r.nextInt(1600)), new KeyValue(star.opacityProperty(), 0.15)));
            tw.setAutoReverse(true);
            tw.setCycleCount(Timeline.INDEFINITE);
            tw.play();
        }

        Path farHill = hill(GROUND - 30, 70, Color.web("#c9f2e3"));
        Path nearHill = hill(GROUND + 4, 46, Color.web("#a3e8cf"));
        Rectangle ground = new Rectangle(0, GROUND + 40, FW, FH);
        ground.setFill(Color.web("#a3e8cf"));
        Group grass = new Group();
        for (int i = 0; i < 80; i++) {
            double x = r.nextDouble() * FW, h = 8 + r.nextDouble() * 14;
            CubicCurve blade = new CubicCurve(x, GROUND + 32, x - 2, GROUND + 32 - h / 2, x + 3, GROUND + 32 - h, x + 5 + r.nextDouble() * 4, GROUND + 28 - h);
            blade.setFill(null);
            blade.setStroke(Color.web(r.nextBoolean() ? "#7fd8b4" : "#8fe3c3"));
            blade.setStrokeWidth(2.4);
            blade.setStrokeLineCap(StrokeLineCap.ROUND);
            grass.getChildren().add(blade);
        }
        // 바닥에 흩어진 작은 왁뿌볼들
        Group toys = new Group();
        for (int i = 0; i < 7; i++) {
            javafx.scene.image.ImageView t = ToyArt.view(i % TOY_KINDS, 30 + r.nextInt(14));
            t.setLayoutX(40 + i * (FW - 80) / 7 + r.nextInt(40));
            t.setLayoutY(GROUND + 46 + r.nextInt(26));
            t.setRotate(r.nextInt(30) - 15);
            toys.getChildren().add(t);
        }

        field.getChildren().addAll(sky, sun, clouds, sparkles, farHill, wordLayer, nearHill, ground, grass, toys);
    }

    private static Group cloud(double x, double y, double scale) {
        Group g = new Group();
        for (double[] c : new double[][]{{0, 0, 26}, {28, -10, 30}, {58, 0, 24}, {30, 10, 26}}) {
            Circle p = new Circle(c[0], c[1], c[2], Color.WHITE);
            g.getChildren().add(p);
        }
        g.setOpacity(0.85);
        g.setLayoutX(x);
        g.setLayoutY(y);
        g.setScaleX(scale);
        g.setScaleY(scale);
        return g;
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
