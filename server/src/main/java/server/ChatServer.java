package server;

import common.Protocol;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ChatServer {
    private final RoomManager roomManager = new RoomManager();

    private final CollectionStore collections =
            new CollectionStore(java.nio.file.Path.of(System.getProperty("collection.file", "data/collections.txt")));

    private final Map<String, ClientHandler> users = new ConcurrentHashMap<>();

    public static void main(String[] args) {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Protocol.PORT;
        new ChatServer().start(port);
    }

    public void start(int port) {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            log("서버 시작. 포트 " + port + "에서 접속을 기다립니다.");
            while (true) {
                Socket socket = serverSocket.accept();
                log("새 접속: " + socket.getRemoteSocketAddress());
                ClientHandler handler = new ClientHandler(socket, this);
                new Thread(handler).start();
            }
        } catch (IOException e) {
            log("서버 오류: " + e.getMessage());
        }
    }

    public boolean registerUser(String nickname, ClientHandler handler) {
        return users.putIfAbsent(nickname, handler) == null;
    }

    public void unregisterUser(String nickname) {
        if (nickname != null) users.remove(nickname);
    }

    public RoomManager getRoomManager() { return roomManager; }
    public CollectionStore getCollections() { return collections; }

    public static void log(String text) {
        System.out.println("[서버] " + text);
    }
}
