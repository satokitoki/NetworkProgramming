package server;

import common.Message;

import java.util.List;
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

    // ----- 왁뿌 뽑기: 방 사람들이 같이 쓰는 기계 -----
    private final ClawMachine clawMachine = new ClawMachine(new java.util.Random());

    public ClawMachine getClawMachine() { return clawMachine; }

    // ----- 왁스 깨기 타자 퀴즈 -----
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

    // ----- 화살 표적 게임 -----
    private ArrowGame arrowGame;

    /** 새 화살 게임을 시작한다. 다른 게임이 진행 중이거나 인원이 모자라면 null. */
    public synchronized ArrowGame startArrowGame(String starter) {
        if (isGameRunning()) return null;
        if (members.size() < ArrowGame.MIN_PLAYERS) return null;
        List<String> players = members.stream().map(ClientHandler::getNickname).toList();
        arrowGame = new ArrowGame(this, players);
        arrowGame.start(starter);
        return arrowGame;
    }

    public synchronized ArrowGame getArrowGame() { return arrowGame; }

    /** 한 방에서는 한 번에 게임 하나만 한다. */
    public synchronized boolean isGameRunning() {
        return (typingGame != null && typingGame.isRunning())
                || (arrowGame != null && arrowGame.isRunning());
    }

    public int memberCount() { return members.size(); }

    /** 참여자 닉네임을 쉼표로 이은 문자열. 예) 민주,연홍 */
    public String memberNames() {
        return members.stream().map(ClientHandler::getNickname).sorted().collect(Collectors.joining(","));
    }
}
