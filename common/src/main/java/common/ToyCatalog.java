package common;

import java.util.List;

/**
 * 왁뿌 뽑기에 나오는 왁뿌 장난감 6종. 서버와 클라이언트가 같은 번호를 쓴다.
 * 왁뿌 = 왁스를 입힌 말랑한 장난감을 눌러 깨는 놀이. 장난감은 모두 이 프로젝트의 오리지널 디자인이다.
 * 번호(id)는 저장 파일과 프로토콜에 쓰이므로 순서를 바꾸지 말고 뒤에 추가한다.
 */
public final class ToyCatalog {
    private ToyCatalog() {}

    public enum Rarity {
        // 등급이 높을수록 왁스가 미끌미끌해서 집게에서 잘 미끄러진다 (서버 ClawMachine 참고)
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

    /** 받침에 맞춰 '을/를'을 붙인다. 예) 딸기 왁뿌볼을, 솜사탕 구름을 */
    public static String withObject(String word) {
        char last = word.charAt(word.length() - 1);
        boolean hasFinal = last >= 0xAC00 && last <= 0xD7A3 && (last - 0xAC00) % 28 != 0;
        return word + (hasFinal ? "을" : "를");
    }
}
