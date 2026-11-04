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

    // ----- 게임 (다음 단계에서 구현) -----
    // GAME_START, DOLL_GRAB, DOLL_UPDATE, ARROW_SHOT, ARROW_RESULT, TYPING_WORD, TYPING_ANSWER, GAME_RESULT ...
}
