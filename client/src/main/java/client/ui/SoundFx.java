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
 * - crunch: 집게가 왁뿌를 꽉 집을 때 나는 '아그작' (굵은 왁스 덩어리가 몇 번 크게 부서짐)
 * - click: 마우스를 누를 때마다 나는 작은 '바삭' (왁스 깨지는 소리를 짧게 줄인 것)
 * - key: 타자를 칠 때마다 나는 키보드 소리.
 *   resources/client/sounds/key-1.wav ~ key-6.wav 가 있으면 그 녹음을 쓰고 (저장소에는 올리지 않는 리소스),
 *   없으면 키보드처럼 '딸깍'하는 소리를 코드로 만들어 쓴다.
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
    private static byte[][] keys, clicks;
    private static byte[] crunch;
    private static boolean warned;
    private static long lastKey;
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

    /** 아그작: 집게로 왁뿌를 집을 때 */
    public static synchronized void crunch() {
        if (crunch == null) crunch = makeCrunch();
        play(crunch);
    }

    /** 마우스 클릭마다 작은 왁스 '바삭'. 4가지 중 하나를 골라 같은 소리 반복을 피한다 */
    public static synchronized void click() {
        if (clicks == null) {
            clicks = new byte[4][];
            for (int i = 0; i < clicks.length; i++) clicks[i] = toPcm(clicks(0.14, 3, 8, 2, 5, 0.85, 0, 0, 1.3, 40 + i), 0.55);
        }
        play(clicks[PICK.nextInt(clicks.length)]);
    }

    /** 타자 한 글자마다 키보드 소리. 너무 빠르게 겹치지 않도록 25ms 안의 연속 호출은 건너뛴다 */
    public static synchronized void key() {
        long now = System.currentTimeMillis();
        if (now - lastKey < 25) return;
        lastKey = now;
        if (keys == null) keys = loadKeySounds();
        play(keys[PICK.nextInt(keys.length)]);
    }

    /** 녹음 파일(key-1.wav ...)을 읽는다. 하나도 없으면 코드로 만든 소리 6개를 쓴다. */
    private static byte[][] loadKeySounds() {
        java.util.List<byte[]> list = new java.util.ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            try (java.io.InputStream raw = SoundFx.class.getResourceAsStream("/client/sounds/key-" + i + ".wav")) {
                if (raw == null) continue;
                javax.sound.sampled.AudioInputStream in = AudioSystem.getAudioInputStream(new java.io.BufferedInputStream(raw));
                AudioFormat target = new AudioFormat(RATE, 16, 1, true, false);
                list.add(AudioSystem.getAudioInputStream(target, in).readAllBytes());
            } catch (Exception e) {
                // 읽을 수 없는 파일은 건너뛴다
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
                // 소리 장치가 없으면 효과음 없이 진행한다. 원인을 알 수 있게 처음 한 번만 알려 준다.
                if (!warned) {
                    warned = true;
                    System.err.println("[효과음] 재생 실패: " + e);
                }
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
     * 아그작: 굵은 '아그' 두세 번과 잘게 부서지는 '작'을 이어 붙인다.
     * 바스락보다 조각 간격이 넓고 낮은 울림(body)을 더 섞어서 묵직하게 들린다.
     */
    private static byte[] makeCrunch() {
        double[] s = new double[(int) (RATE * 0.42)];
        double[][] bites = {{0.0, 1.0}, {0.07, 0.8}, {0.15, 0.65}};     // 시작 시각(초), 크기
        for (int k = 0; k < bites.length; k++) {
            double[] bite = clicks(0.12, 5, 12, 4, 10, 0.45, 520, 0.4, 1.6, 70 + k);
            int start = (int) (RATE * bites[k][0]);
            for (int i = 0; i < bite.length && start + i < s.length; i++) s[start + i] += bite[i] * bites[k][1];
        }
        double[] tail = clicks(0.2, 3, 9, 2, 6, 0.85, 0, 0, 1.4, 80);    // 마지막에 잘게 부서지는 '작'
        int start = (int) (RATE * 0.2);
        for (int i = 0; i < tail.length && start + i < s.length; i++) s[start + i] += tail[i] * 0.45;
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
     * 키보드 '딸깍': 높은 '딸'(아주 짧은 잡음) + 낮은 '깍'(키가 바닥에 닿는 둔탁한 울림).
     * 실제 기계식 키보드 소리를 분석해 보면 2kHz 이상의 짧은 소리와 100Hz 아래의 울림이 대부분이라 그 둘을 섞었다.
     */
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
