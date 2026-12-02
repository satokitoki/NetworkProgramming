package client.ui;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.value.WritableValue;
import javafx.util.Duration;

public final class Anim {
    private Anim() {}

    public static final Interpolator EASE_IN_OUT = new Interpolator() {
        @Override protected double curve(double t) {
            return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
        }
    };

    public static final Interpolator EASE_OUT = new Interpolator() {
        @Override protected double curve(double t) { return 1 - Math.pow(1 - t, 3); }
    };

    public static final Interpolator EASE_IN = new Interpolator() {
        @Override protected double curve(double t) { return t * t; }
    };

    public static final Interpolator BACK_OUT = new Interpolator() {
        @Override protected double curve(double t) {
            double c1 = 1.70158, c3 = c1 + 1;
            return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
        }
    };

    public static final Interpolator BOUNCE = new Interpolator() {
        @Override protected double curve(double t) {
            double n = 7.5625, d = 2.75;
            if (t < 1 / d) return n * t * t;
            if (t < 2 / d) return n * (t -= 1.5 / d) * t + 0.75;
            if (t < 2.5 / d) return n * (t -= 2.25 / d) * t + 0.9375;
            return n * (t -= 2.625 / d) * t + 0.984375;
        }
    };

    public static <T> Timeline to(WritableValue<T> value, T to, double ms, Interpolator interpolator) {
        return new Timeline(new KeyFrame(Duration.millis(ms), new KeyValue(value, to, interpolator)));
    }

    public static Duration ms(double ms) { return Duration.millis(ms); }
}
