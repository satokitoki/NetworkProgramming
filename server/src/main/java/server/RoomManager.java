package server;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** 모든 채팅방을 관리한다. 방이 없으면 만들고, 아무도 없으면 지운다. */
public class RoomManager {
    private final Map<String, Room> rooms = new ConcurrentHashMap<>();

    /** 방에 들어간다. 방이 없으면 새로 만든다. */
    public synchronized Room join(String roomName, ClientHandler handler) {
        Room room = rooms.computeIfAbsent(roomName, Room::new);
        room.add(handler);
        return room;
    }

    /** 방에서 나간다. 방이 비면 지운다. 나간 방을 돌려준다(없으면 null). */
    public synchronized Room leave(String roomName, ClientHandler handler) {
        Room room = rooms.get(roomName);
        if (room == null) return null;
        room.remove(handler);
        if (room.isEmpty()) rooms.remove(roomName, room);
        return room;
    }

    public Room get(String roomName) { return rooms.get(roomName); }

    /** 방 이름들을 쉼표로 이은 문자열. */
    public String roomNames() {
        return rooms.keySet().stream().sorted().collect(Collectors.joining(","));
    }
}
