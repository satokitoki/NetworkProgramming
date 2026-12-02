package server;

import common.ToyCatalog;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

public class ClawMachine {
    public static final int CHUTE_RIGHT = 280;
    public static final int REACH = 95;

    public static final int MIN_EACH = 2, MAX_EACH = 3;

    private static final int FORCE_WIN = Integer.getInteger("claw.win", -1);

    public record Toy(int uid, int kind, int x, int depth) {
        public String encode() { return uid + ":" + kind + ":" + x + ":" + depth; }
    }

    public record Outcome(boolean win, Toy touched, Toy added) {}

    private final Random random;
    private final List<Toy> toys = new ArrayList<>();
    private int nextUid = 1;

    public ClawMachine(Random random) {
        this.random = random;

        for (int kind = 0; kind < ToyCatalog.size(); kind++) {
            int copies = MIN_EACH + random.nextInt(MAX_EACH - MIN_EACH + 1);
            for (int i = 0; i < copies; i++) toys.add(spawn(kind));
        }
    }

    public synchronized Outcome play(int clawX) {
        Toy touched = null;
        for (Toy d : toys) {
            if (Math.abs(d.x() - clawX) <= REACH && (touched == null || d.depth() > touched.depth())) touched = d;
        }
        if (touched == null) return new Outcome(false, null, null);

        int distance = Math.abs(touched.x() - clawX);
        double chance = distance <= 20 ? 0.85 : 0.85 * (REACH - distance) / (REACH - 20.0);
        chance *= switch (ToyCatalog.get(touched.kind()).rarity()) {
            case COMMON -> 1.0;
            case RARE -> 0.8;
            case LEGENDARY -> 0.6;
        };
        boolean win = FORCE_WIN >= 0 ? random.nextInt(100) < FORCE_WIN : random.nextDouble() < chance;
        if (!win) return new Outcome(false, touched, null);

        toys.remove(touched);
        Toy added = spawn(refillKind());
        toys.add(added);
        return new Outcome(true, touched, added);
    }

    public synchronized String encode() {
        return toys.stream().map(Toy::encode).collect(Collectors.joining(","));
    }

    private int refillKind() {
        int[] count = new int[ToyCatalog.size()];
        for (Toy d : toys) count[d.kind()]++;
        List<Integer> low = new ArrayList<>(), notFull = new ArrayList<>();
        for (int k = 0; k < count.length; k++) {
            if (count[k] < MIN_EACH) low.add(k);
            if (count[k] < MAX_EACH) notFull.add(k);
        }
        List<Integer> pool = !low.isEmpty() ? low : notFull;
        return pool.get(random.nextInt(pool.size()));
    }

    private Toy spawn(int kind) {
        int bestX = 0, bestDepth = 0;
        double bestGap = -1;
        for (int attempt = 0; attempt < 30; attempt++) {
            int x = CHUTE_RIGHT + 60 + random.nextInt(1000 - CHUTE_RIGHT - 110);
            int depth = random.nextInt(1001);
            double gap = Double.MAX_VALUE;
            for (Toy d : toys) {
                double dx = (d.x() - x) / 120.0, dd = (d.depth() - depth) / 380.0;
                gap = Math.min(gap, dx * dx + dd * dd);
            }
            if (gap > bestGap) {
                bestGap = gap;
                bestX = x;
                bestDepth = depth;
            }
        }
        return new Toy(nextUid++, kind, bestX, bestDepth);
    }
}
