package server;

import common.Message;

import java.util.List;
import java.util.Random;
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

    // ----- 인형 쟁탈전 -----
    private DollGame dollGame;   // 진행 중인 게임 (없으면 null)

    /**
     * 새 게임을 시작한다. 이미 진행 중이거나 인원이 모자라면 null.
     * synchronized: 두 사람이 동시에 시작을 눌러도 게임은 하나만 만들어진다.
     */
    public synchronized DollGame startDollGame() {
        if (isGameRunning()) return null;
        if (members.size() < DollGame.MIN_PLAYERS) return null;
        List<String> players = members.stream().map(ClientHandler::getNickname).toList();
        dollGame = new DollGame(players, new Random());
        return dollGame;
    }

    public synchronized DollGame getDollGame() { return dollGame; }

    // ----- 풀뽑기 타자 퀴즈 -----
    private TypingGame typingGame;

    /** 새 타자 퀴즈를 시작한다. 다른 게임이 진행 중이거나 인원이 모자라면 null. */
    public synchronized TypingGame startTypingGame(String starter) {
        if (isGameRunning()) return null;
        if (members.size() < TypingGame.MIN_PLAYERS) return null;
        List<String> players = members.stream().map(ClientHandler::getNickname).toList();
        typingGame = new TypingGame(this, players);
        typingGame.start(starter);
        return typingGame;
    }

    public synchronized TypingGame getTypingGame() { return typingGame; }

    /** 한 방에서는 한 번에 게임 하나만 한다. */
    public synchronized boolean isGameRunning() {
        return (dollGame != null && !dollGame.isFinished())
                || (typingGame != null && typingGame.isRunning());
    }

    public int memberCount() { return members.size(); }

    /** 참여자 닉네임을 쉼표로 이은 문자열. 예) 민주,연홍 */
    public String memberNames() {
        return members.stream().map(ClientHandler::getNickname).sorted().collect(Collectors.joining(","));
    }
}
