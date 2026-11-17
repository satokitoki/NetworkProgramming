package client.ui;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.value.WritableValue;
import javafx.util.Duration;

/**
 * 애니메이션 도우미.
 * 움직임이 '부드럽게' 느껴지는 핵심은 속도 곡선(이징)이다.
 * 시작과 끝에서 천천히 움직이게 하거나, 살짝 튕기게 하면 기계 같은 느낌이 사라진다.
 */
public final class Anim {
    private Anim() {}

    /** 천천히 시작해서 천천히 멈춘다 (집게 이동) */
    public static final Interpolator EASE_IN_OUT = new Interpolator() {
        @Override protected double curve(double t) {
            return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
        }
    };

    /** 빠르게 시작해서 부드럽게 멈춘다 */
    public static final Interpolator EASE_OUT = new Interpolator() {
        @Override protected double curve(double t) { return 1 - Math.pow(1 - t, 3); }
    };

    /** 점점 빨라진다 (떨어지는 물체) */
    public static final Interpolator EASE_IN = new Interpolator() {
        @Override protected double curve(double t) { return t * t; }
    };

    /** 목표를 살짝 지나쳤다가 돌아온다 (팝업, 도감 칸) */
    public static final Interpolator BACK_OUT = new Interpolator() {
        @Override protected double curve(double t) {
            double c1 = 1.70158, c3 = c1 + 1;
            return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
        }
    };

    /** 바닥에 떨어져 통통 튄다 */
    public static final Interpolator BOUNCE = new Interpolator() {
        @Override protected double curve(double t) {
            double n = 7.5625, d = 2.75;
            if (t < 1 / d) return n * t * t;
            if (t < 2 / d) return n * (t -= 1.5 / d) * t + 0.75;
            if (t < 2.5 / d) return n * (t -= 2.25 / d) * t + 0.9375;
            return n * (t -= 2.625 / d) * t + 0.984375;
        }
    };

    /** 값 하나를 ms 동안 to까지 바꾸는 타임라인 */
    public static <T> Timeline to(WritableValue<T> value, T to, double ms, Interpolator interpolator) {
        return new Timeline(new KeyFrame(Duration.millis(ms), new KeyValue(value, to, interpolator)));
    }

    public static Duration ms(double ms) { return Duration.millis(ms); }
}
