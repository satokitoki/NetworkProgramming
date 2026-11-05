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
    /** C→S→방  EMOJI|방이름|닉네임|이모티콘번호 */
    public static final String EMOJI = "EMOJI";
    /** S→방  SYSTEM|방이름||안내문 (입장·퇴장 알림 등) */
    public static final String SYSTEM = "SYSTEM";

    // ----- 부가 기능 -----
    /** C→S  FORTUNE|방이름||   /  S→방  FORTUNE|방이름|닉네임|운세 내용 */
    public static final String FORTUNE = "FORTUNE";

    // ----- 오류 -----
    /** S→C  ERROR|||이유 */
    public static final String ERROR = "ERROR";

    // ----- 게임: 치이카와 인형 쟁탈전 -----
    /** C→S  DOLL_START|방이름||   /  S→방  DOLL_START|방이름|시작한사람|0:치이카와,1:우사기,...(진열장) */
    public static final String DOLL_START = "DOLL_START";
    /** C→S  DOLL_GRAB|방이름||인형번호 */
    public static final String DOLL_GRAB = "DOLL_GRAB";
    /** S→방  DOLL_UPDATE|방이름|가져간사람|인형번호  (이걸 받았을 때 화면에서 인형을 그 사람 바구니로 옮긴다) */
    public static final String DOLL_UPDATE = "DOLL_UPDATE";
    /** S→C  DOLL_FAIL|방이름||인형번호  (한발 늦음 등 실패. 인형을 진열장 원래 자리로 되돌린다) */
    public static final String DOLL_FAIL = "DOLL_FAIL";
    /** S→방  DOLL_END|방이름|우승자(공동이면 쉼표)|민주:7,연홍:5 */
    public static final String DOLL_END = "DOLL_END";

    // ----- 게임: 풀뽑기 타자 퀴즈 -----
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

    // ----- 게임 (다음 단계에서 구현) -----
    // ARROW_...
}
