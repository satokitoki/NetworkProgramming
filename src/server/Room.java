package server;

import common.Message;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** 채팅방 하나. 참여자 목록을 가지고, 방 안의 모두에게 메시지를 보낸다(브로드캐스트). */
public class Room {
    private final String name;
    private final Set<ClientHandler> members = ConcurrentHashMap.newKeySet();

    public Room(String name) { this.name = name; }

    public void add(ClientHandler handler) { members.add(handler); }
    public void remove(ClientHandler handler) { members.remove(handler); }
    public boolean contains(ClientHandler handler) { return members.contains(handler); }
    public boolean isEmpty() { return members.isEmpty(); }
    public String getName() { return name; }

    /** 방 안의 모든 참여자에게 보낸다. */
    public void broadcast(Message message) {
        for (ClientHandler member : members) {
            member.send(message);
        }
    }

    /** 참여자 닉네임을 쉼표로 이은 문자열. 예) 민주,연홍 */
    public String memberNames() {
        return members.stream().map(ClientHandler::getNickname).sorted().collect(Collectors.joining(","));
    }
}
