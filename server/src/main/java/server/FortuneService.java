package server;

import java.time.LocalDate;

/** 재미로 보는 오늘의 운세. 같은 사람은 같은 날 같은 운세가 나온다. */
public class FortuneService {
    private static final String[] FORTUNES = {
            "왁스가 파삭! 오늘은 막혀 있던 일이 시원하게 풀리는 날이에요.",
            "말랑말랑한 하루예요. 서두르지 말고 천천히 꾹꾹 눌러 가세요.",
            "친구와 함께하면 행운이 두 배! 채팅방에서 먼저 말을 걸어 보세요.",
            "원하던 왁뿌볼이 손에 들어오는 날이에요. 망설이지 말고 집게를 내리세요.",
            "무지개 왁뿌볼처럼 반짝이는 일이 생겨요.",
            "조금 찐득한 일이 있어도 금방 바삭하게 정리돼요. 힘내요!",
            "예상치 못한 달콤한 선물을 받을 수 있어요.",
    };

    public static String todayFortune(String nickname) {
        int index = Math.floorMod((nickname + LocalDate.now()).hashCode(), FORTUNES.length);
        return FORTUNES[index];
    }
}
