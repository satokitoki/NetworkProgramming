package common;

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

    public static Message parse(String line) {
        if (line == null || line.isEmpty()) return null;
        String[] parts = line.split("\\|", 4);
        if (parts.length < 1 || parts[0].isEmpty()) return null;
        String type = parts[0];
        String room = parts.length > 1 ? parts[1] : "";
        String sender = parts.length > 2 ? parts[2] : "";
        String payload = parts.length > 3 ? parts[3] : "";
        return new Message(type, room, sender, payload);
    }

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
