package common;

import java.util.List;

/**
 * 인형뽑기에 나오는 치이카와 인형. 서버와 클라이언트가 같은 번호를 쓴다.
 * 번호(id)는 저장 파일과 프로토콜에 쓰이므로 순서를 바꾸지 말고 뒤에 추가한다.
 */
public final class DollCatalog {
    private DollCatalog() {}

    public enum Rarity {
        // 등급이 높을수록 집게에서 잘 미끄러진다 (서버 ClawMachine 참고)
        COMMON("일반"), RARE("레어"), LEGENDARY("전설");

        public final String label;

        Rarity(String label) { this.label = label; }
    }

    public record Doll(int id, String name, Rarity rarity) {}

    public static final List<Doll> ALL = List.of(
            new Doll(0, "치이카와", Rarity.COMMON),
            new Doll(1, "하치와레", Rarity.COMMON),
            new Doll(2, "우사기", Rarity.COMMON),
            new Doll(3, "쿠리만쥬", Rarity.RARE),
            new Doll(4, "모몽가", Rarity.RARE),
            new Doll(5, "랏코", Rarity.LEGENDARY)
    );

    public static int size() { return ALL.size(); }

    public static boolean isValid(int id) { return id >= 0 && id < ALL.size(); }

    public static Doll get(int id) { return ALL.get(id); }
}
