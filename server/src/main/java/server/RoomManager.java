package server;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class RoomManager {
    private final Map<String, Room> rooms = new ConcurrentHashMap<>();

    // 빈 방 삭제와 새 참여자 추가가 같은 임계 구역에서 처리되도록 한다.
    public synchronized Room join(String roomName, ClientHandler handler) {
        Room room = rooms.computeIfAbsent(roomName, Room::new);
        room.add(handler);
        return room;
    }

    public synchronized Room leave(String roomName, ClientHandler handler) {
        Room room = rooms.get(roomName);
        if (room == null) return null;
        room.remove(handler);
        if (room.isEmpty()) rooms.remove(roomName, room);
        return room;
    }

    public Room get(String roomName) { return rooms.get(roomName); }

    public String roomNames() {
        return rooms.keySet().stream().sorted().collect(Collectors.joining(","));
    }
}
