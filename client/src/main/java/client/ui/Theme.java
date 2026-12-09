package client.ui;

import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.List;

public final class Theme {
    private Theme() {}

    public static final String FAMILY = "NeoDunggeunmo Pro";
    public static final double SCALE = 1.0;
    private static final double INTERFACE_SCALE = 1.6;
    private static final List<String> FONT_FILES = List.of("NeoDunggeunmoPro-Regular");

    public static void loadFonts() {
        for (String f : FONT_FILES) {
            try (java.io.InputStream in = Theme.class.getResourceAsStream("/client/fonts/" + f + ".ttf")) {
                if (in != null) Font.loadFont(in, 14);
            } catch (java.io.IOException ignored) {}
        }
    }

    public static String fontFamily() {
        List<String> installed = Font.getFamilies();
        return List.of(FAMILY, "Malgun Gothic", "Apple SD Gothic Neo", "Noto Sans CJK KR")
                .stream().filter(installed::contains).findFirst().orElse(Font.getDefault().getFamily());
    }

    public static Font display(double size) {
        return Font.font(fontFamily(), javafx.scene.text.FontWeight.NORMAL, pixelSize(size * SCALE));
    }

    public static String interfaceFontFamily() {
        List<String> installed = Font.getFamilies();
        return List.of(FAMILY, "Malgun Gothic", "Apple SD Gothic Neo", "Noto Sans CJK KR")
                .stream().filter(installed::contains).findFirst().orElse(Font.getDefault().getFamily());
    }

    private static double pixelSize(double size) {
        return Math.max(16, Math.round(size / 16) * 16);
    }

    public static String stylesheet() {
        try (java.io.InputStream in = Theme.class.getResourceAsStream("/client/app.css")) {
            String css = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
                    .replace("__FONT__", fontFamily()).replace("__UI_FONT__", interfaceFontFamily());
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(-fx-font-size:\\s*)([0-9.]+)px").matcher(css);
            int interfaceStart = css.indexOf(".messenger-view, .conversation-view");
            StringBuilder out = new StringBuilder();
            while (m.find()) {
                double scale = interfaceStart >= 0 && m.start() >= interfaceStart ? INTERFACE_SCALE : SCALE;
                double size = pixelSize(Double.parseDouble(m.group(2)) * scale);
                m.appendReplacement(out, m.group(1) + String.format(java.util.Locale.ROOT, "%.1f", size) + "px");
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

    private static final Color[] CANDY = {Color.web("#d6c1ed"), Color.web("#b99adf"), Color.web("#cdb2e9"),
            Color.web("#e5d8f4"), Color.web("#ba9edc"), Color.web("#c4a8e2"), Color.web("#d9c7ec")};
    public static final Color OUTLINE = Color.web("#5b437a");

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

    public static javafx.scene.layout.StackPane cloudBadge(javafx.scene.Node content, double w, double h) {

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
        Color[] petals = {Color.web("#ceb8ea"), Color.web("#bb9ce2"), Color.web("#cab1e8"), Color.web("#ba9fda"),
                Color.web("#ceb8ea"), Color.web("#baa5d4"), Color.web("#ffd24a"), Color.web("#baa5d4")};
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

    public static Color avatarColor(String name) {
        Color[] palette = {Color.web("#ff8fb8"), Color.web("#7fbfff"), Color.web("#f5b443"), Color.web("#4fcda4"),
                Color.web("#a98bff"), Color.web("#ff9a74"), Color.web("#4cc7c9")};
        return palette[Math.floorMod(name.hashCode(), palette.length)];
    }
}
