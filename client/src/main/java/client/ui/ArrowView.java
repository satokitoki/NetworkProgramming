package client.ui;

import client.Session;
import common.ArrowPhysics;
import common.ArrowPhysics.Box;
import common.ArrowPhysics.Target;
import common.Message;
import common.Protocol;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.event.EventHandler;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Scale;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 화살 튕겨 표적 맞히기.
 * 마우스로 조준하고 클릭(또는 스페이스)하면 화살을 쏜다. 벽과 장애물에 튕긴 뒤 맞히면 보너스 점수.
 * 화살 궤적은 서버와 같은 ArrowPhysics로 계산하므로, 다른 사람이 쏜 화살도 내 화면에 똑같이 날아간다.
 */
public class ArrowView extends GameView {
    private static final double SCALE = 0.86;
    private static final double SHOT_COOLDOWN_MS = 700;

    private final Pane field = new Pane();
    private final Group targetLayer = new Group();
    private final Group boxLayer = new Group();
    private final Group effectLayer = new Group();
    private final Polyline aim = new Polyline();
    private final Group bow = new Group();
    private final Arc reload = new Arc();

    private final List<Box> boxes = new ArrayList<>();
    private final List<Target> targets = new ArrayList<>();       // 서버와 같은 순서로 맞춰 둔 판정용 목록
    private final Map<Integer, Group> targetNodes = new HashMap<>();
    private double angle = 90;
    private long lastShotAt;

    private final EventHandler<KeyEvent> keys = this::onKey;

    public ArrowView(Session session, Runnable onBack) {
        this(session, session.currentRoom.get(), onBack);
    }

    public ArrowView(Session session, String room, Runnable onBack) {
        super(session, "화살 표적", room, onBack);
        buildField();
        Group scaled = new Group(field);
        field.getTransforms().add(new Scale(SCALE, SCALE));
        stage.getChildren().add(scaled);
        showLobby("화살 표적",
                "마우스로 조준하고 클릭하면 화살이 날아가요.\n벽과 장애물에 튕겨서 표적을 맞혀 보세요.\n"
                        + "맞히면 1점, 튕긴 횟수만큼 보너스 (최대 +3).\n표적은 먼저 맞힌 사람의 것! 제한 시간 안에 점수를 모아요.",
                () -> session.startArrowGame(room));
    }

    @Override
    public void onShow(Scene scene) { scene.addEventFilter(KeyEvent.KEY_PRESSED, keys); }

    @Override
    public void onHide(Scene scene) { scene.removeEventFilter(KeyEvent.KEY_PRESSED, keys); }

    private void onKey(KeyEvent e) {
        if (!playing) return;
        if (e.getCode() == KeyCode.LEFT) setAngle(angle + 2);
        else if (e.getCode() == KeyCode.RIGHT) setAngle(angle - 2);
        else if (e.getCode() == KeyCode.SPACE) shoot();
        else return;
        e.consume();
    }

    // ===================== 서버 메시지 =====================

    @Override
    public void handle(Message m) {
        switch (m.getType()) {
            case Protocol.ARROW_START -> start(m.getPayload());
            case Protocol.ARROW_SHOT -> onShot(m.getSender(), m.getPayload());
            case Protocol.ARROW_TARGET -> {
                Target t = Target.decode(m.getPayload());
                targets.add(t);
                addTargetNode(t, 650);
            }
            case Protocol.ARROW_END -> showResults(m.getSender(), m.getPayload(), () -> session.startArrowGame(room));
            default -> { }
        }
    }

    private void start(String payload) {
        String[] parts = payload.split(";", -1);
        boxes.clear();
        targets.clear();
        targetNodes.clear();
        targetLayer.getChildren().clear();
        boxLayer.getChildren().clear();
        effectLayer.getChildren().clear();
        if (parts.length > 1 && !parts[1].isBlank()) Arrays.stream(parts[1].split(",")).map(Box::decode).forEach(boxes::add);
        if (parts.length > 2 && !parts[2].isBlank()) Arrays.stream(parts[2].split(",")).map(Target::decode).forEach(targets::add);
        for (Box b : boxes) boxLayer.getChildren().add(boxNode(b));
        int i = 0;
        for (Target t : targets) addTargetNode(t, 200 + 120 * i++);
        beginRound(Integer.parseInt(parts[0].trim()));
        updateAim();
    }

    /** 누군가 쏜 화살: 서버가 판정한 결과를 같은 궤적 계산으로 그린다 */
    private void onShot(String shooter, String payload) {
        String[] p = payload.split(":");
        double a = Integer.parseInt(p[0]) / 10.0;
        int hitId = Integer.parseInt(p[1]);
        int points = Integer.parseInt(p[2]);
        ArrowPhysics.Shot shot = ArrowPhysics.trace(a, boxes, targets);
        Target hit = null;
        if (hitId >= 0) {
            for (Target t : targets) if (t.id() == hitId) hit = t;
            targets.remove(hit);                         // 판정용 목록은 바로 맞춘다 (다음 화살 계산을 위해)
            addScore(shooter, points);
        }
        flyArrow(shooter, shot.points(), hit, points);
        updateAim();
    }

    // ===================== 조준, 발사 =====================

    private void setAngle(double a) {
        angle = ArrowPhysics.clampAngle(a);
        bow.setRotate(90 - angle);
        updateAim();
    }

    private void shoot() {
        if (!playing) return;
        long now = System.currentTimeMillis();
        if (now - lastShotAt < SHOT_COOLDOWN_MS) return;
        lastShotAt = now;
        session.shootArrow(room, angle);
        Timeline r = new Timeline(
                new KeyFrame(Anim.ms(0), new KeyValue(reload.lengthProperty(), 0)),
                new KeyFrame(Anim.ms(SHOT_COOLDOWN_MS), new KeyValue(reload.lengthProperty(), 360)));
        playAnimation(r);
        Timeline kick = new Timeline(
                new KeyFrame(Anim.ms(0), new KeyValue(bow.scaleYProperty(), 0.8)),
                new KeyFrame(Anim.ms(260), new KeyValue(bow.scaleYProperty(), 1, Anim.BACK_OUT)));
        playAnimation(kick);
    }

    /** 조준선: 첫 번째 튕김 지점까지 + 조금 더 */
    private void updateAim() {
        ArrowPhysics.Shot preview = ArrowPhysics.trace(angle, boxes, targets);
        aim.getPoints().clear();
        List<double[]> pts = preview.points();
        double budget = 900;
        for (int i = 0; i < pts.size(); i++) {
            double[] pt = pts.get(i);
            if (i > 0) {
                double[] prev = pts.get(i - 1);
                double len = Math.hypot(pt[0] - prev[0], pt[1] - prev[1]);
                if (len > budget) {
                    double t = budget / len;
                    aim.getPoints().addAll(prev[0] + (pt[0] - prev[0]) * t, prev[1] + (pt[1] - prev[1]) * t);
                    break;
                }
                budget -= len;
                if (i >= 2) budget = Math.min(budget, 160);
            }
            aim.getPoints().addAll(pt[0], pt[1]);
        }
    }

    // ===================== 화살 애니메이션 =====================

    private void flyArrow(String shooter, List<double[]> pts, Target hit, int points) {
        Color color = Theme.avatarColor(shooter);
        double[] cum = new double[pts.size()];
        for (int i = 1; i < pts.size(); i++) {
            cum[i] = cum[i - 1] + Math.hypot(pts.get(i)[0] - pts.get(i - 1)[0], pts.get(i)[1] - pts.get(i - 1)[1]);
        }
        double total = cum[cum.length - 1];

        Group arrow = arrowNode(color);
        Polyline trail = new Polyline();
        trail.setStroke(color.deriveColor(0, 1, 1, 0.55));
        trail.setStrokeWidth(3);
        trail.setStrokeLineCap(StrokeLineCap.ROUND);
        trail.setStrokeLineJoin(StrokeLineJoin.ROUND);
        effectLayer.getChildren().addAll(trail, arrow);

        DoubleProperty dist = new SimpleDoubleProperty(0);
        int[] seg = {1};
        trail.getPoints().addAll(pts.get(0)[0], pts.get(0)[1], pts.get(0)[0], pts.get(0)[1]);
        dist.addListener((o, a, b) -> {
            double d = b.doubleValue();
            while (seg[0] < pts.size() - 1 && d > cum[seg[0]]) {
                double[] corner = pts.get(seg[0]);
                trail.getPoints().addAll(corner[0], corner[1]);
                spark(corner[0], corner[1], color);
                seg[0]++;
            }
            double[] p0 = pts.get(seg[0] - 1), p1 = pts.get(seg[0]);
            double segLen = cum[seg[0]] - cum[seg[0] - 1];
            double t = segLen == 0 ? 1 : Math.min(1, (d - cum[seg[0] - 1]) / segLen);
            double x = p0[0] + (p1[0] - p0[0]) * t, y = p0[1] + (p1[1] - p0[1]) * t;
            arrow.setTranslateX(x);
            arrow.setTranslateY(y);
            arrow.setRotate(Math.toDegrees(Math.atan2(p1[1] - p0[1], p1[0] - p0[0])));
            int n = trail.getPoints().size();
            trail.getPoints().set(n - 2, x);
            trail.getPoints().set(n - 1, y);
        });
        Timeline fly = new Timeline(new KeyFrame(Anim.ms(Math.max(250, total / 1.9)), new KeyValue(dist, total, Interpolator.LINEAR)));
        fly.setOnFinished(e -> {
            if (hit != null) {
                burst(hit, color);
                WaxBurst.burst(effectLayer, hit.x(), hit.y(), Color.web("#ff8fb5"), hit.r() * 1.4);
                SoundFx.crack();
                floatText(hit.x(), hit.y() - hit.r() - 10, "+" + points + "  " + shooter, color);
                Group node = targetNodes.remove(hit.id());
                if (node != null) {
                    Timeline pop = new Timeline(new KeyFrame(Anim.ms(260),
                            new KeyValue(node.scaleXProperty(), 1.5, Anim.EASE_OUT),
                            new KeyValue(node.scaleYProperty(), 1.5, Anim.EASE_OUT),
                            new KeyValue(node.opacityProperty(), 0, Anim.EASE_OUT)));
                    pop.setOnFinished(ev -> targetLayer.getChildren().remove(node));
                    playAnimation(pop);
                }
            }
            Timeline fade = new Timeline(new KeyFrame(Anim.ms(500),
                    new KeyValue(trail.opacityProperty(), 0), new KeyValue(arrow.opacityProperty(), 0)));
            fade.setOnFinished(ev -> effectLayer.getChildren().removeAll(trail, arrow));
            playAnimation(fade);
        });
        playAnimation(fly);
    }

    private Group arrowNode(Color color) {
        Line shaft = new Line(-30, 0, 4, 0);
        shaft.setStroke(Color.web("#8b6fa0"));
        shaft.setStrokeWidth(3.5);
        shaft.setStrokeLineCap(StrokeLineCap.ROUND);
        Polygon headShape = new Polygon(14, 0, 0, -7, 3, 0, 0, 7);
        headShape.setFill(Color.web("#ff7fb4"));
        Polygon feather = new Polygon(-30, 0, -38, -7, -26, 0, -38, 7);
        feather.setFill(color);
        Group g = new Group(shaft, feather, headShape);
        g.setEffect(new DropShadow(8, color.deriveColor(0, 1, 1, 0.7)));
        return g;
    }

    private void spark(double x, double y, Color color) {
        Circle c = new Circle(x, y, 4, Color.TRANSPARENT);
        c.setStroke(color);
        c.setStrokeWidth(2);
        effectLayer.getChildren().add(c);
        Timeline t = new Timeline(new KeyFrame(Anim.ms(380),
                new KeyValue(c.radiusProperty(), 22, Anim.EASE_OUT), new KeyValue(c.opacityProperty(), 0, Anim.EASE_OUT)));
        t.setOnFinished(e -> effectLayer.getChildren().remove(c));
        playAnimation(t);
    }

    private void burst(Target t, Color color) {
        for (int i = 0; i < 2; i++) {
            Circle ring = new Circle(t.x(), t.y(), t.r(), Color.TRANSPARENT);
            ring.setStroke(i == 0 ? color : Color.WHITE);
            ring.setStrokeWidth(4);
            effectLayer.getChildren().add(ring);
            Timeline tl = new Timeline(new KeyFrame(Anim.ms(520 + i * 160),
                    new KeyValue(ring.radiusProperty(), t.r() * 2.6, Anim.EASE_OUT),
                    new KeyValue(ring.opacityProperty(), 0, Anim.EASE_OUT)));
            tl.setOnFinished(e -> effectLayer.getChildren().remove(ring));
            playAnimation(tl);
        }
        for (int i = 0; i < 14; i++) {
            double a = Math.PI * 2 * i / 14;
            Circle dot = new Circle(t.x(), t.y(), 3.5, i % 2 == 0 ? color : Color.web("#ffe08a"));
            effectLayer.getChildren().add(dot);
            Timeline tl = new Timeline(new KeyFrame(Anim.ms(560),
                    new KeyValue(dot.translateXProperty(), Math.cos(a) * 70, Anim.EASE_OUT),
                    new KeyValue(dot.translateYProperty(), Math.sin(a) * 70, Anim.EASE_OUT),
                    new KeyValue(dot.opacityProperty(), 0, Anim.EASE_IN)));
            tl.setOnFinished(e -> effectLayer.getChildren().remove(dot));
            playAnimation(tl);
        }
    }

    private void floatText(double x, double y, String text, Color color) {
        Label l = new Label(text);
        l.getStyleClass().add("float-score");
        l.setTextFill(color.deriveColor(0, 1.2, 0.72, 1));
        l.setLayoutX(x - 50);
        l.setLayoutY(y - 20);
        effectLayer.getChildren().add(l);
        Timeline t = new Timeline(
                new KeyFrame(Anim.ms(900), new KeyValue(l.translateYProperty(), -46, Anim.EASE_OUT)),
                new KeyFrame(Anim.ms(1300), new KeyValue(l.opacityProperty(), 0, Anim.EASE_IN)));
        t.setOnFinished(e -> effectLayer.getChildren().remove(l));
        playAnimation(t);
    }

    // ===================== 그림 =====================

    private void buildField() {
        double w = ArrowPhysics.W, h = ArrowPhysics.H;
        field.setPrefSize(w, h);
        Rectangle clip = new Rectangle(w, h);
        clip.setArcWidth(40);
        clip.setArcHeight(40);
        field.setClip(clip);

        Rectangle bg = new Rectangle(w, h);
        bg.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#dff1ff")), new Stop(1, Color.web("#ffeef7"))));
        Rectangle glow = new Rectangle(w, h);
        glow.setFill(new RadialGradient(0, 0, 0.5, 1.05, 0.7, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#ffc2de", 0.55)), new Stop(1, Color.TRANSPARENT)));
        Group dots = new Group();
        for (int x = 50; x < w; x += 50) {
            for (int y = 40; y < h - 60; y += 50) dots.getChildren().add(new Circle(x, y, 1.6, Color.rgb(255, 255, 255, 0.9)));
        }
        Rectangle wall = new Rectangle(3, 3, w - 6, h - 6);
        wall.setArcWidth(40);
        wall.setArcHeight(40);
        wall.setFill(Color.TRANSPARENT);
        wall.setStroke(Color.WHITE);
        wall.setStrokeWidth(7);
        wall.setEffect(new DropShadow(14, Color.web("#ffa6cc", 0.7)));
        // 바닥 발판
        Rectangle deck = new Rectangle(0, h - 46, w, 46);
        deck.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#e8dcff", 0.0)), new Stop(1, Color.web("#e8dcff", 0.95))));

        aim.setStroke(Color.web("#b58fd6", 0.8));
        aim.setStrokeWidth(2.5);
        aim.getStrokeDashArray().addAll(2.0, 10.0);
        aim.setStrokeLineCap(StrokeLineCap.ROUND);

        // 활
        double sx = ArrowPhysics.SHOOTER_X, sy = ArrowPhysics.SHOOTER_Y;
        Arc limb = new Arc(0, 0, 34, 34, 20, 140);
        limb.setType(ArcType.OPEN);
        limb.setFill(null);
        limb.setStroke(Color.web("#ff8fbd"));
        limb.setStrokeWidth(6);
        limb.setStrokeLineCap(StrokeLineCap.ROUND);
        Polyline string = new Polyline(-32, -11.6, 0, 6, 32, -11.6);    // 당겨진 시위
        string.setStroke(Color.web("#b9a3d6"));
        string.setStrokeWidth(1.6);
        Line nocked = new Line(0, 6, 0, -44);
        nocked.setStroke(Color.web("#8b6fa0"));
        nocked.setStrokeWidth(3);
        Polygon tip = new Polygon(0, -56, -6, -44, 6, -44);
        tip.setFill(Color.web("#ff7fb4"));
        bow.getChildren().addAll(limb, string, nocked, tip);
        bow.setTranslateX(sx);
        bow.setTranslateY(sy);
        bow.setEffect(new DropShadow(10, Color.web("#ff8fbd", 0.5)));

        Circle base = new Circle(sx, sy, 22);
        base.setFill(new RadialGradient(0, 0, 0.4, 0.3, 0.8, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#ffffff")), new Stop(1, Color.web("#efe4ff"))));
        base.setStroke(Color.web("#d9c6f2"));
        base.setStrokeWidth(2);
        reload.setCenterX(sx);
        reload.setCenterY(sy);
        reload.setRadiusX(27);
        reload.setRadiusY(27);
        reload.setStartAngle(90);
        reload.setLength(360);
        reload.setType(ArcType.OPEN);
        reload.setFill(null);
        reload.setStroke(Color.web("#ff6f9f"));
        reload.setStrokeWidth(3);

        field.getChildren().addAll(bg, glow, dots, deck, aim, boxLayer, targetLayer, base, reload, bow, effectLayer, wall);

        field.setOnMouseMoved(e -> aimAt(e.getX(), e.getY()));
        field.setOnMouseDragged(e -> aimAt(e.getX(), e.getY()));
        field.setOnMousePressed(e -> { aimAt(e.getX(), e.getY()); shoot(); });
        setAngle(90);
    }

    private void aimAt(double x, double y) {
        double a = Math.toDegrees(Math.atan2(ArrowPhysics.SHOOTER_Y - y, x - ArrowPhysics.SHOOTER_X));
        if (a < 0) a = a < -90 ? 180 : 0;
        setAngle(a);
    }

    private Rectangle boxNode(Box b) {
        Rectangle r = new Rectangle(b.x(), b.y(), b.w(), b.h());
        r.setArcWidth(14);
        r.setArcHeight(14);
        // 사탕 막대처럼 사선 줄무늬
        r.setFill(new LinearGradient(0, 0, 12, 12, false, CycleMethod.REPEAT,
                new Stop(0, Color.web("#ffa6cc")), new Stop(0.5, Color.web("#ffa6cc")),
                new Stop(0.5, Color.WHITE), new Stop(1, Color.WHITE)));
        r.setStroke(Color.WHITE);
        r.setStrokeWidth(3);
        r.setEffect(new DropShadow(12, 0, 4, Color.web("#e58ab8", 0.45)));
        r.setOpacity(0);
        new Timeline(new KeyFrame(Anim.ms(400), new KeyValue(r.opacityProperty(), 1))).play();
        return r;
    }

    private void addTargetNode(Target t, double delay) {
        Group g = new Group();
        Color[] rings = {Color.web("#ff8fb5"), Color.WHITE, Color.web("#8fe3cc"), Color.web("#ffd56b")};
        for (int i = 0; i < rings.length; i++) {
            Circle c = new Circle(0, 0, t.r() * (1 - i * 0.24), rings[i]);
            g.getChildren().add(c);
        }
        g.setTranslateX(t.x());
        g.setTranslateY(t.y());
        g.setEffect(new DropShadow(14, 0, 4, Color.web("#ff8fb5", 0.5)));
        g.setScaleX(0);
        g.setScaleY(0);
        targetNodes.put(t.id(), g);
        targetLayer.getChildren().add(g);
        Timeline in = new Timeline(new KeyFrame(Anim.ms(420),
                new KeyValue(g.scaleXProperty(), 1, Anim.BACK_OUT), new KeyValue(g.scaleYProperty(), 1, Anim.BACK_OUT)));
        in.setDelay(Anim.ms(delay));
        in.setOnFinished(e -> {
            Timeline breathe = new Timeline(
                    new KeyFrame(Anim.ms(0), new KeyValue(g.scaleXProperty(), 1), new KeyValue(g.scaleYProperty(), 1)),
                    new KeyFrame(Anim.ms(900), new KeyValue(g.scaleXProperty(), 1.06, Interpolator.EASE_BOTH),
                            new KeyValue(g.scaleYProperty(), 1.06, Interpolator.EASE_BOTH)),
                    new KeyFrame(Anim.ms(1800), new KeyValue(g.scaleXProperty(), 1, Interpolator.EASE_BOTH),
                            new KeyValue(g.scaleYProperty(), 1, Interpolator.EASE_BOTH)));
            breathe.setCycleCount(Animation.INDEFINITE);
            playAnimation(breathe);
        });
        playAnimation(in);
    }
}
