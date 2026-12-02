package common;

import java.util.regex.Pattern;

/** 서버와 클라이언트에서 함께 사용하는 입력 규칙. */
public final class InputRules {
    public static final int MAX_NICKNAME_LENGTH = 12;
    public static final int MAX_ROOM_NAME_LENGTH = 20;
    public static final int MAX_CHAT_LENGTH = 200;
    public static final int MAX_LINE_LENGTH = 2000;
    public static final String NICKNAME_ERROR = "닉네임은 한글, 영문, 숫자, _로 1~12자 입력해 주세요.";
    public static final String ROOM_NAME_ERROR = "방 이름은 한글, 영문, 숫자, _로 1~20자 입력해 주세요.";
    public static final String CHAT_ERROR = "메시지는 1~200자 입력해 주세요.";
    private static final Pattern NAME = Pattern.compile("[\\p{IsHangul}A-Za-z0-9_]+");

    private InputRules() {}

    public static boolean isValidNickname(String name) {
        return isValidName(name, MAX_NICKNAME_LENGTH);
    }

    public static boolean isValidRoomName(String name) {
        return isValidName(name, MAX_ROOM_NAME_LENGTH);
    }

    private static boolean isValidName(String name, int maximum) {
        return name != null && !name.isEmpty() && name.length() <= maximum && NAME.matcher(name).matches();
    }

    public static int chatLength(String text) {
        return text.codePointCount(0, text.length());
    }

    public static boolean isValidChat(String text) {
        return text != null && !text.isBlank() && chatLength(text) <= MAX_CHAT_LENGTH;
    }
}
