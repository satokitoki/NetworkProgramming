package client.ui;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.*;

public final class BuddyIcons {
    private BuddyIcons() {}

    public static Canvas icon(String kind, double size) {
        Canvas canvas = new Canvas(size, size);
        canvas.setMouseTransparent(true);
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.scale(size / 32, size / 32);
        g.setLineWidth(1.5);
        g.setStroke(Color.web("#6c5b81"));
        switch (kind) {
            case "chat" -> {
                g.setFill(shine("#fffff0", "#baa0da"));
                g.fillRoundRect(3, 4, 24, 19, 11, 11); g.strokeRoundRect(3, 4, 24, 19, 11, 11);
                g.fillPolygon(new double[]{9, 7, 15}, new double[]{21, 29, 22}, 3);
                g.strokeLine(9, 22, 7, 28); g.strokeLine(7, 28, 14, 23);
                g.setFill(Color.web("#5c4b71")); g.fillOval(9, 11, 3, 4); g.fillOval(19, 11, 3, 4);
                g.strokeArc(12, 14, 7, 5, 190, 160, javafx.scene.shape.ArcType.OPEN);
            }
            case "folder" -> {
                g.setFill(Color.web("#c2a7e3")); g.fillRoundRect(3, 5, 13, 8, 3, 3); g.strokeRoundRect(3, 5, 13, 8, 3, 3);
                g.setFill(shine("#e5d5f8", "#baa3d7")); g.fillRoundRect(3, 10, 26, 18, 3, 3); g.strokeRoundRect(3, 10, 26, 18, 3, 3);
                g.setStroke(Color.WHITE); g.strokeLine(6, 13, 26, 13);
            }
            case "book" -> {
                g.setFill(shine("#dffaff", "#8ac7d4")); g.fillRoundRect(5, 3, 23, 26, 3, 3); g.strokeRoundRect(5, 3, 23, 26, 3, 3);
                g.setFill(Color.web("#f7f2fd")); g.fillRoundRect(9, 6, 15, 18, 2, 2);
                g.setStroke(Color.web("#77a0a1")); g.strokeLine(9, 3, 9, 29); g.strokeLine(12, 12, 21, 12); g.strokeLine(12, 17, 21, 17);
                g.setFill(Color.web("#ef9bb3")); g.fillRect(19, 3, 4, 9);
            }
            case "claw" -> {
                g.setFill(shine("#caaeed", "#baa4d5")); g.fillRoundRect(4, 2, 24, 28, 4, 4); g.strokeRoundRect(4, 2, 24, 28, 4, 4);
                g.setFill(Color.web("#e8f9f6")); g.fillRoundRect(7, 6, 18, 16, 2, 2);
                g.setStroke(Color.web("#83949b")); g.strokeLine(16, 6, 16, 11); g.strokeLine(16, 11, 12, 15); g.strokeLine(16, 11, 20, 15);
                g.setFill(Color.web("#ef9dbd")); g.fillOval(9, 15, 8, 7);
                g.setFill(Color.web("#c1a3e5")); g.fillOval(17, 16, 6, 6);
                g.setFill(Color.web("#5c437a")); g.fillRoundRect(10, 25, 12, 2, 2, 2);
            }
            case "target" -> {
                for (int i = 0; i < 4; i++) { g.setFill(i % 2 == 0 ? Color.web("#e9a2b4") : Color.web("#fff7e3")); g.fillOval(3 + i * 3, 3 + i * 3, 26 - i * 6, 26 - i * 6); }
                g.setStroke(Color.web("#736585")); g.strokeLine(15, 16, 29, 3); g.strokeLine(25, 3, 29, 3); g.strokeLine(29, 3, 29, 7);
            }
            case "typing" -> {
                g.setFill(shine("#fff9d2", "#e2c077")); g.fillRoundRect(2, 7, 28, 19, 4, 4); g.strokeRoundRect(2, 7, 28, 19, 4, 4);
                g.setFill(Color.web("#b29874"));
                for (int y = 11; y <= 17; y += 6) for (int x = 6; x <= 24; x += 6) g.fillRoundRect(x, y, 3, 3, 1, 1);
                g.fillRoundRect(9, 22, 14, 2, 1, 1);
            }
            case "search" -> {
                g.setFill(shine("#f8ffff", "#b8dce2")); g.fillOval(3, 2, 20, 20); g.strokeOval(3, 2, 20, 20);
                g.setLineWidth(5); g.setStroke(Color.web("#bba9d1")); g.strokeLine(21, 21, 28, 28);
                g.setLineWidth(2); g.setStroke(Color.WHITE); g.strokeArc(6, 5, 11, 11, 70, 100, javafx.scene.shape.ArcType.OPEN);
            }
            case "fortune" -> {
                g.setFill(shine("#e9dafa", "#ac8dcd")); g.fillOval(5, 2, 22, 22); g.strokeOval(5, 2, 22, 22);
                g.setFill(Color.web("#fff4b7")); g.fillPolygon(new double[]{16,18,24,20,21,16,11,12,8,14}, new double[]{5,11,11,15,21,17,21,15,11,11}, 10);
                g.setFill(Color.web("#c0aa7e")); g.fillRoundRect(7, 25, 18, 5, 3, 3);
            }
            case "sound" -> {
                g.setFill(shine("#f3f6b9", "#baa5d5"));
                g.fillPolygon(new double[]{4,11,19,19,11,4}, new double[]{11,11,5,27,21,21}, 6);
                g.strokePolygon(new double[]{4,11,19,19,11,4}, new double[]{11,11,5,27,21,21}, 6);
                g.strokeArc(17, 7, 12, 18, -60, 120, javafx.scene.shape.ArcType.OPEN);
                g.strokeArc(19, 2, 15, 28, -60, 120, javafx.scene.shape.ArcType.OPEN);
            }
            default -> {
                g.setFill(shine("#f2f2ed", "#bcb6c4")); g.fillOval(3, 3, 26, 26); g.strokeOval(3, 3, 26, 26);
                g.setFill(Color.web("#f3ebfc")); g.fillOval(10, 10, 12, 12); g.strokeOval(10, 10, 12, 12);
                for (int i=0;i<8;i++) { double a=i*Math.PI/4; g.strokeLine(16+Math.cos(a)*11,16+Math.sin(a)*11,16+Math.cos(a)*15,16+Math.sin(a)*15); }
            }
        }
        return canvas;
    }

    private static LinearGradient shine(String light, String dark) {
        return new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.WHITE), new Stop(0.42, Color.web(light)), new Stop(1, Color.web(dark)));
    }
}
