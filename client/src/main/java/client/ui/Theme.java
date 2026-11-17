package client.ui;

import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.List;

/** 색과 글꼴을 한곳에서 관리한다. 세부 스타일은 resources/client/app.css 에 있다. */
public final class Theme {
    private Theme() {}

    public static final Color PINK = Color.web("#ff6f9f");

    private static String family;

    /** 설치된 한글 글꼴 중 첫 번째 (Windows: 맑은 고딕, macOS: Apple SD 산돌고딕) */
    public static String fontFamily() {
        if (family == null) {
            List<String> installed = Font.getFamilies();
            family = List.of("Malgun Gothic", "맑은 고딕", "Apple SD Gothic Neo", "Noto Sans CJK KR", "NanumGothic", "Noto Sans KR")
                    .stream().filter(installed::contains).findFirst().orElse(Font.getDefault().getFamily());
        }
        return family;
    }

    /** 닉네임마다 정해진 프로필 색 */
    public static Color avatarColor(String name) {
        Color[] palette = {Color.web("#ff8fb1"), Color.web("#8ec5ff"), Color.web("#ffd27a"), Color.web("#9be3b5"),
                Color.web("#c6a6ff"), Color.web("#ffab85"), Color.web("#7fd6d6")};
        return palette[Math.floorMod(name.hashCode(), palette.length)];
    }
}
