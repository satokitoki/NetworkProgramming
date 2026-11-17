package client.ui;

import common.DollCatalog;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.Paint;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.CubicCurve;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.QuadCurve;
import javafx.scene.shape.Shape;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Scale;

import java.io.InputStream;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 인형 그림.
 * 1) resources/client/dolls/{번호}.png 가 있으면 그 이미지를 쓴다 (원하는 인형 사진으로 교체 가능).
 * 2) 없으면 도형으로 그린 기본 봉제인형(색깔만 다름)을 쓴다. 100x100 좌표에서 그린 뒤 크기를 맞춘다.
 * 같은 인형을 여러 번 그리지 않도록 이미지로 만들어 캐시해 둔다.
 */
public final class DollArt {
    private DollArt() {}

    enum Ears { NONE, ROUND, BIG_FLUFF, SMALL_ROUND, POINTY, LONG, SIDE_ROUND, SIDE_FLOP, SIDE_POINT, TUFT_POINT }

    enum Snout { SMALL, PIG, KOALA, BEAK, DUCK, MUZZLE, CAT, SMILE }

    enum Extra { PANDA, STRIPES, TUFT, HORN, MANE, FIN, ANTLERS, WINGS, SPARKLE, EYE_RINGS, SPOTS, WHISKERS, FROG_EYES, WOOL, FACE_MASK, TIPS }

    record Spec(Color base, Color belly, Color inner, Color limbs, Color face, Ears ears, Snout snout, Set<Extra> extras) {}

    private static Spec spec(int id) {
        // 치이카와 캐릭터 그림은 저작권이 있어 코드로 그리지 않는다.
        // resources/client/dolls/{번호}.png 를 넣기 전까지 보이는 색깔별 기본 봉제인형이다.
        return switch (id) {
            case 0 -> s("#ffb3c8", "#ffe1ea", "#ff8fb0", null, null, Ears.SMALL_ROUND, Snout.SMALL);
            case 1 -> s("#9fdcc8", "#dff5ee", "#7cc9b0", null, null, Ears.SMALL_ROUND, Snout.SMALL);
            case 2 -> s("#c4b5ff", "#ece6ff", "#a996ff", null, null, Ears.SMALL_ROUND, Snout.SMALL);
            case 3 -> s("#ffc79a", "#ffeedd", "#ffad73", null, null, Ears.SMALL_ROUND, Snout.SMALL, Extra.SPARKLE);
            case 4 -> s("#9cc9ff", "#e3f0ff", "#76b2ff", null, null, Ears.SMALL_ROUND, Snout.SMALL, Extra.SPARKLE);
            case 5 -> s("#ffd76a", "#fff2c2", "#ffc23d", null, null, Ears.SMALL_ROUND, Snout.SMALL, Extra.SPARKLE, Extra.HORN);
            default -> s("#cccccc", "#eeeeee", "#eeeeee", null, null, Ears.ROUND, Snout.SMALL);
        };
    }

    private static Spec s(String base, String belly, String inner, String limbs, String face, Ears ears, Snout snout, Extra... extras) {
        Set<Extra> set = extras.length == 0 ? EnumSet.noneOf(Extra.class) : EnumSet.of(extras[0], extras);
        Color b = Color.web(base);
        return new Spec(b, Color.web(belly), Color.web(inner),
                limbs == null ? b.deriveColor(0, 1, 0.92, 1) : Color.web(limbs),
                face == null ? null : Color.web(face), ears, snout, set);
    }

    // ===================== 이미지 캐시 =====================

    private static final Map<String, Image> CACHE = new HashMap<>();

    /** px 크기의 인형 이미지. 고해상도 화면에서도 선명하도록 2배로 그린다. 화면 스레드에서 부를 것. */
    public static Image image(int id, double px) {
        int size = (int) Math.ceil(px);
        return CACHE.computeIfAbsent(id + "@" + size, k -> {
            Image file = fileImage(id, size * 2);
            if (file != null) return file;
            Node art = build(id);
            double scale = size * 2 / 100.0;
            SnapshotParameters params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            params.setTransform(new Scale(scale, scale));
            return art.snapshot(params, null);
        });
    }

    /** 크기를 맞춘 ImageView */
    public static ImageView view(int id, double px) {
        ImageView v = new ImageView(image(id, px));
        v.setFitWidth(px);
        v.setFitHeight(px);
        v.setPreserveRatio(true);
        v.setSmooth(true);
        return v;
    }

    private static Image fileImage(int id, int size) {
        try (InputStream in = DollArt.class.getResourceAsStream("/client/dolls/" + id + ".png")) {
            if (in == null) return null;
            return new Image(in, size, size, true, true);
        } catch (Exception e) {
            return null;
        }
    }

    public static Color rarityColor(DollCatalog.Rarity r) {
        return switch (r) {
            case COMMON -> Color.web("#c9ced8");
            case RARE -> Color.web("#a58bff");
            case LEGENDARY -> Color.web("#ffc94a");
        };
    }

    // ===================== 그리기 =====================

    /** 100x100 좌표의 인형 그림 (도형) */
    public static Node build(int id) {
        Spec sp = spec(id);
        Group g = new Group();
        Set<Extra> ex = sp.extras();
        Color limbs = ex.contains(Extra.PANDA) ? sp.inner() : sp.limbs();

        // 바닥 그림자 (100x100 영역을 꽉 채우도록 투명 사각 기준점도 둔다)
        javafx.scene.shape.Rectangle frame = new javafx.scene.shape.Rectangle(0, 0, 100, 100);
        frame.setFill(Color.TRANSPARENT);
        g.getChildren().add(frame);
        Ellipse shadow = new Ellipse(50, 95, 30, 4);
        shadow.setFill(Color.rgb(0, 0, 0, 0.22));
        g.getChildren().add(shadow);

        if (ex.contains(Extra.WINGS)) {
            g.getChildren().addAll(wing(true, sp.belly()), wing(false, sp.belly()));
        }
        if (ex.contains(Extra.FIN)) {
            Polygon tail = new Polygon(70, 86, 88, 76, 86, 92);
            tail.setFill(plush(sp.base().darker()));
            g.getChildren().add(rounded(tail, sp.base().darker()));
        }

        // 몸통, 배, 팔, 발
        g.getChildren().add(outlined(new Ellipse(50, 76, 25, 19), plush(sp.base()), sp.base()));
        Ellipse belly = new Ellipse(50, 79, 15, 12);
        belly.setFill(plush(sp.belly()));
        g.getChildren().add(belly);
        g.getChildren().addAll(
                rotated(outlined(new Ellipse(27, 76, 7, 10), plush(limbs), limbs), 28),
                rotated(outlined(new Ellipse(73, 76, 7, 10), plush(limbs), limbs), -28),
                outlined(new Ellipse(38, 92, 9, 5.5), plush(limbs), limbs),
                outlined(new Ellipse(62, 92, 9, 5.5), plush(limbs), limbs));
        if (ex.contains(Extra.SPOTS)) {
            for (double[] p : new double[][]{{40, 70}, {58, 68}, {49, 86}}) {
                Circle c = new Circle(p[0], p[1], 2.2, Color.rgb(255, 255, 255, 0.85));
                g.getChildren().add(c);
            }
        }

        // 귀 (머리 뒤)
        Color earColor = ex.contains(Extra.PANDA) ? sp.inner() : sp.base();
        addEars(g, sp, earColor);

        // 양털
        if (ex.contains(Extra.WOOL)) {
            for (int i = 0; i < 12; i++) {
                double a = Math.toRadians(-200 + i * 20);
                Circle puff = new Circle(50 + Math.cos(a) * 26, 46 + Math.sin(a) * 25, 9.5);
                puff.setFill(plush(sp.base()));
                g.getChildren().add(outlined(puff, plush(sp.base()), sp.base()));
            }
        }
        if (ex.contains(Extra.FROG_EYES)) {
            g.getChildren().addAll(
                    outlined(new Circle(36, 26, 10), plush(sp.base()), sp.base()),
                    outlined(new Circle(64, 26, 10), plush(sp.base()), sp.base()));
        }

        // 머리
        Color headColor = ex.contains(Extra.WOOL) ? sp.face() : sp.base();
        double headR = ex.contains(Extra.WOOL) ? 21 : 27;
        Shape head = sp.ears() == Ears.SMALL_ROUND ? new Ellipse(50, 47, 29, 25) : new Circle(50, 46, headR);
        g.getChildren().add(outlined(head, plush(headColor), headColor));

        if (ex.contains(Extra.MANE)) {
            Color[] rainbow = {Color.web("#ff9ec4"), Color.web("#ffd27a"), Color.web("#9be3b5"), Color.web("#8ec8ff"), Color.web("#c6a6ff")};
            for (int i = 0; i < rainbow.length; i++) {
                double a = Math.toRadians(-150 + i * 26);
                Circle c = new Circle(50 + Math.cos(a) * 25, 44 + Math.sin(a) * 24, 7.5, rainbow[i]);
                c.setFill(plush(rainbow[i]));
                g.getChildren().add(c);
            }
        }

        // 얼굴 무늬
        if (ex.contains(Extra.FACE_MASK) && sp.face() != null && !ex.contains(Extra.WOOL)) {
            if (id == 8) {           // 원숭이: 하트 모양 얼굴
                g.getChildren().addAll(fill(new Circle(41, 46, 10.5), sp.face()), fill(new Circle(59, 46, 10.5), sp.face()),
                        fill(new Ellipse(50, 56, 17, 11), sp.face()));
            } else if (id == 4) {    // 펭귄: 얼굴 전체가 흰색
                g.getChildren().add(fill(new Ellipse(50, 51, 21, 18), sp.face()));
            } else {
                g.getChildren().add(fill(new Ellipse(50, 57, 19, 12.5), sp.face()));
            }
        }
        if (ex.contains(Extra.STRIPES)) {
            Color stripe = id == 10 ? sp.base().darker() : Color.web("#3a2a22");
            for (double x : new double[]{42, 50, 58}) {
                QuadCurve q = new QuadCurve(x - 2.5, 21, x, 27, x + 2.5, 21);
                q.setFill(null);
                q.setStroke(stripe.deriveColor(0, 1, 1, 0.85));
                q.setStrokeWidth(2.4);
                q.setStrokeLineCap(StrokeLineCap.ROUND);
                g.getChildren().add(q);
            }
        }
        if (ex.contains(Extra.PANDA)) {
            g.getChildren().addAll(rotated(fill(new Ellipse(40, 47, 6.5, 8.5), sp.inner()), 30),
                    rotated(fill(new Ellipse(60, 47, 6.5, 8.5), sp.inner()), -30));
        }
        if (ex.contains(Extra.EYE_RINGS)) {
            g.getChildren().addAll(fill(new Circle(39, 45, 9), sp.belly()), fill(new Circle(61, 45, 9), sp.belly()));
        }

        // 눈
        double eyeY = ex.contains(Extra.FROG_EYES) ? 26 : 46;
        double eyeDx = ex.contains(Extra.FROG_EYES) ? 14 : 10.5;
        double eyeR = ex.contains(Extra.EYE_RINGS) ? 5 : 4.2;
        for (int side = -1; side <= 1; side += 2) {
            double ex0 = 50 + side * eyeDx;
            Circle eye = new Circle(ex0, eyeY, eyeR, Color.web("#1d1a22"));
            Circle shine = new Circle(ex0 - 1.3, eyeY - 1.5, eyeR * 0.36, Color.WHITE);
            Circle shine2 = new Circle(ex0 + 1.4, eyeY + 1.4, eyeR * 0.16, Color.rgb(255, 255, 255, 0.8));
            g.getChildren().addAll(eye, shine, shine2);
        }

        // 볼터치
        if (!ex.contains(Extra.PANDA)) {
            Color blush = Color.web("#ff8fa8", 0.42);
            g.getChildren().addAll(fill(new Ellipse(33, 56, 5.5, 3.2), blush), fill(new Ellipse(67, 56, 5.5, 3.2), blush));
        }

        addSnout(g, sp);

        if (ex.contains(Extra.WHISKERS)) {
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 2; i++) {
                    Line w = new Line(50 + side * 12, 55 + i * 3, 50 + side * 22, 53 + i * 5);
                    w.setStroke(Color.rgb(60, 40, 30, 0.45));
                    w.setStrokeWidth(0.9);
                    g.getChildren().add(w);
                }
            }
        }
        if (ex.contains(Extra.TUFT)) {
            CubicCurve c = new CubicCurve(50, 20, 44, 10, 56, 8, 52, 15);
            c.setFill(null);
            c.setStroke(sp.base().darker());
            c.setStrokeWidth(2.6);
            c.setStrokeLineCap(StrokeLineCap.ROUND);
            g.getChildren().add(c);
        }
        if (ex.contains(Extra.HORN)) {
            if (id == 22) {
                for (int side = -1; side <= 1; side += 2) {
                    Polygon h = new Polygon(50 + side * 10, 22, 50 + side * 15, 9, 50 + side * 17, 24);
                    g.getChildren().add(rounded(fillShape(h, plush(Color.web("#f6e7b0"))), Color.web("#f6e7b0")));
                }
            } else {
                Polygon h = new Polygon(45, 22, 50, 0, 55, 22);
                h.setFill(new javafx.scene.paint.LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.web("#fff3b8")), new Stop(1, Color.web("#f0b93a"))));
                g.getChildren().add(rounded(h, Color.web("#f0b93a")));
            }
        }
        if (ex.contains(Extra.ANTLERS)) {
            for (int side = -1; side <= 1; side += 2) {
                Line a = new Line(50 + side * 12, 22, 50 + side * 18, 8);
                Line b = new Line(50 + side * 16, 13, 50 + side * 24, 12);
                for (Line l : new Line[]{a, b}) {
                    l.setStroke(Color.web("#8a5a34"));
                    l.setStrokeWidth(2.8);
                    l.setStrokeLineCap(StrokeLineCap.ROUND);
                    g.getChildren().add(l);
                }
            }
        }
        if (ex.contains(Extra.FIN)) {
            Polygon fin = new Polygon(46, 21, 56, 8, 58, 22);
            g.getChildren().add(rounded(fillShape(fin, plush(sp.base().darker())), sp.base().darker()));
        }
        if (ex.contains(Extra.SPARKLE)) {
            g.getChildren().addAll(star(14, 30, 5), star(86, 22, 4), star(84, 62, 3));
        }
        return g;
    }

    private static void addEars(Group g, Spec sp, Color c) {
        Color in = sp.inner();
        switch (sp.ears()) {
            case ROUND -> {
                for (int s = -1; s <= 1; s += 2) {
                    g.getChildren().add(outlined(new Circle(50 + s * 21, 24, 10), plush(c), c));
                    g.getChildren().add(fill(new Circle(50 + s * 21, 25, 5.5), sp.extras().contains(Extra.PANDA) ? c.brighter() : in));
                }
            }
            case BIG_FLUFF -> {
                for (int s = -1; s <= 1; s += 2) {
                    g.getChildren().add(outlined(new Circle(50 + s * 25, 30, 13.5), plush(c), c));
                    g.getChildren().add(fill(new Circle(50 + s * 25, 31, 8), in));
                }
            }
            case SMALL_ROUND -> {
                for (int s = -1; s <= 1; s += 2) {
                    g.getChildren().add(outlined(new Circle(50 + s * 20, 25, 7), plush(c), c));
                    g.getChildren().add(fill(new Circle(50 + s * 20, 26, 3.8), in));
                }
            }
            case POINTY -> {
                boolean tips = sp.extras().contains(Extra.TIPS);
                for (int s = -1; s <= 1; s += 2) {
                    Polygon outer = new Polygon(50 + s * 25, 36, 50 + s * 22, 11, 50 + s * 8, 24);
                    g.getChildren().add(rounded(fillShape(outer, plush(c)), c));
                    Polygon inner = new Polygon(50 + s * 22, 31, 50 + s * 21, 17, 50 + s * 12, 25);
                    g.getChildren().add(rounded(fillShape(inner, tips ? in : in), tips ? in : in));
                }
            }
            case LONG -> {
                for (int s = -1; s <= 1; s += 2) {
                    g.getChildren().add(rotated(outlined(new Ellipse(50 + s * 11, 12, 7.5, 18), plush(c), c), s * 10));
                    g.getChildren().add(rotated(fill(new Ellipse(50 + s * 11, 13, 3.8, 13), in), s * 10));
                }
            }
            case SIDE_ROUND -> {
                for (int s = -1; s <= 1; s += 2) {
                    g.getChildren().add(outlined(new Circle(50 + s * 27, 47, 9), plush(c), c));
                    g.getChildren().add(fill(new Circle(50 + s * 27, 47, 5), in));
                }
            }
            case SIDE_FLOP -> {
                for (int s = -1; s <= 1; s += 2) {
                    g.getChildren().add(rotated(outlined(new Ellipse(50 + s * 25, 42, 11, 6), plush(in), in), s * 28));
                }
            }
            case SIDE_POINT -> {
                for (int s = -1; s <= 1; s += 2) {
                    g.getChildren().add(rotated(outlined(new Ellipse(50 + s * 26, 34, 12, 5.5), plush(c), c), -s * 25));
                    g.getChildren().add(rotated(fill(new Ellipse(50 + s * 26, 34, 7, 2.6), in), -s * 25));
                }
            }
            case TUFT_POINT -> {
                for (int s = -1; s <= 1; s += 2) {
                    Polygon t = new Polygon(50 + s * 24, 28, 50 + s * 25, 14, 50 + s * 13, 22);
                    g.getChildren().add(rounded(fillShape(t, plush(in)), in));
                }
            }
            case NONE -> { }
        }
    }

    private static void addSnout(Group g, Spec sp) {
        Color dark = Color.web("#3b2a2a");
        switch (sp.snout()) {
            case PIG -> {
                Color p = sp.base().deriveColor(0, 1.15, 0.92, 1);
                g.getChildren().add(outlined(new Ellipse(50, 56, 9, 6.5), plush(p), p));
                g.getChildren().addAll(fill(new Ellipse(47, 56, 1.6, 2.3), dark.deriveColor(0, 1, 1, 0.7)),
                        fill(new Ellipse(53, 56, 1.6, 2.3), dark.deriveColor(0, 1, 1, 0.7)));
            }
            case KOALA -> {
                g.getChildren().add(fill(new Ellipse(50, 54, 7, 9), Color.web("#3a3b42")));
                g.getChildren().add(fill(new Ellipse(48, 51, 2.2, 3), Color.rgb(255, 255, 255, 0.25)));
            }
            case BEAK -> {
                Polygon b = new Polygon(45, 53, 55, 53, 50, 60);
                g.getChildren().add(rounded(fillShape(b, plush(Color.web("#f5a33a"))), Color.web("#f5a33a")));
            }
            case DUCK -> g.getChildren().add(outlined(new Ellipse(50, 56, 9.5, 4.5), plush(Color.web("#f5a33a")), Color.web("#f5a33a")));
            case MUZZLE -> {
                Color m = sp.face() != null ? sp.face() : sp.belly();
                if (sp.face() == null) g.getChildren().add(fill(new Ellipse(50, 56, 10, 7.5), m));
                g.getChildren().add(fill(new Ellipse(50, 52.5, 3.6, 2.6), dark));
                g.getChildren().add(mouth(50, 55.5));
            }
            case CAT -> {
                g.getChildren().add(fill(new Polygon(47.5, 52, 52.5, 52, 50, 54.5), Color.web("#e98598")));
                g.getChildren().add(mouth(50, 55));
            }
            case SMILE -> {
                QuadCurve q = new QuadCurve(43, 55, 50, 61, 57, 55);
                q.setFill(null);
                q.setStroke(dark);
                q.setStrokeWidth(1.6);
                q.setStrokeLineCap(StrokeLineCap.ROUND);
                g.getChildren().add(q);
            }
            case SMALL -> {
                g.getChildren().add(fill(new Ellipse(50, 53, 2.4, 1.8), dark));
                g.getChildren().add(mouth(50, 54.8));
            }
        }
    }

    // ===================== 도형 도우미 =====================

    /** 봉제인형 느낌의 입체 그라디언트 (왼쪽 위가 밝다) */
    static Paint plush(Color c) {
        return new RadialGradient(0, 0, 0.36, 0.3, 0.85, true, CycleMethod.NO_CYCLE,
                new Stop(0, c.interpolate(Color.WHITE, 0.32)),
                new Stop(0.55, c),
                new Stop(1, c.deriveColor(0, 1.05, 0.8, 1)));
    }

    private static Shape outlined(Shape s, Paint fill, Color base) {
        s.setFill(fill);
        s.setStroke(base.deriveColor(0, 1, 0.6, 0.35));
        s.setStrokeWidth(0.8);
        return s;
    }

    private static Shape fill(Shape s, Color c) {
        s.setFill(c);
        return s;
    }

    private static Shape fillShape(Shape s, Paint p) {
        s.setFill(p);
        return s;
    }

    /** 삼각형 모서리를 둥글게 (같은 색 두꺼운 테두리) */
    private static Shape rounded(Shape s, Color c) {
        s.setStroke(c);
        s.setStrokeWidth(3.5);
        s.setStrokeLineJoin(StrokeLineJoin.ROUND);
        return s;
    }

    private static Node rotated(Shape s, double angle) {
        Point2D center = s instanceof Ellipse e ? new Point2D(e.getCenterX(), e.getCenterY())
                : new Point2D(s.getBoundsInLocal().getCenterX(), s.getBoundsInLocal().getCenterY());
        s.getTransforms().add(new javafx.scene.transform.Rotate(angle, center.getX(), center.getY()));
        return s;
    }

    private static Node mouth(double x, double y) {
        Group m = new Group();
        for (int s = -1; s <= 1; s += 2) {
            QuadCurve q = new QuadCurve(x, y, x + s * 2, y + 2.6, x + s * 4, y + 0.6);
            q.setFill(null);
            q.setStroke(Color.web("#3b2a2a"));
            q.setStrokeWidth(1.2);
            q.setStrokeLineCap(StrokeLineCap.ROUND);
            m.getChildren().add(q);
        }
        return m;
    }

    private static Node wing(boolean left, Color c) {
        int s = left ? -1 : 1;
        Polygon w = new Polygon(50 + s * 18, 66, 50 + s * 36, 52, 50 + s * 34, 68, 50 + s * 28, 74);
        w.setFill(plush(c));
        return rounded(w, c);
    }

    static Node star(double x, double y, double r) {
        Polygon p = new Polygon();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i - Math.PI / 2;
            double rr = i % 2 == 0 ? r : r * 0.32;
            p.getPoints().addAll(x + Math.cos(a) * rr, y + Math.sin(a) * rr);
        }
        p.setFill(Color.web("#fff2b0"));
        return p;
    }
}
