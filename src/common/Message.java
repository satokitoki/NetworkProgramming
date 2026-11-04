package common;

/**
 * 서버와 클라이언트가 주고받는 한 줄짜리 메시지.
 * 형식: 종류|방이름|보낸사람|내용
 * 예)  CHAT|치이카와방|민주|안녕!
 *
 * 내용(payload)에는 '|'가 들어가도 되지만, 방이름과 보낸사람에는 '|'를 쓰면 안 된다.
 * 이 파일은 서버(백엔드)와 클라이언트(프론트엔드)가 똑같이 사용한다.
 */
public class Message {
    private final String type;
    private final String room;
    private final String sender;
    private final String payload;

    public Message(String type, String room, String sender, String payload) {
        this.type = type;
        this.room = room == null ? "" : room;
        this.sender = sender == null ? "" : sender;
        this.payload = payload == null ? "" : payload;
    }

    /** 받은 한 줄을 Message로 바꾼다. 형식이 틀리면 null을 돌려준다. */
    public static Message parse(String line) {
        if (line == null || line.isEmpty()) return null;
        String[] parts = line.split("\\|", 4); // 4칸까지만 나눠서 내용 안의 '|'는 살린다
        if (parts.length < 1 || parts[0].isEmpty()) return null;
        String type = parts[0];
        String room = parts.length > 1 ? parts[1] : "";
        String sender = parts.length > 2 ? parts[2] : "";
        String payload = parts.length > 3 ? parts[3] : "";
        return new Message(type, room, sender, payload);
    }

    /** 소켓으로 보낼 한 줄 문자열로 바꾼다. 줄바꿈은 내용에서 공백으로 바꾼다. */
    public String toLine() {
        return type + "|" + room + "|" + sender + "|" + payload.replace("\r", " ").replace("\n", " ");
    }

    public String getType() { return type; }
    public String getRoom() { return room; }
    public String getSender() { return sender; }
    public String getPayload() { return payload; }

    @Override
    public String toString() { return toLine(); }
}
