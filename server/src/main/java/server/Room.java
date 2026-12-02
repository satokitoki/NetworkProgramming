package server;

import common.Message;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class Room {
    private final String name;
    private final Set<ClientHandler> members = ConcurrentHashMap.newKeySet();

    public Room(String name) { this.name = name; }

    public void add(ClientHandler handler) { members.add(handler); }
    public void remove(ClientHandler handler) { members.remove(handler); }
    public boolean contains(ClientHandler handler) { return members.contains(handler); }
    public boolean isEmpty() { return members.isEmpty(); }
    public String getName() { return name; }

    public void broadcast(Message message) {
        for (ClientHandler member : members) {
            member.send(message);
        }
    }

    private final ClawMachine clawMachine = new ClawMachine(new java.util.Random());

    public ClawMachine getClawMachine() { return clawMachine; }

    private TypingGame typingGame;

    public synchronized TypingGame startTypingGame(String starter) {
        if (isGameRunning()) return null;
        if (members.size() < TypingGame.MIN_PLAYERS) return null;
        List<String> players = members.stream().map(ClientHandler::getNickname).toList();
        typingGame = new TypingGame(this, players);
        typingGame.start(starter);
        return typingGame;
    }

    public synchronized TypingGame getTypingGame() { return typingGame; }

    private ArrowGame arrowGame;

    public synchronized ArrowGame startArrowGame(String starter) {
        if (isGameRunning()) return null;
        if (members.size() < ArrowGame.MIN_PLAYERS) return null;
        List<String> players = members.stream().map(ClientHandler::getNickname).toList();
        arrowGame = new ArrowGame(this, players);
        arrowGame.start(starter);
        return arrowGame;
    }

    public synchronized ArrowGame getArrowGame() { return arrowGame; }

    public synchronized boolean isGameRunning() {
        return (typingGame != null && typingGame.isRunning())
                || (arrowGame != null && arrowGame.isRunning());
    }

    public int memberCount() { return members.size(); }

    public String memberNames() {
        return members.stream().map(ClientHandler::getNickname).sorted().collect(Collectors.joining(","));
    }
}
