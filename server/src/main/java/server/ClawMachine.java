package server;

import common.DollCatalog;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * 인형뽑기 기계 하나 (방마다 하나, 방이 없으면 사용자마다 하나).
 * 기계 안의 인형 배치와 뽑기 판정을 서버가 가지고 있어서, 같은 방 사람들은 같은 기계를 본다.
 *
 * 좌표
 * - x: 기계 왼쪽 0 ~ 오른쪽 1000. 왼쪽 CHUTE_RIGHT까지는 배출구라 인형이 없다.
 * - depth: 뒤 0 ~ 앞 1000. 앞쪽 인형이 화면에서 더 크고 아래에 보이며, 집게는 앞쪽 인형부터 닿는다.
 *
 * 판정 (집게를 내린 x 기준)
 * 1) 집게 범위(REACH) 안의 인형 중 가장 앞쪽 인형에 닿는다. 없으면 빈손.
 * 2) 인형 중앙에 가까울수록 성공 확률이 높다 (정중앙 85% → 범위 끝 0%).
 * 3) 레어는 0.8배, 전설은 0.6배로 더 잘 미끄러진다.
 * 기계에는 6종이 2~3개씩 들어 있고, 하나가 뽑히면 개수가 모자란 종류로 다시 채운다.
 * 여러 사람이 동시에 뽑아도 play()가 synchronized라서 같은 인형을 두 명이 가져가는 일이 없다.
 */
public class ClawMachine {
    public static final int CHUTE_RIGHT = 280;
    public static final int REACH = 95;
    /** 종류마다 기계에 들어 있는 개수 (2~3개) */
    public static final int MIN_EACH = 2, MAX_EACH = 3;
    /** 테스트용: -Dclaw.win=100 이면 닿기만 하면 무조건 성공 */
    private static final int FORCE_WIN = Integer.getInteger("claw.win", -1);

    /** 기계 안 인형 하나 */
    public record Doll(int uid, int kind, int x, int depth) {
        public String encode() { return uid + ":" + kind + ":" + x + ":" + depth; }
    }

    /** 뽑기 결과. touched가 null이면 아무 인형에도 닿지 않음. */
    public record Outcome(boolean win, Doll touched, Doll added) {}

    private final Random random;
    private final List<Doll> dolls = new ArrayList<>();
    private int nextUid = 1;

    public ClawMachine(Random random) {
        this.random = random;
        // 6종을 2~3개씩 넣는다
        for (int kind = 0; kind < DollCatalog.size(); kind++) {
            int copies = MIN_EACH + random.nextInt(MAX_EACH - MIN_EACH + 1);
            for (int i = 0; i < copies; i++) dolls.add(spawn(kind));
        }
    }

    public synchronized Outcome play(int clawX) {
        Doll touched = null;
        for (Doll d : dolls) {
            if (Math.abs(d.x() - clawX) <= REACH && (touched == null || d.depth() > touched.depth())) touched = d;
        }
        if (touched == null) return new Outcome(false, null, null);

        int distance = Math.abs(touched.x() - clawX);
        double chance = distance <= 20 ? 0.85 : 0.85 * (REACH - distance) / (REACH - 20.0);
        chance *= switch (DollCatalog.get(touched.kind()).rarity()) {
            case COMMON -> 1.0;
            case RARE -> 0.8;
            case LEGENDARY -> 0.6;
        };
        boolean win = FORCE_WIN >= 0 ? random.nextInt(100) < FORCE_WIN : random.nextDouble() < chance;
        if (!win) return new Outcome(false, touched, null);

        dolls.remove(touched);
        Doll added = spawn(refillKind());
        dolls.add(added);
        return new Outcome(true, touched, added);
    }

    /** 기계 전체 상태. 예) 12:0:540:730,13:2:610:300 */
    public synchronized String encode() {
        return dolls.stream().map(Doll::encode).collect(Collectors.joining(","));
    }

    /** 뽑혀 나간 뒤 채울 종류: 2개보다 적은 종류를 먼저, 아니면 3개 미만인 종류 중 하나 */
    private int refillKind() {
        int[] count = new int[DollCatalog.size()];
        for (Doll d : dolls) count[d.kind()]++;
        List<Integer> low = new ArrayList<>(), notFull = new ArrayList<>();
        for (int k = 0; k < count.length; k++) {
            if (count[k] < MIN_EACH) low.add(k);
            if (count[k] < MAX_EACH) notFull.add(k);
        }
        List<Integer> pool = !low.isEmpty() ? low : notFull;
        return pool.get(random.nextInt(pool.size()));
    }

    /** 다른 인형과 너무 겹치지 않는 자리에 새 인형을 놓는다 */
    private Doll spawn(int kind) {
        int bestX = 0, bestDepth = 0;
        double bestGap = -1;
        for (int attempt = 0; attempt < 30; attempt++) {
            int x = CHUTE_RIGHT + 60 + random.nextInt(1000 - CHUTE_RIGHT - 110);
            int depth = random.nextInt(1001);
            double gap = Double.MAX_VALUE;
            for (Doll d : dolls) {
                double dx = (d.x() - x) / 120.0, dd = (d.depth() - depth) / 380.0;
                gap = Math.min(gap, dx * dx + dd * dd);
            }
            if (gap > bestGap) {
                bestGap = gap;
                bestX = x;
                bestDepth = depth;
            }
        }
        return new Doll(nextUid++, kind, bestX, bestDepth);
    }
}
