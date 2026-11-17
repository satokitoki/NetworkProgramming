package client.ui;

import client.Session.ClawResult;
import common.DollCatalog;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.RotateTransition;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import java.util.Random;

/** 인형을 얻었을 때 유리창 위에 뜨는 연출 (빛줄기 + 인형 + 이름) */
public class RevealOverlay extends Pane {
    private final double w, h;
    private final Random random = new Random();
    private Runnable onDone;
    private RotateTransition spin;
    private Timeline floating;
    private PauseTransition autoClose;
    private boolean closing;

    public RevealOverlay(double w, double h) {
        this.w = w;
        this.h = h;
        setPrefSize(w, h);
        setOnMouseClicked(e -> close());
    }

    public void show(ClawResult result, Runnable onDone) {
        this.onDone = onDone;
        closing = false;
        getChildren().clear();
        DollCatalog.Doll doll = DollCatalog.get(result.kind());
        Color tone = DollArt.rarityColor(doll.rarity());
        double cx = w / 2, cy = h * 0.44;

        Rectangle scrim = new Rectangle(w, h, Color.rgb(14, 9, 30, 0.8));

        Group rays = new Group();
        for (int i = 0; i < 18; i++) {
            double a1 = Math.toRadians(i * 20), a2 = Math.toRadians(i * 20 + 8);
            Polygon ray = new Polygon(0, 0, Math.cos(a1) * 520, Math.sin(a1) * 520, Math.cos(a2) * 520, Math.sin(a2) * 520);
            ray.setFill(new RadialGradient(0, 0, 0, 0, 520, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.rgb(255, 255, 255, 0.16)), new Stop(1, Color.rgb(255, 255, 255, 0))));
            rays.getChildren().add(ray);
        }
        rays.setLayoutX(cx);
        rays.setLayoutY(cy);

        Circle glow = new Circle(cx, cy, 170, new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, tone.deriveColor(0, 1, 1, 0.55)), new Stop(1, Color.TRANSPARENT)));

        ImageView art = DollArt.view(doll.id(), 200);
        art.setLayoutX(cx - 100);
        art.setLayoutY(cy - 104);
        art.setEffect(new DropShadow(30, tone.deriveColor(0, 1, 1, 0.6)));

        VBox text = new VBox(8);
        text.setAlignment(Pos.CENTER);
        Text title = new Text(doll.name() + " 인형 획득!");
        title.setFont(Font.font(Theme.fontFamily(), FontWeight.EXTRA_BOLD, 28));
        title.setFill(Color.WHITE);
        title.setEffect(new DropShadow(12, Color.rgb(0, 0, 0, 0.6)));
        Label chip = new Label(doll.rarity().label + (result.isNew() ? "" : " · 이미 가진 인형"));
        chip.getStyleClass().addAll("rarity-chip", "rarity-" + doll.rarity().name().toLowerCase());
        text.getChildren().addAll(title, chip);
        text.setPrefWidth(w);
        text.setLayoutY(cy + 112);

        getChildren().addAll(scrim, rays, glow, art, text);

        if (result.isNew()) {
            HBox badge = new HBox(6);
            badge.setAlignment(Pos.CENTER);
            for (char c : "NEW".toCharArray()) {
                Text t = new Text(String.valueOf(c));
                t.setFont(Font.font(Theme.fontFamily(), FontWeight.EXTRA_BOLD, 26));
                t.setFill(Color.web("#6ff0a8"));
                t.setEffect(new DropShadow(14, Color.web("#2fd17f", 0.7)));
                badge.getChildren().add(t);
            }
            badge.setPrefWidth(w);
            badge.setLayoutY(cy - 150);
            getChildren().add(badge);
            pop(badge, 120);
            confetti(cx, cy);
        }

        setOpacity(0);
        setVisible(true);
        FadeTransition in = new FadeTransition(Anim.ms(220), this);
        in.setToValue(1);
        in.play();

        art.setScaleX(0.2);
        art.setScaleY(0.2);
        new Timeline(new KeyFrame(Anim.ms(650),
                new KeyValue(art.scaleXProperty(), 1, Anim.BACK_OUT),
                new KeyValue(art.scaleYProperty(), 1, Anim.BACK_OUT))).play();
        floating = new Timeline(
                new KeyFrame(Anim.ms(0), new KeyValue(art.translateYProperty(), 0)),
                new KeyFrame(Anim.ms(1300), new KeyValue(art.translateYProperty(), -8, Interpolator.EASE_BOTH)),
                new KeyFrame(Anim.ms(2600), new KeyValue(art.translateYProperty(), 0, Interpolator.EASE_BOTH)));
        floating.setCycleCount(Animation.INDEFINITE);
        floating.play();

        text.setOpacity(0);
        text.setTranslateY(14);
        Timeline textIn = new Timeline(new KeyFrame(Anim.ms(420),
                new KeyValue(text.opacityProperty(), 1, Anim.EASE_OUT),
                new KeyValue(text.translateYProperty(), 0, Anim.EASE_OUT)));
        textIn.setDelay(Anim.ms(200));
        textIn.play();

        spin = new RotateTransition(Anim.ms(24000), rays);
        spin.setByAngle(360);
        spin.setInterpolator(Interpolator.LINEAR);
        spin.setCycleCount(Animation.INDEFINITE);
        spin.play();

        autoClose = new PauseTransition(Anim.ms(2800));
        autoClose.setOnFinished(e -> close());
        autoClose.play();
    }

    private void close() {
        if (closing || !isVisible()) return;
        closing = true;
        autoClose.stop();
        FadeTransition out = new FadeTransition(Anim.ms(280), this);
        out.setToValue(0);
        out.setOnFinished(e -> {
            setVisible(false);
            spin.stop();
            floating.stop();
            getChildren().clear();
            if (onDone != null) onDone.run();
        });
        out.play();
    }

    private void pop(javafx.scene.Node n, double delay) {
        n.setScaleX(0);
        n.setScaleY(0);
        Timeline t = new Timeline(new KeyFrame(Anim.ms(500),
                new KeyValue(n.scaleXProperty(), 1, Anim.BACK_OUT),
                new KeyValue(n.scaleYProperty(), 1, Anim.BACK_OUT)));
        t.setDelay(Anim.ms(delay));
        t.play();
    }

    /** 색종이가 터진다 */
    private void confetti(double cx, double cy) {
        Color[] colors = {Color.web("#ff8fb1"), Color.web("#ffd27a"), Color.web("#8ec5ff"), Color.web("#9be3b5"), Color.web("#c6a6ff")};
        for (int i = 0; i < 34; i++) {
            Rectangle piece = new Rectangle(7, 11, colors[i % colors.length]);
            piece.setArcWidth(3);
            piece.setArcHeight(3);
            piece.setLayoutX(cx);
            piece.setLayoutY(cy);
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = 120 + random.nextDouble() * 120;
            double dx = Math.cos(angle) * dist, dy = Math.sin(angle) * dist - 40;
            getChildren().add(piece);
            Timeline t = new Timeline(
                    new KeyFrame(Anim.ms(700),
                            new KeyValue(piece.translateXProperty(), dx, Anim.EASE_OUT),
                            new KeyValue(piece.translateYProperty(), dy, Anim.EASE_OUT),
                            new KeyValue(piece.rotateProperty(), random.nextInt(720) - 360, Anim.EASE_OUT)),
                    new KeyFrame(Anim.ms(1700),
                            new KeyValue(piece.translateYProperty(), dy + 160, Anim.EASE_IN),
                            new KeyValue(piece.opacityProperty(), 0, Anim.EASE_IN)));
            t.play();
        }
    }
}
