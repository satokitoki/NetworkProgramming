package client.ui;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.StrokeLineCap;

import java.util.Random;

/** 왁스가 '파삭' 깨지는 연출: 금이 쩍 가고 왁스 조각이 사방으로 튄다 */
public final class WaxBurst {
    private WaxBurst() {}

    private static final Random RANDOM = new Random();

    /** layer 위 (x, y)에서 color 색 왁스가 깨진다. size는 대략적인 반지름. */
    public static void burst(Pane layer, double x, double y, Color color, double size) {
        burst(layer.getChildren(), x, y, color, size);
    }

    public static void burst(Group layer, double x, double y, Color color, double size) {
        burst(layer.getChildren(), x, y, color, size);
    }

    private static void burst(javafx.collections.ObservableList<javafx.scene.Node> layer, double x, double y, Color color, double size) {
        Group g = new Group();
        layer.add(g);

        // 1) 하얀 번쩍임
        Circle flash = new Circle(x, y, size * 0.6, Color.rgb(255, 255, 255, 0.9));
        g.getChildren().add(flash);
        new Timeline(new KeyFrame(Anim.ms(260),
                new KeyValue(flash.radiusProperty(), size * 1.7, Anim.EASE_OUT),
                new KeyValue(flash.opacityProperty(), 0, Anim.EASE_OUT))).play();

        // 2) 금: 가운데에서 지그재그로 뻗어나가는 선
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + RANDOM.nextDouble() * 0.5;
            double px = x, py = y;
            for (int k = 1; k <= 3; k++) {
                double len = size * 0.38;
                double nx = px + Math.cos(a + (RANDOM.nextDouble() - 0.5) * 0.7) * len;
                double ny = py + Math.sin(a + (RANDOM.nextDouble() - 0.5) * 0.7) * len;
                Line crack = new Line(px, py, px, py);
                crack.setStroke(Color.WHITE);
                crack.setStrokeWidth(2.4 - k * 0.5);
                crack.setStrokeLineCap(StrokeLineCap.ROUND);
                g.getChildren().add(crack);
                Timeline grow = new Timeline(
                        new KeyFrame(Anim.ms(40 * k), new KeyValue(crack.endXProperty(), px), new KeyValue(crack.endYProperty(), py)),
                        new KeyFrame(Anim.ms(40 * k + 60), new KeyValue(crack.endXProperty(), nx, Anim.EASE_OUT),
                                new KeyValue(crack.endYProperty(), ny, Anim.EASE_OUT)),
                        new KeyFrame(Anim.ms(420), new KeyValue(crack.opacityProperty(), 1)),
                        new KeyFrame(Anim.ms(620), new KeyValue(crack.opacityProperty(), 0)));
                grow.play();
                px = nx;
                py = ny;
            }
        }

        // 3) 왁스 조각: 색 조각과 반짝이는 흰 조각이 튀었다가 떨어진다
        Color light = color.interpolate(Color.WHITE, 0.45);
        for (int i = 0; i < 18; i++) {
            Polygon shard = new Polygon();
            double r = 3 + RANDOM.nextDouble() * size * 0.14;
            for (int k = 0; k < 3 + RANDOM.nextInt(2); k++) {
                double a = Math.PI * 2 * k / 3.5 + RANDOM.nextDouble();
                shard.getPoints().addAll(Math.cos(a) * r, Math.sin(a) * r);
            }
            shard.setFill(i % 3 == 0 ? Color.WHITE : i % 3 == 1 ? color : light);
            shard.setLayoutX(x);
            shard.setLayoutY(y);
            g.getChildren().add(shard);
            double a = RANDOM.nextDouble() * Math.PI * 2;
            double d = size * (0.9 + RANDOM.nextDouble() * 1.1);
            double dx = Math.cos(a) * d, dy = Math.sin(a) * d - size * 0.4;
            new Timeline(
                    new KeyFrame(Anim.ms(420), new KeyValue(shard.translateXProperty(), dx, Anim.EASE_OUT),
                            new KeyValue(shard.translateYProperty(), dy, Anim.EASE_OUT),
                            new KeyValue(shard.rotateProperty(), RANDOM.nextInt(540) - 270, Anim.EASE_OUT)),
                    new KeyFrame(Anim.ms(900), new KeyValue(shard.translateYProperty(), dy + size * 1.2, Anim.EASE_IN),
                            new KeyValue(shard.opacityProperty(), 0, Anim.EASE_IN))).play();
        }

        Timeline cleanup = new Timeline(new KeyFrame(Anim.ms(950), e -> layer.remove(g)));
        cleanup.play();
    }
}
