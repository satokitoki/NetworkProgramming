package client.ui;

import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.List;

/** 색과 글꼴을 한곳에서 관리한다. 세부 스타일은 resources/client/app.css 에 있다. */
public final class Theme {
    private Theme() {}

    public static final Color PINK = Color.web("#ff6f9f");

    /** 본문 글꼴 (Pretendard, OFL) 과 제목/버튼용 동글동글한 글꼴 (Jua, OFL). resources/client/fonts 에 들어 있다. */
    public static final String BODY = "Pretendard", DISPLAY = "Jua";

    private static String family;

    /** 앱 시작 때 한 번: 함께 넣어 둔 글꼴을 등록한다. 실패하면 설치된 한글 글꼴을 쓴다. */
    public static void loadFonts() {
        for (String f : List.of("Pretendard-Regular", "Pretendard-Bold", "Jua-Regular")) {
            try (java.io.InputStream in = Theme.class.getResourceAsStream("/client/fonts/" + f + ".ttf")) {
                if (in != null) Font.loadFont(in, 14);
            } catch (java.io.IOException ignored) {}
        }
    }

    /** 본문 글꼴 이름 */
    public static String fontFamily() {
        if (family == null) {
            List<String> installed = Font.getFamilies();
            family = List.of(BODY, "Malgun Gothic", "Apple SD Gothic Neo", "Noto Sans CJK KR")
                    .stream().filter(installed::contains).findFirst().orElse(Font.getDefault().getFamily());
        }
        return family;
    }

    /** 제목, 큰 버튼, 숫자에 쓰는 글꼴 */
    public static Font display(double size) {
        return Font.getFamilies().contains(DISPLAY) ? Font.font(DISPLAY, size)
                : Font.font(fontFamily(), javafx.scene.text.FontWeight.BOLD, size);
    }

    /** 닉네임마다 정해진 프로필 색 */
    public static Color avatarColor(String name) {
        Color[] palette = {Color.web("#ff8fb1"), Color.web("#8ec5ff"), Color.web("#ffd27a"), Color.web("#9be3b5"),
                Color.web("#c6a6ff"), Color.web("#ffab85"), Color.web("#7fd6d6")};
        return palette[Math.floorMod(name.hashCode(), palette.length)];
    }
}
