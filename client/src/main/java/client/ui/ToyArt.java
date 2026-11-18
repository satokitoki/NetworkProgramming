package client.ui;

import common.ToyCatalog;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.QuadCurve;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.transform.Scale;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * 왁뿌 장난감 그림. 왁스를 입혀 반질반질한 말랑이를 도형으로 직접 그린다 (모두 오리지널 디자인).
 * - 모든 장난감은 100x100 좌표에서 그린 뒤 크기를 맞춘다.
 * - resources/client/toys/{번호}.png 가 있으면 그 이미지를 대신 쓴다.
 * - 같은 장난감을 여러 번 그리지 않도록 이미지로 만들어 캐시해 둔다.
 */
public final class ToyArt {
    private ToyArt() {}

    /** 장난감마다 대표 색 (깨질 때 파편 색, 이름표 색 등에 쓴다) */
    public static Color color(int id) {
        return switch (id) {
            case 0 -> Color.web("#ff8fb5");
            case 1 -> Color.web("#8fe3cc");
            case 2 -> Color.web("#ffd96e");
            case 3 -> Color.web("#c3a8ff");
            case 4 -> Color.web("#a9d8ff");
            case 5 -> Color.web("#ffb38a");
            default -> Color.web("#dddddd");
        };
    }

    public static Color rarityColor(ToyCatalog.Rarity r) {
        return switch (r) {
            case COMMON -> Color.web("#ff9cc4");
            case RARE -> Color.web("#a98bff");
            case LEGENDARY -> Color.web("#ffbf3d");
        };
    }

    // ===================== 이미지 캐시 =====================

    private static final Map<String, Image> CACHE = new HashMap<>();

    /** px 크기의 장난감 이미지. 고해상도 화면에서도 선명하도록 2배로 그린다. 화면 스레드에서 부를 것. */
    public static Image image(int id, double px) {
        int size = (int) Math.ceil(px);
        return CACHE.computeIfAbsent(id + "@" + size, k -> {
            Image file = fileImage(id, size * 2);
            if (file != null) return file;
            double scale = size * 2 / 100.0;
            SnapshotParameters params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            params.setTransform(new Scale(scale, scale));
            return build(id).snapshot(params, null);
        });
    }

    public static ImageView view(int id, double px) {
        ImageView v = new ImageView(image(id, px));
        v.setFitWidth(px);
        v.setFitHeight(px);
        v.setPreserveRatio(true);
        v.setSmooth(true);
        return v;
    }

    private static Image fileImage(int id, int size) {
        try (InputStream in = ToyArt.class.getResourceAsStream("/client/toys/" + id + ".png")) {
            return in == null ? null : new Image(in, size, size, true, true);
        } catch (Exception e) {
            return null;
        }
    }

    // ===================== 그리기 =====================

    public static Node build(int id) {
        Group g = new Group();
        Rectangle frame = new Rectangle(100, 100, Color.TRANSPARENT);
        Ellipse shadow = new Ellipse(50, 93, 30, 4.5);
        shadow.setFill(Color.rgb(120, 70, 120, 0.18));
        g.getChildren().addAll(frame, shadow);

        Color base = color(id);
        Shape body = switch (id) {
            case 2 -> butterBlock();
            case 4 -> cloud();
            default -> new Circle(50, 55, 36);
        };

        switch (id) {
            case 0 -> {                                    // 딸기 왁뿌볼: 씨앗 + 잎사귀 왕관
                body.setFill(wax(base));
                g.getChildren().add(body);
                Random r = new Random(3);
                for (int i = 0; i < 16; i++) {
                    double a = r.nextDouble() * Math.PI * 2, d = 8 + r.nextDouble() * 24;
                    double x = 50 + Math.cos(a) * d, y = 58 + Math.sin(a) * d * 0.85;
                    if (y < 34 || Math.abs(x - 50) < 16 && Math.abs(y - 57) < 9) continue;
                    Ellipse seed = new Ellipse(x, y, 1.3, 2);
                    seed.setFill(Color.web("#fff2a8"));
                    seed.setRotate(r.nextInt(40) - 20);
                    g.getChildren().add(seed);
                }
                for (int i = -2; i <= 2; i++) {
                    Ellipse leaf = new Ellipse(50 + i * 6, 21, 4.5, 8);
                    leaf.setFill(wax(Color.web("#8fdc9c")));
                    leaf.setRotate(i * 28);
                    g.getChildren().add(leaf);
                }
            }
            case 1 -> {                                    // 민트초코 왁뿌볼: 초코칩
                body.setFill(wax(base));
                g.getChildren().add(body);
                double[][] chips = {{30, 40}, {66, 36}, {74, 62}, {28, 70}, {58, 80}, {44, 30}, {80, 48}};
                Random r = new Random(5);
                for (double[] c : chips) {
                    Polygon chip = new Polygon();
                    for (int k = 0; k < 5; k++) {
                        double a = Math.PI * 2 * k / 5 + r.nextDouble();
                        chip.getPoints().addAll(c[0] + Math.cos(a) * (2.6 + r.nextDouble() * 1.6), c[1] + Math.sin(a) * (2.6 + r.nextDouble() * 1.6));
                    }
                    chip.setFill(Color.web("#7a5246"));
                    g.getChildren().add(chip);
                }
            }
            case 2 -> {                                    // 버터 말랑이: 버터 블록 + 녹아내린 버터
                body.setFill(wax(base));
                g.getChildren().add(body);
                Path drip = new Path(new MoveTo(24, 30),
                        new CubicCurveTo(40, 24, 60, 24, 76, 30),
                        new CubicCurveTo(78, 40, 72, 44, 70, 38),
                        new CubicCurveTo(66, 48, 60, 48, 59, 40),
                        new CubicCurveTo(52, 44, 44, 52, 41, 40),
                        new CubicCurveTo(34, 44, 26, 42, 24, 30), new ClosePath());
                drip.setFill(wax(Color.web("#fff3c2")));
                drip.setStroke(null);
                g.getChildren().add(drip);
            }
            case 3 -> {                                    // 라벤더 젤리볼: 반투명 + 속 기포
                body.setFill(new RadialGradient(0, 0, 0.36, 0.3, 0.8, true, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.web("#f3ecff", 0.95)), new Stop(0.5, base.deriveColor(0, 1, 1, 0.82)),
                        new Stop(1, base.deriveColor(0, 1.1, 0.82, 0.92))));
                g.getChildren().add(body);
                for (double[] b : new double[][]{{34, 66, 3.5}, {64, 72, 2.4}, {70, 50, 3}, {42, 78, 2}, {58, 60, 1.6}}) {
                    Circle bubble = new Circle(b[0], b[1], b[2], Color.TRANSPARENT);
                    bubble.setStroke(Color.rgb(255, 255, 255, 0.7));
                    bubble.setStrokeWidth(1);
                    g.getChildren().add(bubble);
                }
            }
            case 4 -> {                                    // 솜사탕 구름: 분홍-하늘 그라데이션
                body.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.web("#ffb8da")), new Stop(1, Color.web("#96cbff"))));
                g.getChildren().add(body);
                Shape sheen = cloud();
                sheen.setFill(new RadialGradient(0, 0, 0.35, 0.25, 0.7, true, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.rgb(255, 255, 255, 0.55)), new Stop(1, Color.rgb(255, 255, 255, 0))));
                g.getChildren().add(sheen);
            }
            case 5 -> {                                    // 무지개 왁뿌볼: 무지개 줄무늬 + 반짝이
                Group stripes = new Group();
                String[] rainbow = {"#ff9fb8", "#ffbf8f", "#ffe58a", "#a8ecb0", "#9fd6ff", "#c4aaff"};
                for (int i = 0; i < rainbow.length; i++) {
                    stripes.getChildren().add(new Rectangle(10, 19 + i * 12.2, 80, 12.6));
                    ((Rectangle) stripes.getChildren().get(i)).setFill(Color.web(rainbow[i]));
                }
                stripes.setClip(new Circle(50, 55, 36));
                g.getChildren().add(stripes);
                Circle shade = new Circle(50, 55, 36);
                shade.setFill(new RadialGradient(0, 0, 0.35, 0.28, 0.8, true, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.rgb(255, 255, 255, 0.55)), new Stop(0.55, Color.rgb(255, 255, 255, 0)),
                        new Stop(1, Color.rgb(120, 60, 120, 0.22))));
                g.getChildren().add(shade);
                g.getChildren().addAll(star(14, 26, 5.5), star(86, 22, 4.5), star(88, 70, 3.5));
            }
            default -> {
                body.setFill(wax(base));
                g.getChildren().add(body);
            }
        }

        addGloss(g, id);
        addFace(g, id == 2 ? 60 : id == 4 ? 60 : 58);
        return g;
    }

    /** 왁스 코팅 느낌: 왼쪽 위가 밝고 가장자리가 살짝 진한 반질반질한 그라데이션 */
    static Paint wax(Color c) {
        return new RadialGradient(0, 0, 0.36, 0.28, 0.85, true, CycleMethod.NO_CYCLE,
                new Stop(0, c.interpolate(Color.WHITE, 0.55)),
                new Stop(0.45, c.interpolate(Color.WHITE, 0.08)),
                new Stop(1, c.deriveColor(-4, 1.1, 0.86, 1)));
    }

    /** 유광 하이라이트와 아래쪽 반사광 */
    private static void addGloss(Group g, int id) {
        Ellipse sheen = new Ellipse(id == 2 ? 36 : 36, id == 2 ? 40 : 36, 13, 7.5);
        sheen.setRotate(-32);
        sheen.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.rgb(255, 255, 255, 0.95)), new Stop(1, Color.rgb(255, 255, 255, 0))));
        Circle spark = new Circle(30, 32, 2.6, Color.rgb(255, 255, 255, 0.95));
        if (id == 4) { spark.setCenterY(36); sheen.setCenterY(40); }
        QuadCurve rim = new QuadCurve(62, 84, 80, 76, 84, 58);
        rim.setFill(null);
        rim.setStroke(Color.rgb(255, 255, 255, 0.55));
        rim.setStrokeWidth(2.4);
        rim.setStrokeLineCap(StrokeLineCap.ROUND);
        if (id == 2) { rim.setStartX(64); rim.setStartY(82); rim.setControlX(78); rim.setControlY(82); rim.setEndX(80); rim.setEndY(64); }
        g.getChildren().addAll(sheen, spark, rim);
    }

    private static void addFace(Group g, double y) {
        Color ink = Color.web("#4b3552");
        for (int side = -1; side <= 1; side += 2) {
            Ellipse eye = new Ellipse(50 + side * 11, y, 3.4, 4.2);
            eye.setFill(ink);
            Circle shine = new Circle(50 + side * 11 - 1, y - 1.6, 1.25, Color.WHITE);
            Ellipse blush = new Ellipse(50 + side * 19, y + 6, 5, 2.8);
            blush.setFill(Color.web("#ff7fa8", 0.38));
            g.getChildren().addAll(blush, eye, shine);
        }
        for (int side = -1; side <= 1; side += 2) {
            QuadCurve m = new QuadCurve(50, y + 5, 50 + side * 2.4, y + 8.2, 50 + side * 4.8, y + 5.4);
            m.setFill(null);
            m.setStroke(ink);
            m.setStrokeWidth(1.5);
            m.setStrokeLineCap(StrokeLineCap.ROUND);
            g.getChildren().add(m);
        }
    }

    private static Shape butterBlock() {
        Rectangle r = new Rectangle(18, 26, 64, 60);
        r.setArcWidth(34);
        r.setArcHeight(34);
        return r;
    }

    private static Shape cloud() {
        Shape s = new Circle(50, 52, 24);
        for (double[] c : new double[][]{{30, 62, 18}, {70, 62, 18}, {38, 44, 16}, {64, 44, 17}, {50, 70, 20}}) {
            s = Shape.union(s, new Circle(c[0], c[1], c[2]));
        }
        return s;
    }

    static Node star(double x, double y, double r) {
        Polygon p = new Polygon();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i - Math.PI / 2;
            double rr = i % 2 == 0 ? r : r * 0.32;
            p.getPoints().addAll(x + Math.cos(a) * rr, y + Math.sin(a) * rr);
        }
        p.setFill(Color.web("#ffd35c"));
        return p;
    }
}
