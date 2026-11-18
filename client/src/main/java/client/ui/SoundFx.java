package client.ui;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 왁뿌 효과음. 소리 파일 없이 프로그램이 직접 파형을 만들어 재생한다 (Java 기본 javax.sound 사용).
 * - crack: 왁스가 깨지는 소리. 부를 때마다 '바스락'(얇은 왁스)과 '쩍'(두꺼운 왁스)을 번갈아 낸다
 * - pop: '뿅' 하고 튀는 소리
 * - squish: '뭉' 하고 눌리는 낮은 소리
 * - bubble: 타자를 칠 때마다 나는 '보글' 소리 (높이가 조금씩 다른 4가지 중 하나)
 * 소리 장치가 없는 컴퓨터에서는 조용히 넘어간다.
 */
public final class SoundFx {
    private SoundFx() {}

    private static final float RATE = 44100f;
    private static final ExecutorService PLAYER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "sound");
        t.setDaemon(true);
        return t;
    });
    private static volatile boolean enabled = true;
    private static byte[] crackThin, crackThick, pop, squish;
    private static boolean thickNext;
    private static byte[][] bubbles;
    private static long lastBubble;
    private static final Random PICK = new Random();

    public static void setEnabled(boolean on) { enabled = on; }

    public static boolean isEnabled() { return enabled; }

    /** 왁스 깨지는 소리: 바스락 → 쩍 → 바스락 ... 번갈아 낸다 (같은 소리가 반복되면 단조롭기 때문) */
    public static synchronized void crack() {
        if (crackThin == null) {
            crackThin = makeCrackThin();
            crackThick = makeCrackThick();
        }
        play(thickNext ? crackThick : crackThin);
        thickNext = !thickNext;
    }

    /** 보글: 타자 한 글자마다. 너무 빠르게 겹치지 않도록 25ms 안의 연속 호출은 건너뛴다 */
    public static synchronized void bubble() {
        long now = System.currentTimeMillis();
        if (now - lastBubble < 25) return;
        lastBubble = now;
        if (bubbles == null) {
            double[] pitches = {620, 700, 780, 880};
            bubbles = new byte[pitches.length][];
            for (int i = 0; i < pitches.length; i++) bubbles[i] = makeBubble(pitches[i]);
        }
        play(bubbles[PICK.nextInt(bubbles.length)]);
    }

    public static void pop() { play(pop == null ? pop = makePop() : pop); }

    public static void squish() { play(squish == null ? squish = makeSquish() : squish); }

    private static void play(byte[] pcm) {
        if (!enabled) return;
        PLAYER.submit(() -> {
            try {
                Clip clip = AudioSystem.getClip();
                clip.open(new AudioFormat(RATE, 16, 1, true, false), pcm, 0, pcm.length);
                clip.addLineListener(e -> { if (e.getType() == javax.sound.sampled.LineEvent.Type.STOP) clip.close(); });
                clip.start();
            } catch (Exception | Error ignored) {
                // 소리 장치가 없으면 효과음 없이 진행
            }
        });
    }

    /** 바스락: 얇은 왁스가 가볍게 부서지는 소리 (아주 짧은 '톡' 소리를 촘촘하게 이어 붙임) */
    private static byte[] makeCrackThin() {
        return toPcm(clicks(0.36, 3, 10, 2, 6, 0.9, 0, 0, 1.2, 1), 0.8);
    }

    /** 쩍: 두꺼운 왁스가 크게 한 번 갈라지고 잔 부스러기가 이어지는 소리 */
    private static byte[] makeCrackThick() {
        double[] s = clicks(0.44, 8, 22, 4, 12, 0.5, 900, 0.35, 2.0, 2);
        Random r = new Random(9);
        int burst = (int) (RATE * 0.024);
        for (int i = 0; i < burst && i < s.length; i++) {
            s[i] += (r.nextDouble() * 2 - 1) * Math.exp(-i / (RATE * 0.007)) * 2.2;   // 처음의 큰 '쩍'
        }
        return toPcm(s, 0.8);
    }

    /**
     * 짧은 잡음 조각(톡)을 불규칙한 간격으로 이어 붙여 부서지는 소리를 만든다.
     * gap: 조각 사이 간격(ms), len: 조각 길이(ms), highPass: 클수록 높고 바삭한 소리,
     * bodyHz/bodyAmount: 조각에 섞는 낮은 울림, decay: 뒤로 갈수록 작아지는 정도
     */
    private static double[] clicks(double seconds, double gapMin, double gapMax, double lenMin, double lenMax,
                                   double highPass, double bodyHz, double bodyAmount, double decay, long seed) {
        Random r = new Random(seed);
        int n = (int) (RATE * seconds);
        double[] s = new double[n];
        double t = 0;
        while (t < seconds * 0.85) {
            int start = (int) (t * RATE);
            int len = (int) (RATE * (lenMin + r.nextDouble() * (lenMax - lenMin)) / 1000);
            double amp = Math.pow(1 - t / seconds, decay) * (0.5 + r.nextDouble() * 0.5);
            double prev = 0;
            for (int i = 0; i < len && start + i < n; i++) {
                double noise = r.nextDouble() * 2 - 1;
                double crisp = noise - prev * highPass;
                prev = noise;
                double body = Math.sin(2 * Math.PI * bodyHz * i / RATE) * bodyAmount;
                s[start + i] += (crisp + body) * amp * Math.exp(-i / (len * 0.3));
            }
            t += (gapMin + r.nextDouble() * (gapMax - gapMin)) / 1000;
        }
        return s;
    }

    /** 뿅: 높이가 빠르게 올라가는 짧은 사인파 */
    private static byte[] makePop() {
        int n = (int) (RATE * 0.12);
        double[] s = new double[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = i / RATE;
            phase += 2 * Math.PI * (520 + 900 * t / 0.12) / RATE;
            s[i] = Math.sin(phase) * Math.exp(-t * 28);
        }
        return toPcm(s, 0.45);
    }

    /**
     * 보글: 물방울이 올라오며 '퐁' 하는 소리 두 개를 살짝 겹쳐 '보글'처럼 들리게 한다.
     * 물방울 소리는 높이가 빠르게 올라가면서 금방 사라지는 사인파로 흉내 낸다.
     */
    private static byte[] makeBubble(double baseHz) {
        int n = (int) (RATE * 0.13);
        double[] s = new double[n];
        addDrop(s, 0, baseHz, 0.06, 1.0);
        addDrop(s, (int) (RATE * 0.035), baseHz * 1.35, 0.05, 0.6);
        return toPcm(s, 0.35);
    }

    private static void addDrop(double[] s, int start, double hz, double seconds, double amp) {
        int len = (int) (RATE * seconds);
        double phase = 0;
        for (int i = 0; i < len && start + i < s.length; i++) {
            double t = i / RATE;
            phase += 2 * Math.PI * hz * (1 + 1.4 * t / seconds) / RATE;      // 높이가 올라간다
            double env = Math.min(1, t * 900) * Math.exp(-t / (seconds * 0.35));
            s[start + i] += Math.sin(phase) * env * amp;
        }
    }

    /** 뭉: 낮게 떨어지는 사인파 + 약간의 잡음 */
    private static byte[] makeSquish() {
        int n = (int) (RATE * 0.16);
        double[] s = new double[n];
        Random r = new Random(5);
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = i / RATE;
            phase += 2 * Math.PI * (220 - 120 * t / 0.16) / RATE;
            s[i] = (Math.sin(phase) * 0.85 + (r.nextDouble() * 2 - 1) * 0.12) * Math.exp(-t * 18) * Math.min(1, t * 400);
        }
        return toPcm(s, 0.5);
    }

    /** 가장 큰 소리가 volume이 되도록 맞춰서 16비트 소리 데이터로 바꾼다 */
    private static byte[] toPcm(double[] s, double volume) {
        double peak = 1e-9;
        for (double x : s) peak = Math.max(peak, Math.abs(x));
        byte[] out = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            int v = (int) Math.max(-32767, Math.min(32767, s[i] / peak * volume * 32767));
            out[i * 2] = (byte) v;
            out[i * 2 + 1] = (byte) (v >> 8);
        }
        return out;
    }
}
