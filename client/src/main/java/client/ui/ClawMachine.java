package client.ui;

import client.Session.ClawResult;
import client.Session.MachineToy;
import common.ToyCatalog;
import javafx.animation.Animation;
import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.InnerShadow;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.QuadCurveTo;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.transform.Rotate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * 왁뿌 뽑기 기계.
 * - 집게는 사용자가 ←/→ 로 움직이고, drop()으로 내린다.
 * - 기계 안 왁뿌볼 배치는 서버가 보내 준 대로 그린다 (같은 방 사람들은 같은 기계를 본다).
 * - 성공/실패는 서버 결과(deliverResult)를 따른다. 집게가 내려가는 동안 결과가 도착하므로
 *   사용자는 네트워크 지연을 거의 느끼지 못한다.
 */
public class ClawMachine extends StackPane {
    // ----- 크기 (픽셀) -----
    static final double FW = 460, FH = 584;        // 기계 바깥 틀
    static final double GX = 20, GY = 60;           // 유리창 위치
    static final double GW = 420, GH = 504;         // 유리창 크기
    /** 서버 좌표(0~1000) 기준 배출구 오른쪽 끝, 집게가 닿는 범위. 서버 ClawMachine과 같은 값. */
    private static final int CHUTE_RIGHT = 280, REACH = 95;
    private static final double CHUTE_W = GW * CHUTE_RIGHT / 1000.0, CHUTE_H = 118;
    private static final double REST_LEN = 26;      // 집게가 쉬는 높이
    private static final double HOLD_Y = 34;        // 집게 머리에서 잡은 왁뿌볼 윗부분까지
    private static final double ARM_IDLE = 0, ARM_OPEN = 20, ARM_CLOSED = -15;
    private static final double MOVE_SPEED = 230;   // 집게 이동 속도 (픽셀/초)

    // ----- 집게 상태 (애니메이션은 이 값들만 바꾼다) -----
    private final DoubleProperty clawX = new SimpleDoubleProperty(GW * 0.62);
    private final DoubleProperty cableLen = new SimpleDoubleProperty(REST_LEN);
    private final DoubleProperty arm = new SimpleDoubleProperty(ARM_IDLE);
    private final DoubleProperty sway = new SimpleDoubleProperty(0);

    private final Pane glass = new Pane();
    private final Pane pileLayer = new Pane();
    private final Pane fallLayer = new Pane();
    private final Group head = new Group();
    private final Line aimLine = new Line();
    private final RevealOverlay reveal = new RevealOverlay(GW, GH);
    private final BooleanProperty busy = new SimpleBooleanProperty(false);

    /** 화면 속 왁뿌볼 하나 */
    private static final class PileToy {
        final MachineToy data;
        final ImageView view;
        final double x, y, size;

        PileToy(MachineToy data) {
            this.data = data;
            this.x = data.x() / 1000.0 * GW;
            this.y = GH - 176 + data.depth() / 1000.0 * 112;       // 앞쪽일수록 아래에
            this.size = 70 + data.depth() / 1000.0 * 26;            // 앞쪽일수록 크게
            this.view = ToyArt.view(data.kind(), size);
            view.setLayoutX(x - size / 2);
            view.setLayoutY(y - size / 2);
            view.setRotate(Math.floorMod(data.uid() * 37, 19) - 9);  // 번호마다 정해진 기울기
            view.setEffect(shade(data.depth()));
        }

        static ColorAdjust shade(int depth) {
            double back = 1 - depth / 1000.0;
            return new ColorAdjust(0, -0.12 * back, -0.1 * back, 0);
        }
    }

    private final Map<Integer, PileToy> pile = new LinkedHashMap<>();

    // ----- 진행 중인 한 판 -----
    private ClawResult pendingResult;
    private Runnable afterResult;
    private PileToy target;
    private ImageView held;
    private PauseTransition timeout;
    private final List<MachineToy> deferredAdds = new ArrayList<>();

    private Consumer<String> statusListener = s -> {};
    private Consumer<ClawResult> revealedListener = r -> {};

    // ----- 집게 조작 -----
    private boolean left, right;
    private double velocity;
    private long lastNanos;
    private final AnimationTimer mover = new AnimationTimer() {
        @Override public void handle(long now) {
            double dt = lastNanos == 0 ? 0 : Math.min((now - lastNanos) / 1e9, 0.05);
            lastNanos = now;
            double want = busy.get() ? 0 : (right ? MOVE_SPEED : 0) - (left ? MOVE_SPEED : 0);
            velocity += (want - velocity) * Math.min(1, dt * 12);      // 부드럽게 가속/감속
            if (Math.abs(velocity) < 0.5 && want == 0) velocity = 0;
            if (velocity != 0 && !busy.get()) {
                double x = clawX.get() + velocity * dt;
                if (x < 34 || x > GW - 34) velocity = 0;
                clawX.set(Math.max(34, Math.min(GW - 34, x)));
                sway.set(-velocity / MOVE_SPEED * 3);                // 움직이면 살짝 기울어진다
            } else if (!busy.get()) {
                sway.set(sway.get() * 0.85);
            }
            highlightTarget();
        }
    };

    public ClawMachine() {
        setPrefSize(FW, FH);
        setMaxSize(FW, FH);
        setMinSize(FW, FH);

        Pane root = new Pane();
        root.setPrefSize(FW, FH);

        Rectangle frame = new Rectangle(FW, FH);
        frame.setArcWidth(56);
        frame.setArcHeight(56);
        frame.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#ffc2db")), new Stop(0.5, Color.web("#ff9cc8")), new Stop(1, Color.web("#f57fb4"))));
        InnerShadow frameShade = new InnerShadow(22, Color.rgb(255, 255, 255, 0.7));
        frameShade.setOffsetY(-4);
        frame.setEffect(frameShade);

        // 분홍 틀 위 하얀 물방울 무늬
        Group dots = new Group();
        for (double y = 18; y < FH; y += 34) {
            for (double x = 18 + ((int) (y / 34) % 2) * 17; x < FW; x += 34) {
                dots.getChildren().add(new Circle(x, y, 4.5, Color.rgb(255, 255, 255, 0.38)));
            }
        }
        Rectangle dotClip = new Rectangle(FW, FH);
        dotClip.setArcWidth(56);
        dotClip.setArcHeight(56);
        dots.setClip(dotClip);
        Rectangle glassBorder = new Rectangle(GX - 6, GY - 6, GW + 12, GH + 12);
        glassBorder.setArcWidth(40);
        glassBorder.setArcHeight(40);
        glassBorder.setFill(Color.WHITE);
        glassBorder.setEffect(new DropShadow(10, 0, 3, Color.rgb(200, 80, 140, 0.25)));

        buildGlass();
        glass.setLayoutX(GX);
        glass.setLayoutY(GY);

        root.getChildren().addAll(frame, dots, glassBorder, glass, titlePill());
        getChildren().add(root);
        setEffect(new DropShadow(50, 0, 20, Color.rgb(240, 110, 170, 0.32)));

        sceneProperty().addListener((o, a, s) -> {
            if (s != null) { lastNanos = 0; mover.start(); }
            else mover.stop();
        });
    }

    // ===================== 공개 API =====================

    public ReadOnlyBooleanProperty busyProperty() { return busy; }

    public boolean isBusy() { return busy.get(); }

    public void setStatusListener(Consumer<String> l) { statusListener = l; }

    /** 획득 연출(팝업)이 끝났을 때 */
    public void setRevealedListener(Consumer<ClawResult> l) { revealedListener = l; }

    public void setMoveLeft(boolean on) { left = on; }

    public void setMoveRight(boolean on) { right = on; }

    /** 서버가 보낸 기계 전체 상태로 다시 그린다 */
    public void setToys(List<MachineToy> toys) {
        pile.clear();
        pileLayer.getChildren().clear();
        deferredAdds.clear();
        lastHighlight = null;
        toys.stream().sorted(Comparator.comparingInt(MachineToy::depth)).forEach(d -> {
            PileToy p = new PileToy(d);
            pile.put(d.uid(), p);
            pileLayer.getChildren().add(p.view);
            dropIn(p, 0);
        });
    }

    /**
     * 누군가 왁뿌볼을 뽑아서 기계가 바뀌었다.
     * mine이면 내 집게 연출이 왁뿌볼을 치우므로 빠진 왁뿌볼은 건드리지 않고, 새 왁뿌볼은 연출이 끝난 뒤 넣는다.
     */
    public void applyUpdate(int removedUid, MachineToy added, boolean mine) {
        if (mine && busy.get()) {
            deferredAdds.add(added);
            return;
        }
        PileToy gone = pile.remove(removedUid);
        if (gone != null && pileLayer.getChildren().contains(gone.view)) {
            // 다른 사람이 가져간 왁뿌볼: 위로 떠오르며 사라진다
            Timeline up = new Timeline(new KeyFrame(Anim.ms(600),
                    new KeyValue(gone.view.translateYProperty(), -70, Anim.EASE_IN),
                    new KeyValue(gone.view.opacityProperty(), 0, Anim.EASE_IN)));
            up.setOnFinished(e -> pileLayer.getChildren().remove(gone.view));
            up.play();
        }
        addToy(added, mine ? 300 : 700);
    }

    /** 집게를 지금 위치에 내린다. request는 서버에 보낼 집게 위치(0~1000)를 받는다. 진행 중이면 false. */
    public boolean drop(IntConsumer request) {
        if (busy.get()) return false;
        busy.set(true);
        aimLine.setVisible(false);
        pendingResult = null;
        afterResult = null;
        velocity = 0;
        statusListener.accept("집게가 내려가요...");
        request.accept((int) Math.round(clawX.get() / GW * 1000));

        timeout = new PauseTransition(Anim.ms(6000));
        timeout.setOnFinished(e -> { if (pendingResult == null) deliverResult(null); });
        timeout.play();

        target = pickTarget(clawX.get());
        double grabLen = target == null ? GH - 150 : target.y - HOLD_Y - target.size / 2;
        double targetX = target == null ? clawX.get() : target.x;

        SequentialTransition seq = new SequentialTransition(
                new ParallelTransition(Anim.to(arm, ARM_OPEN, 220, Anim.EASE_OUT), Anim.to(sway, 0.0, 220, Anim.EASE_OUT)),
                new ParallelTransition(
                        Anim.to(cableLen, grabLen, 1100, Anim.EASE_IN_OUT),
                        Anim.to(clawX, targetX, 1100, Anim.EASE_IN_OUT)),   // 집게가 왁뿌볼 쪽으로 살짝 미끄러진다
                Anim.to(arm, ARM_CLOSED, 280, Anim.EASE_IN_OUT),
                new PauseTransition(Anim.ms(140)));
        seq.setOnFinished(e -> whenResult(this::afterGrab));
        seq.play();
        return true;
    }

    /** 서버 결과 도착 (null이면 응답 없음) */
    public void deliverResult(ClawResult result) {
        if (!busy.get() || pendingResult != null) return;
        if (timeout != null) timeout.stop();
        pendingResult = result == null ? new ClawResult(false, -2, -1, false) : result;
        if (afterResult != null) {
            Runnable r = afterResult;
            afterResult = null;
            r.run();
        }
    }

    // ===================== 진행 단계 =====================

    private void whenResult(Runnable next) {
        if (pendingResult != null) next.run();
        else {
            statusListener.accept("두근두근...");
            afterResult = next;
        }
    }

    private void afterGrab() {
        ClawResult r = pendingResult;
        if (target != null) SoundFx.squish();
        if (r.win()) {
            // 서버가 고른 왁뿌볼이 내가 노린 왁뿌볼과 다르면 (그 사이 다른 사람이 가져가는 등) 서버 결과를 따른다
            PileToy serverToy = pile.get(r.uid());
            if (target == null || target.data.uid() != r.uid()) {
                if (serverToy != null) pileLayer.getChildren().remove(serverToy.view);
                if (target == null) target = serverToy;
            }
            if (target == null) { liftEmpty(); return; }
            attachTarget(r.kind());
            pile.remove(r.uid());
            pile.remove(target.data.uid());
            liftWin();
        } else if (target != null && r.uid() >= 0) {
            attachTarget(target.data.kind());
            liftMiss();
        } else {
            liftEmpty();
        }
    }

    /** 진열된 왁뿌볼을 집게에 매단다 */
    private void attachTarget(int kind) {
        pileLayer.getChildren().remove(target.view);
        if (kind != target.data.kind()) target.view.setImage(ToyArt.image(kind, target.size));
        held = target.view;
        held.setEffect(null);
        held.setRotate(0);
        held.setTranslateX(0);
        held.setTranslateY(0);
        held.setLayoutX(-target.size / 2);
        held.setLayoutY(HOLD_Y);
        head.getChildren().add(0, held);
    }

    private void liftWin() {
        statusListener.accept("잡았다!");
        Timeline wobble = new Timeline(
                new KeyFrame(Anim.ms(0), new KeyValue(sway, 0)),
                new KeyFrame(Anim.ms(380), new KeyValue(sway, 5, Interpolator.EASE_BOTH)),
                new KeyFrame(Anim.ms(820), new KeyValue(sway, -4, Interpolator.EASE_BOTH)),
                new KeyFrame(Anim.ms(1300), new KeyValue(sway, 2, Interpolator.EASE_BOTH)),
                new KeyFrame(Anim.ms(1800), new KeyValue(sway, 0, Interpolator.EASE_BOTH)));
        SequentialTransition seq = new SequentialTransition(
                new ParallelTransition(Anim.to(cableLen, REST_LEN, 1100, Anim.EASE_IN_OUT), wobble),
                Anim.to(clawX, CHUTE_W / 2, 1000, Anim.EASE_IN_OUT),
                new PauseTransition(Anim.ms(140)),
                Anim.to(arm, ARM_OPEN, 200, Anim.EASE_OUT));
        seq.setOnFinished(e -> dropIntoChute());
        seq.play();
    }

    private void dropIntoChute() {
        double size = target.size;
        head.getChildren().remove(held);
        held.setLayoutX(clawX.get() - size / 2);
        held.setLayoutY(cableLen.get() + HOLD_Y);
        fallLayer.getChildren().add(held);
        ImageView falling = held;
        held = null;

        Timeline fall = new Timeline(new KeyFrame(Anim.ms(480),
                new KeyValue(falling.layoutYProperty(), GH - size * 0.55, Anim.EASE_IN),
                new KeyValue(falling.scaleXProperty(), 0.88, Anim.EASE_IN),
                new KeyValue(falling.scaleYProperty(), 0.88, Anim.EASE_IN)));
        Timeline fade = new Timeline(new KeyFrame(Anim.ms(220), new KeyValue(falling.opacityProperty(), 0)));
        SequentialTransition seq = new SequentialTransition(fall, fade);
        seq.setOnFinished(e -> fallLayer.getChildren().remove(falling));
        seq.play();
        new Timeline(new KeyFrame(Anim.ms(460), e -> SoundFx.pop())).play();

        ClawResult result = pendingResult;
        PauseTransition beforeReveal = new PauseTransition(Anim.ms(420));
        beforeReveal.setOnFinished(e -> {
            ToyCatalog.Toy toy = ToyCatalog.get(result.kind());
            statusListener.accept(toy.name() + (result.isNew() ? " — 새 왁뿌!" : " — 하나 더 모았어요"));
            // 연출이 끝난 뒤에야 다음 판을 할 수 있다 (도감도 그때 채워진다)
            SoundFx.crack();
            reveal.show(result, () -> {
                revealedListener.accept(result);
                finish(true);
            });
        });
        beforeReveal.play();
    }

    private void liftMiss() {
        boolean noAnswer = pendingResult.uid() == -2;
        double slipAt = cableLen.get() - 70 - Math.random() * 60;
        SequentialTransition seq = new SequentialTransition(
                Anim.to(cableLen, slipAt, 640, Anim.EASE_IN_OUT),
                Anim.to(arm, ARM_IDLE + 6, 140, Anim.EASE_OUT));
        seq.setOnFinished(e -> {
            slipBack();
            statusListener.accept(noAnswer ? "서버 응답이 없어요. 다시 시도해 주세요" : "아깝다! 미끄러졌어요");
            Timeline rise = Anim.to(cableLen, REST_LEN, 720, Anim.EASE_IN_OUT);
            rise.setOnFinished(ev -> finish(false));
            rise.play();
        });
        seq.play();
    }

    private void liftEmpty() {
        boolean noAnswer = pendingResult.uid() == -2;
        statusListener.accept(noAnswer ? "서버 응답이 없어요. 다시 시도해 주세요" : "빈손이에요. 왁뿌볼 위에서 내려 보세요");
        Timeline rise = Anim.to(cableLen, REST_LEN, 900, Anim.EASE_IN_OUT);
        rise.setOnFinished(e -> finish(false));
        rise.play();
    }

    /** 집게에서 미끄러진 왁뿌볼이 제자리로 떨어진다 */
    private void slipBack() {
        double startY = cableLen.get() + HOLD_Y;
        head.getChildren().remove(held);
        ImageView v = held;
        held = null;
        v.setLayoutX(target.x - target.size / 2);
        v.setTranslateX(clawX.get() - target.x);
        v.setLayoutY(target.y - target.size / 2);
        v.setTranslateY(startY - (target.y - target.size / 2));
        v.setEffect(PileToy.shade(target.data.depth()));
        insertByDepth(target);
        new Timeline(new KeyFrame(Anim.ms(330), e -> SoundFx.squish())).play();
        new Timeline(new KeyFrame(Anim.ms(640),
                new KeyValue(v.translateYProperty(), 0, Anim.BOUNCE),
                new KeyValue(v.translateXProperty(), 0, Anim.EASE_OUT),
                new KeyValue(v.rotateProperty(), Math.floorMod(target.data.uid() * 37, 19) - 9, Anim.EASE_OUT))).play();
    }

    private void finish(boolean fromChute) {
        SequentialTransition seq = new SequentialTransition(
                new ParallelTransition(Anim.to(arm, ARM_IDLE, 240, Anim.EASE_IN_OUT), Anim.to(sway, 0.0, 240, Anim.EASE_OUT)));
        if (fromChute) {
            seq.getChildren().addAll(new PauseTransition(Anim.ms(300)), Anim.to(clawX, CHUTE_W + 70, 700, Anim.EASE_IN_OUT));
        }
        seq.setOnFinished(e -> {
            busy.set(false);
            aimLine.setVisible(true);
            for (MachineToy d : deferredAdds) addToy(d, 200);
            deferredAdds.clear();
        });
        seq.play();
    }

    // ===================== 진열장 =====================

    /** 집게 아래에서 닿을 왁뿌볼: 범위 안에서 가장 앞쪽 (서버와 같은 규칙) */
    private PileToy pickTarget(double clawPx) {
        double clawUnits = clawPx / GW * 1000;
        PileToy best = null;
        for (PileToy d : pile.values()) {
            if (!pileLayer.getChildren().contains(d.view)) continue;
            if (Math.abs(d.data.x() - clawUnits) <= REACH && (best == null || d.data.depth() > best.data.depth())) best = d;
        }
        return best;
    }

    /** 지금 집게 아래 왁뿌볼을 살짝 밝혀서 조준을 돕는다 */
    private PileToy lastHighlight;

    private void highlightTarget() {
        PileToy t = busy.get() ? null : pickTarget(clawX.get());
        if (t == lastHighlight) return;
        if (lastHighlight != null && pileLayer.getChildren().contains(lastHighlight.view)) {
            lastHighlight.view.setEffect(PileToy.shade(lastHighlight.data.depth()));
        }
        if (t != null) {
            ColorAdjust bright = new ColorAdjust(0, 0.05, 0.12, 0);
            bright.setInput(new DropShadow(18, Color.web("#fff3a6", 0.75)));
            t.view.setEffect(bright);
        }
        lastHighlight = t;
    }

    private void addToy(MachineToy d, double delay) {
        PileToy p = new PileToy(d);
        pile.put(d.uid(), p);
        insertByDepth(p);
        dropIn(p, delay);
    }

    private void dropIn(PileToy p, double delay) {
        p.view.setOpacity(0);
        p.view.setTranslateY(-50);
        Timeline in = new Timeline(new KeyFrame(Anim.ms(700),
                new KeyValue(p.view.opacityProperty(), 1, Anim.EASE_OUT),
                new KeyValue(p.view.translateYProperty(), 0, Anim.BOUNCE)));
        in.setDelay(Anim.ms(delay + Math.random() * 200));
        in.play();
    }

    /** 뒤쪽 왁뿌볼이 먼저 그려지도록 깊이 순서를 지켜 넣는다 */
    private void insertByDepth(PileToy d) {
        pileLayer.getChildren().remove(d.view);
        int index = 0;
        for (Node n : pileLayer.getChildren()) {
            PileToy other = null;
            for (PileToy p : pile.values()) if (p.view == n) other = p;
            if (other != null && other.data.depth() <= d.data.depth()) index++;
        }
        pileLayer.getChildren().add(Math.min(index, pileLayer.getChildren().size()), d.view);
    }

    // ===================== 그림 =====================

    private void buildGlass() {
        glass.setPrefSize(GW, GH);
        Rectangle clip = new Rectangle(GW, GH);
        clip.setArcWidth(30);
        clip.setArcHeight(30);
        glass.setClip(clip);

        Rectangle bg = new Rectangle(GW, GH, new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#f7f0ff")), new Stop(1, Color.web("#ffe6f2"))));
        Rectangle floorGlow = new Rectangle(0, GH - 260, GW, 260);
        floorGlow.setFill(new RadialGradient(0, 0, 0.6, 1, 0.75, true,
                CycleMethod.NO_CYCLE, new Stop(0, Color.web("#ffc3df", 0.7)), new Stop(1, Color.TRANSPARENT)));
        Rectangle rail = new Rectangle(0, 0, GW, 14);
        rail.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#ffffff")), new Stop(1, Color.web("#e6d8f5"))));

        Rectangle chuteBack = new Rectangle(0, GH - CHUTE_H, CHUTE_W, CHUTE_H + 10);
        chuteBack.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#c8f5e6", 0.6)), new Stop(1, Color.web("#8fe3cb", 0.8))));

        // 조준선: 집게 바로 아래로 희미한 점선
        aimLine.startXProperty().bind(clawX);
        aimLine.endXProperty().bind(clawX);
        aimLine.startYProperty().bind(cableLen.add(92));
        aimLine.setEndY(GH - 30);
        aimLine.setStroke(Color.web("#c7a8e0", 0.55));
        aimLine.setStrokeWidth(2);
        aimLine.getStrokeDashArray().addAll(6.0, 8.0);

        buildClaw();

        Rectangle chuteFront = new Rectangle(0, GH - CHUTE_H + 22, CHUTE_W, CHUTE_H);
        chuteFront.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#e9fff7", 0.55)), new Stop(1, Color.web("#a6ebd6", 0.8))));
        Path chuteEdge = new Path(new MoveTo(0, GH - CHUTE_H + 2),
                new QuadCurveTo(CHUTE_W - 2, GH - CHUTE_H + 2, CHUTE_W - 2, GH - CHUTE_H + 14),
                new QuadCurveTo(CHUTE_W - 2, GH, CHUTE_W - 2, GH + 4));
        chuteEdge.setStroke(Color.web("#5fd6b4"));
        chuteEdge.setStrokeWidth(4);
        chuteEdge.setFill(null);
        chuteEdge.setStrokeLineCap(StrokeLineCap.ROUND);
        chuteEdge.setEffect(new DropShadow(10, Color.web("#5fd6b4", 0.6)));

        Polygon shine1 = new Polygon(70, 0, 130, 0, 0, GH * 0.62, 0, GH * 0.38);
        shine1.setFill(Color.rgb(255, 255, 255, 0.35));
        Polygon shine2 = new Polygon(GW - 40, 0, GW - 10, 0, GW * 0.42, GH, GW * 0.42 - 34, GH);
        shine2.setFill(Color.rgb(255, 255, 255, 0.25));
        Rectangle glassEdge = new Rectangle(GW, GH);
        glassEdge.setArcWidth(30);
        glassEdge.setArcHeight(30);
        glassEdge.setFill(Color.TRANSPARENT);
        glassEdge.setStroke(Color.rgb(255, 255, 255, 0.8));
        glassEdge.setStrokeWidth(3);

        glass.getChildren().addAll(bg, floorGlow, chuteBack, aimLine, pileLayer, cable(), head, fallLayer,
                chuteFront, chuteEdge, rail, shine1, shine2, glassEdge, reveal);
        reveal.setVisible(false);
    }

    private Line cable() {
        Line l = new Line();
        l.startXProperty().bind(clawX);
        l.endXProperty().bind(clawX);
        l.setStartY(8);
        l.endYProperty().bind(cableLen.add(4));
        l.setStroke(Color.web("#cdb8ec"));
        l.setStrokeWidth(3);
        return l;
    }

    private void buildClaw() {
        head.translateXProperty().bind(clawX);
        head.translateYProperty().bind(cableLen);
        Rotate swayRotate = new Rotate(0, 0, 0);
        swayRotate.angleProperty().bind(sway);
        head.getTransforms().add(swayRotate);

        Path leftArm = armPath(-1), rightArm = armPath(1);
        Rotate lr = new Rotate(0, -15, 22), rr = new Rotate(0, 15, 22);
        lr.angleProperty().bind(arm);
        rr.angleProperty().bind(arm.negate());
        leftArm.getTransforms().add(lr);
        rightArm.getTransforms().add(rr);

        Rectangle hub = new Rectangle(-30, 0, 60, 30);
        hub.setArcWidth(16);
        hub.setArcHeight(16);
        hub.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#ffffff")), new Stop(1, Color.web("#e3d6fb"))));
        hub.setStroke(Color.web("#c9b4f2"));
        hub.setStrokeWidth(1.5);
        Circle led = new Circle(0, 15, 4.5, Color.web("#ff6fa8"));
        led.setEffect(new DropShadow(10, Color.web("#ff6fa8")));
        Timeline blink = new Timeline(
                new KeyFrame(Anim.ms(0), new KeyValue(led.opacityProperty(), 1)),
                new KeyFrame(Anim.ms(900), new KeyValue(led.opacityProperty(), 0.45, Interpolator.EASE_BOTH)),
                new KeyFrame(Anim.ms(1800), new KeyValue(led.opacityProperty(), 1, Interpolator.EASE_BOTH)));
        blink.setCycleCount(Animation.INDEFINITE);
        blink.play();

        head.getChildren().addAll(leftArm, rightArm, hub, led);
        head.setEffect(new DropShadow(10, 0, 4, Color.rgb(140, 90, 170, 0.3)));
    }

    private static Path armPath(int side) {
        Path p = new Path(new MoveTo(side * 15, 22),
                new QuadCurveTo(side * 46, 52, side * 32, 80),
                new QuadCurveTo(side * 28, 86, side * 20, 88));
        p.setStroke(new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#d9c9ff")), new Stop(1, Color.web("#a88cf0"))));
        p.setStrokeWidth(7);
        p.setStrokeLineCap(StrokeLineCap.ROUND);
        p.setFill(null);
        return p;
    }

    private Node titlePill() {
        HBox letters = new HBox(10);
        letters.setAlignment(Pos.CENTER);
        for (char c : "왁뿌뽑기".toCharArray()) {
            Text t = new Text(String.valueOf(c));
            t.setFont(Theme.display(32));
            t.setFill(Color.web("#ff6fa8"));
            t.setEffect(new DropShadow(0, 0, 2, Color.web("#ffd1e5")));
            letters.getChildren().add(t);
        }
        StackPane pill = new StackPane(letters);
        pill.setPrefSize(250, 58);
        pill.setMaxSize(250, 58);
        pill.setStyle("-fx-background-color: #f2d0e2, white; -fx-background-insets: 0, 0 0 4 0;"
                + "-fx-background-radius: 29; -fx-border-color: #ffb3d4; -fx-border-width: 3; -fx-border-radius: 29;");
        pill.setEffect(new DropShadow(16, 0, 5, Color.rgb(230, 100, 160, 0.35)));
        pill.setLayoutX((FW - 250) / 2);
        pill.setLayoutY(2);
        return pill;
    }
}
