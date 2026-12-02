package server;

import common.Protocol;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 왁뿌톡(WakppuTalk) 서버의 시작점.
 * 1) 포트를 열고 기다린다.
 * 2) 클라이언트가 접속할 때마다 ClientHandler 스레드를 하나 만든다.
 * 여러 스레드가 동시에 쓰므로 공용 자료구조는 ConcurrentHashMap을 쓴다.
 */
public class ChatServer {
    private final RoomManager roomManager = new RoomManager();
    /** 도감 저장 파일. -Dcollection.file=경로 로 바꿀 수 있다. */
    private final CollectionStore collections =
            new CollectionStore(java.nio.file.Path.of(System.getProperty("collection.file", "data/collections.txt")));
    /** 로그인한 사용자: 닉네임 → 그 사용자의 핸들러 */
    private final Map<String, ClientHandler> users = new ConcurrentHashMap<>();

    public static void main(String[] args) {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Protocol.PORT;
        new ChatServer().start(port);
    }

    public void start(int port) {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            log("서버 시작. 포트 " + port + "에서 접속을 기다립니다.");
            while (true) {
                Socket socket = serverSocket.accept();          // 접속이 올 때까지 여기서 멈춘다
                log("새 접속: " + socket.getRemoteSocketAddress());
                ClientHandler handler = new ClientHandler(socket, this);
                new Thread(handler).start();                    // 사용자마다 스레드 1개
            }
        } catch (IOException e) {
            log("서버 오류: " + e.getMessage());
        }
    }

    /** 닉네임 등록. 이미 있으면 false. putIfAbsent라서 동시에 같은 닉네임이 와도 하나만 성공한다. */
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
