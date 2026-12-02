package client.ui;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
    private static byte[][] keys, clicks;
    private static byte[] crunch;
    private static boolean warned;
    private static long lastKey;
    private static final Random PICK = new Random();

    public static void setEnabled(boolean on) { enabled = on; }

    public static boolean isEnabled() { return enabled; }

    public static synchronized void crack() {
        if (crackThin == null) {
            crackThin = makeCrackThin();
            crackThick = makeCrackThick();
        }
        play(thickNext ? crackThick : crackThin);
        thickNext = !thickNext;
    }

    public static synchronized void crunch() {
        if (crunch == null) crunch = makeCrunch();
        play(crunch);
    }

    public static synchronized void click() {
        if (clicks == null) {
            clicks = new byte[4][];
            for (int i = 0; i < clicks.length; i++) clicks[i] = toPcm(clicks(0.14, 3, 8, 2, 5, 0.85, 0, 0, 1.3, 40 + i), 0.55);
        }
        play(clicks[PICK.nextInt(clicks.length)]);
    }

    public static synchronized void key() {
        long now = System.currentTimeMillis();
        if (now - lastKey < 25) return;
        lastKey = now;
        if (keys == null) keys = loadKeySounds();
        play(keys[PICK.nextInt(keys.length)]);
    }

    private static byte[][] loadKeySounds() {
        java.util.List<byte[]> list = new java.util.ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            try (java.io.InputStream raw = SoundFx.class.getResourceAsStream("/client/sounds/key-" + i + ".wav")) {
                if (raw == null) continue;
                javax.sound.sampled.AudioInputStream in = AudioSystem.getAudioInputStream(new java.io.BufferedInputStream(raw));
                AudioFormat target = new AudioFormat(RATE, 16, 1, true, false);
                list.add(AudioSystem.getAudioInputStream(target, in).readAllBytes());
            } catch (Exception e) {

            }
        }
        if (list.isEmpty()) {
            for (int i = 0; i < 6; i++) list.add(makeKeyClick(i));
        }
        return list.toArray(new byte[0][]);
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
            } catch (Exception | Error e) {

                if (!warned) {
                    warned = true;
                    System.err.println("[효과음] 재생 실패: " + e);
                }
            }
        });
    }

    private static byte[] makeCrackThin() {
        return toPcm(clicks(0.36, 3, 10, 2, 6, 0.9, 0, 0, 1.2, 1), 0.8);
    }

    private static byte[] makeCrackThick() {
        double[] s = clicks(0.44, 8, 22, 4, 12, 0.5, 900, 0.35, 2.0, 2);
        Random r = new Random(9);
        int burst = (int) (RATE * 0.024);
        for (int i = 0; i < burst && i < s.length; i++) {
            s[i] += (r.nextDouble() * 2 - 1) * Math.exp(-i / (RATE * 0.007)) * 2.2;
        }
        return toPcm(s, 0.8);
    }

    private static byte[] makeCrunch() {
        double[] s = new double[(int) (RATE * 0.42)];
        double[][] bites = {{0.0, 1.0}, {0.07, 0.8}, {0.15, 0.65}};
        for (int k = 0; k < bites.length; k++) {
            double[] bite = clicks(0.12, 5, 12, 4, 10, 0.45, 520, 0.4, 1.6, 70 + k);
            int start = (int) (RATE * bites[k][0]);
            for (int i = 0; i < bite.length && start + i < s.length; i++) s[start + i] += bite[i] * bites[k][1];
        }
        double[] tail = clicks(0.2, 3, 9, 2, 6, 0.85, 0, 0, 1.4, 80);
        int start = (int) (RATE * 0.2);
        for (int i = 0; i < tail.length && start + i < s.length; i++) s[start + i] += tail[i] * 0.45;
        return toPcm(s, 0.8);
    }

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

    private static byte[] makeKeyClick(long seed) {
        Random r = new Random(seed * 31 + 7);
        int n = (int) (RATE * 0.06);
        double[] s = new double[n];
        double prev = 0;
        int click = (int) (RATE * (0.003 + r.nextDouble() * 0.002));
        for (int i = 0; i < click; i++) {
            double noise = r.nextDouble() * 2 - 1;
            s[i] += (noise - prev * 0.95) * Math.exp(-i / (click * 0.35));
            prev = noise;
        }
        double thudHz = 70 + r.nextDouble() * 40, phase = 0;
        int start = (int) (RATE * 0.004);
        for (int i = 0; start + i < n; i++) {
            double t = i / RATE;
            phase += 2 * Math.PI * thudHz / RATE;
            s[start + i] += Math.sin(phase) * 0.9 * Math.exp(-t / 0.012) * Math.min(1, t * 2000);
        }
        return toPcm(s, 0.5);
    }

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
