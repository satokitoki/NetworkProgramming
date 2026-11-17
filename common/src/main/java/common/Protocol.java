package common;

/**
 * 메시지 종류 이름을 한곳에 모아 둔 클래스.
 * 문자열을 직접 쓰지 말고 Protocol.CHAT 처럼 이 상수를 쓰면 오타가 줄어든다.
 * 새 기능(게임 등)을 만들면 여기에 종류를 추가하고, 프론트엔드와 공유한다.
 */
public final class Protocol {
    private Protocol() {}

    public static final int PORT = 5000;

    // ----- 접속 -----
    /** C→S  LOGIN||닉네임|  */
    public static final String LOGIN = "LOGIN";
    /** S→C  LOGIN_OK||닉네임|  */
    public static final String LOGIN_OK = "LOGIN_OK";
    /** S→C  LOGIN_FAIL|||이유  */
    public static final String LOGIN_FAIL = "LOGIN_FAIL";

    // ----- 채팅방 -----
    /** C→S  ROOM_LIST|||   /  S→C  ROOM_LIST|||방1,방2,방3 */
    public static final String ROOM_LIST = "ROOM_LIST";
    /** C→S  ROOM_JOIN|방이름||  (방이 없으면 새로 만든다) */
    public static final String ROOM_JOIN = "ROOM_JOIN";
    /** C→S  ROOM_EXIT|방이름||  */
    public static final String ROOM_EXIT = "ROOM_EXIT";
    /** S→C  USER_LIST|방이름||닉1,닉2  (방 참여자 목록) */
    public static final String USER_LIST = "USER_LIST";

    // ----- 대화 -----
    /** C→S→방  CHAT|방이름|닉네임|내용 */
    public static final String CHAT = "CHAT";
    /** C→S→방  EMOJI|방이름|닉네임|왁뿌볼번호  (내 도감에 있는 왁뿌볼만 이모티콘으로 보낼 수 있다) */
    public static final String EMOJI = "EMOJI";
    /** S→방  SYSTEM|방이름||안내문 (입장·퇴장 알림 등) */
    public static final String SYSTEM = "SYSTEM";

    // ----- 부가 기능 -----
    /** C→S  FORTUNE|방이름||   /  S→방  FORTUNE|방이름|닉네임|운세 내용 */
    public static final String FORTUNE = "FORTUNE";

    // ----- 오류 -----
    /** S→C  ERROR|||이유 */
    public static final String ERROR = "ERROR";

    // ----- 게임: 왁뿌 뽑기 (집게) -----
    // 기계 안 왁뿌볼 배치와 성공 여부는 서버가 정한다. 같은 방 사람들은 기계 하나를 같이 쓴다.
    // 방이름이 비어 있으면 나 혼자 쓰는 기계다.
    // 좌표: x는 기계 왼쪽 0 ~ 오른쪽 1000, 깊이는 뒤 0 ~ 앞 1000. 왁뿌볼 = 번호:왁뿌볼종류:x:깊이
    /** C→S  MACHINE|방이름||   /  S→C  MACHINE|방이름||12:0:540:730,13:2:610:300,...  (기계 전체 상태) */
    public static final String MACHINE = "MACHINE";
    /** S→방  MACHINE_UPDATE|방이름|뽑은사람|빠진번호;새왁뿌볼   예) 12;17:1:610:300  (누가 뽑아서 왁뿌볼이 바뀜) */
    public static final String MACHINE_UPDATE = "MACHINE_UPDATE";
    /** C→S  CLAW_PLAY|방이름||집게x   (집게를 내린 위치) */
    public static final String CLAW_PLAY = "CLAW_PLAY";
    /** S→C  CLAW_RESULT|방이름|닉네임|WIN:왁뿌볼번호:종류:NEW  또는  WIN:왁뿌볼번호:종류:DUP  또는  MISS:왁뿌볼번호 (못 닿았으면 -1) */
    public static final String CLAW_RESULT = "CLAW_RESULT";
    /** S→방  CLAW_NEWS|방이름|닉네임|종류   (같은 방 사람이 왁뿌볼을 뽑았다는 소식) */
    public static final String CLAW_NEWS = "CLAW_NEWS";
    /** C→S  COLLECTION|||   /  S→C  COLLECTION||닉네임|뽑기횟수:성공횟수:종류x개수,...  (예: 3:2:0x1,4x1) */
    public static final String COLLECTION = "COLLECTION";

    // ----- 게임: 왁스 깨기 타자 퀴즈 -----
    /** C→S  TYPING_START|방이름||   /  S→방  TYPING_START|방이름|시작한사람|제한시간초,단어수명초 (예: 60,8) */
    public static final String TYPING_START = "TYPING_START";
    /** S→방  TYPING_WORD|방이름||번호:단어   (새 풀이 자랐다. 화면에 띄우고 수명 동안 떨어지거나 자라게 그린다) */
    public static final String TYPING_WORD = "TYPING_WORD";
    /** C→S  TYPING_ANSWER|방이름||입력한단어 */
    public static final String TYPING_ANSWER = "TYPING_ANSWER";
    /** S→방  TYPING_HIT|방이름|뽑은사람|번호:단어   (그 단어를 화면에서 지운다) */
    public static final String TYPING_HIT = "TYPING_HIT";
    /** S→C  TYPING_WRONG|방이름||입력한단어   (오타이거나 이미 뽑힌 단어) */
    public static final String TYPING_WRONG = "TYPING_WRONG";
    /** S→방  TYPING_MISS|방이름||번호:단어   (아무도 못 뽑아서 시듦. 화면에서 지운다) */
    public static final String TYPING_MISS = "TYPING_MISS";
    /** S→방  TYPING_END|방이름|우승자(공동이면 쉼표)|민주:7,연홍:5 */
    public static final String TYPING_END = "TYPING_END";

    // ----- 게임: 화살 튕겨 표적 맞히기 -----
    // 화살 궤적은 common/ArrowPhysics로 서버와 클라이언트가 똑같이 계산한다. 점수는 서버가 판정한다.
    /** C→S  ARROW_START|방이름||   /  S→방  ARROW_START|방이름|시작한사람|제한시간초;장애물들;표적들
     *  장애물 = x:y:너비:높이 (쉼표로 구분), 표적 = 번호:x:y:반지름 (쉼표로 구분) */
    public static final String ARROW_START = "ARROW_START";
    /** C→S  ARROW_SHOOT|방이름||각도x10   (예: 900 = 90도, 바로 위) */
    public static final String ARROW_SHOOT = "ARROW_SHOOT";
    /** S→방  ARROW_SHOT|방이름|쏜사람|각도x10:맞힌표적번호:점수   (못 맞히면 표적번호 -1, 점수 0) */
    public static final String ARROW_SHOT = "ARROW_SHOT";
    /** S→방  ARROW_TARGET|방이름||번호:x:y:반지름   (맞힌 표적 대신 새 표적이 나타남) */
    public static final String ARROW_TARGET = "ARROW_TARGET";
    /** S→방  ARROW_END|방이름|우승자(공동이면 쉼표)|민주:7,연홍:5 */
    public static final String ARROW_END = "ARROW_END";
}
