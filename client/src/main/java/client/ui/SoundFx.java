package client.ui;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 왁뿌 효과음. 소리 파일 없이 프로그램이 직접 파형을 만들어 재생한다 (Java 기본 javax.sound 사용).
 * - crack: 왁스가 '파삭' 깨지는 소리 (짧은 잡음 조각들이 빠르게 이어짐)
 * - pop: '뿅' 하고 튀는 소리
 * - squish: '뭉' 하고 눌리는 낮은 소리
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
    private static byte[] crack, pop, squish;

    public static void setEnabled(boolean on) { enabled = on; }

    public static boolean isEnabled() { return enabled; }

    public static void crack() { play(crack == null ? crack = makeCrack() : crack); }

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

    /** 파삭: 여러 개의 아주 짧은 잡음 '톡'을 불규칙하게 겹친다 */
    private static byte[] makeCrack() {
        int n = (int) (RATE * 0.22);
        double[] s = new double[n];
        Random r = new Random(11);
        double t = 0;
        while (t < 0.16) {
            int start = (int) (t * RATE), len = (int) (RATE * (0.004 + r.nextDouble() * 0.01));
            double amp = 0.9 * (1 - t / 0.2);
            double prev = 0;
            for (int i = 0; i < len && start + i < n; i++) {
                double noise = r.nextDouble() * 2 - 1;
                double hp = noise - prev * 0.6;                  // 높은 소리만 남겨 바삭하게
                prev = noise;
                s[start + i] += hp * amp * Math.exp(-i / (len * 0.35));
            }
            t += 0.006 + r.nextDouble() * 0.018;
        }
        return toPcm(s, 0.55);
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

    private static byte[] toPcm(double[] s, double volume) {
        byte[] out = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            int v = (int) Math.max(-32767, Math.min(32767, s[i] * volume * 32767));
            out[i * 2] = (byte) v;
            out[i * 2 + 1] = (byte) (v >> 8);
        }
        return out;
    }
}
