package common;

import java.util.List;

public final class ToyCatalog {
    private ToyCatalog() {}

    public enum Rarity {

        COMMON("일반"), RARE("레어"), LEGENDARY("전설");

        public final String label;

        Rarity(String label) { this.label = label; }
    }

    public record Toy(int id, String name, Rarity rarity) {}

    public static final List<Toy> ALL = List.of(
            new Toy(0, "딸기 왁뿌볼", Rarity.COMMON),
            new Toy(1, "민트초코 왁뿌볼", Rarity.COMMON),
            new Toy(2, "버터 말랑이", Rarity.COMMON),
            new Toy(3, "라벤더 젤리볼", Rarity.RARE),
            new Toy(4, "솜사탕 구름", Rarity.RARE),
            new Toy(5, "무지개 왁뿌볼", Rarity.LEGENDARY)
    );

    public static int size() { return ALL.size(); }

    public static boolean isValid(int id) { return id >= 0 && id < ALL.size(); }

    public static Toy get(int id) { return ALL.get(id); }

    public static String withObject(String word) {
        char last = word.charAt(word.length() - 1);
        boolean hasFinal = last >= 0xAC00 && last <= 0xD7A3 && (last - 0xAC00) % 28 != 0;
        return word + (hasFinal ? "을" : "를");
    }
}
