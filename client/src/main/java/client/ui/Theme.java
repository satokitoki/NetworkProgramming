package client.ui;

import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.List;

/** 색과 글꼴을 한곳에서 관리한다. 세부 스타일은 resources/client/app.css 에 있다. */
public final class Theme {
    private Theme() {}

    public static final Color PINK = Color.web("#ff6f9f");

    /**
     * 앱 전체 글꼴: 동글 (Dongle, SIL OFL 무료 글꼴, resources/client/fonts).
     * 동글은 같은 크기에서도 글자가 작아 보여서, CSS와 코드의 글자 크기에 SCALE을 곱해 키운다.
     */
    public static final String FAMILY = "Dongle";
    public static final double SCALE = 1.6;
    private static final List<String> FONT_FILES = List.of("Dongle-Regular", "Dongle-Bold");

    /** 앱 시작 때 한 번: 함께 넣어 둔 글꼴을 등록한다. */
    public static void loadFonts() {
        for (String f : FONT_FILES) {
            try (java.io.InputStream in = Theme.class.getResourceAsStream("/client/fonts/" + f + ".ttf")) {
                if (in != null) Font.loadFont(in, 14);
            } catch (java.io.IOException ignored) {}
        }
    }

    /** 본문 글꼴 이름 (등록에 실패하면 설치된 한글 글꼴) */
    public static String fontFamily() {
        List<String> installed = Font.getFamilies();
        return List.of(FAMILY, "Malgun Gothic", "Apple SD Gothic Neo", "Noto Sans CJK KR")
                .stream().filter(installed::contains).findFirst().orElse(Font.getDefault().getFamily());
    }

    /** 제목, 큰 버튼, 숫자에 쓰는 굵은 글꼴. size는 기준 크기이고 글꼴에 맞게 키운다. */
    public static Font display(double size) {
        return Font.font(fontFamily(), javafx.scene.text.FontWeight.BOLD, size * SCALE);
    }

    /** app.css 에 글꼴 이름을 넣고 글자 크기를 글꼴에 맞게 키운 스타일시트 주소 */
    public static String stylesheet() {
        try (java.io.InputStream in = Theme.class.getResourceAsStream("/client/app.css")) {
            String css = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
                    .replace("__FONT__", fontFamily());
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(-fx-font-size:\\s*)([0-9.]+)px").matcher(css);
            StringBuilder out = new StringBuilder();
            while (m.find()) {
                m.appendReplacement(out, m.group(1) + String.format(java.util.Locale.ROOT, "%.1f", Double.parseDouble(m.group(2)) * SCALE) + "px");
            }
            m.appendTail(out);
            java.nio.file.Path file = java.nio.file.Files.createTempFile("wakppu-", ".css");
            file.toFile().deleteOnExit();
            java.nio.file.Files.writeString(file, out.toString());
            return file.toUri().toString();
        } catch (java.io.IOException e) {
            return Theme.class.getResource("/client/app.css").toExternalForm();
        }
    }

    /** 제목용 사탕 글씨: 글자마다 다른 파스텔색 + 진한 보라 테두리 */
    private static final Color[] CANDY = {Color.web("#c6ee5c"), Color.web("#c48cff"), Color.web("#ff7ac4"),
            Color.web("#5fdcc6"), Color.web("#ffd24a"), Color.web("#ff9a6b"), Color.web("#8ec5ff")};
    public static final Color OUTLINE = Color.web("#3d2f8f");

    public static javafx.scene.layout.HBox candyTitle(String text, double size) {
        javafx.scene.layout.HBox box = new javafx.scene.layout.HBox(size * 0.04);
        box.setAlignment(javafx.geometry.Pos.CENTER);
        int colorIndex = 0;
        for (char c : text.toCharArray()) {
            if (c == ' ') {
                javafx.scene.layout.Region gap = new javafx.scene.layout.Region();
                gap.setMinWidth(size * 0.3);
                box.getChildren().add(gap);
                continue;
            }
            javafx.scene.text.Text t = new javafx.scene.text.Text(String.valueOf(c));
            t.setFont(display(size));
            t.setFill(CANDY[colorIndex++ % CANDY.length]);
            t.setStroke(OUTLINE);
            t.setStrokeWidth(Math.max(1.6, size * 0.075));
            t.setStrokeType(javafx.scene.shape.StrokeType.OUTSIDE);
            t.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
            box.getChildren().add(t);
        }
        return box;
    }

    /** 몽글몽글한 구름 말풍선 배지 (가장자리가 물결 모양) + 작은 꽃 장식 */
    public static javafx.scene.layout.StackPane cloudBadge(javafx.scene.Node content, double w, double h) {
        // 사각형 둘레를 따라 바깥으로 볼록한 반원을 이어 붙여 구름 모양을 만든다
        double r = h * 0.2;
        double[][] corners = {{r, r}, {w - r, r}, {w - r, h - r}, {r, h - r}, {r, r}};
        javafx.scene.shape.Path cloud = new javafx.scene.shape.Path(new javafx.scene.shape.MoveTo(r, r));
        for (int k = 0; k < 4; k++) {
            double x0 = corners[k][0], y0 = corners[k][1], x1 = corners[k + 1][0], y1 = corners[k + 1][1];
            double len = Math.hypot(x1 - x0, y1 - y0);
            int n = Math.max(1, (int) Math.round(len / (r * 1.6)));
            double seg = len / n;
            for (int i = 1; i <= n; i++) {
                double t = (double) i / n;
                javafx.scene.shape.ArcTo arc = new javafx.scene.shape.ArcTo(seg / 2 * 1.05, seg / 2 * 1.05, 0,
                        x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, false, true);
                cloud.getElements().add(arc);
            }
        }
        cloud.getElements().add(new javafx.scene.shape.ClosePath());
        cloud.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        cloud.setFill(Color.web("#f4f0ff"));
        cloud.setStroke(OUTLINE);
        cloud.setStrokeWidth(2.6);
        cloud.setEffect(new javafx.scene.effect.DropShadow(14, 0, 5, Color.rgb(120, 90, 200, 0.25)));

        javafx.scene.Group deco = new javafx.scene.Group(cloud);
        double[][] spots = {{0.06, 0.12}, {0.22, -0.02}, {0.5, 0.0}, {0.78, -0.04}, {0.95, 0.18}, {0.12, 0.98}, {0.62, 1.0}, {0.9, 0.92}};
        Color[] petals = {Color.web("#e9a3ff"), Color.web("#7fb6ff"), Color.web("#ff9ab0"), Color.web("#c6ee5c"),
                Color.web("#e9a3ff"), Color.web("#5fdcc6"), Color.web("#ffd24a"), Color.web("#5fdcc6")};
        for (int i = 0; i < spots.length; i++) {
            deco.getChildren().add(flower(spots[i][0] * w, spots[i][1] * h, h * 0.085, petals[i]));
        }
        javafx.scene.layout.StackPane badge = new javafx.scene.layout.StackPane(deco, content);
        badge.setMaxSize(javafx.scene.layout.Region.USE_PREF_SIZE, javafx.scene.layout.Region.USE_PREF_SIZE);
        return badge;
    }

    private static javafx.scene.Node flower(double x, double y, double r, Color petal) {
        javafx.scene.Group g = new javafx.scene.Group();
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5 - Math.PI / 2;
            javafx.scene.shape.Circle p = new javafx.scene.shape.Circle(x + Math.cos(a) * r * 0.9, y + Math.sin(a) * r * 0.9, r * 0.72, petal);
            p.setStroke(OUTLINE);
            p.setStrokeWidth(1.2);
            g.getChildren().add(p);
        }
        javafx.scene.shape.Circle center = new javafx.scene.shape.Circle(x, y, r * 0.45, Color.web("#fff3a0"));
        center.setStroke(OUTLINE);
        center.setStrokeWidth(1);
        g.getChildren().add(center);
        return g;
    }

    /** 닉네임마다 정해진 프로필 색 */
    public static Color avatarColor(String name) {
        Color[] palette = {Color.web("#ff8fb8"), Color.web("#7fbfff"), Color.web("#f5b443"), Color.web("#4fcda4"),
                Color.web("#a98bff"), Color.web("#ff9a74"), Color.web("#4cc7c9")};
        return palette[Math.floorMod(name.hashCode(), palette.length)];
    }
}
