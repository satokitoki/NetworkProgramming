package server;

import java.time.LocalDate;

/** 재미로 보는 오늘의 운세. 같은 사람은 같은 날 같은 운세가 나온다. */
public class FortuneService {
    private static final String[] FORTUNES = {
            "풀뽑기가 아주 잘 되는 날이에요. 작은 노력이 큰 보상으로 돌아와요.",
            "오늘은 토벌보다 휴식이 필요해요. 맛있는 걸 먹고 푹 쉬어요.",
            "친구와 함께하면 행운이 두 배! 채팅방에서 먼저 말을 걸어 보세요.",
            "원하던 인형을 손에 넣을 수 있는 날이에요. 망설이지 말고 잡으세요.",
            "시험 운이 좋아요. 자격시험에 도전해 보세요.",
            "조금 울고 싶은 일이 있어도 금방 괜찮아져요. 힘내요!",
            "예상치 못한 선물을 받을 수 있어요.",
    };

    public static String todayFortune(String nickname) {
        int index = Math.floorMod((nickname + LocalDate.now()).hashCode(), FORTUNES.length);
        return FORTUNES[index];
    }
}
