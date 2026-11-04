package testclient;

import common.Message;
import common.Protocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * 화면(Swing) 없이 서버를 테스트하는 콘솔 클라이언트. 백엔드 개발용.
 * 실행 후 명령어:
 *   /join 방이름   방에 들어가기 (없으면 만들어짐)
 *   /exit          지금 방에서 나가기
 *   /rooms         방 목록 보기
 *   /emoji 번호    이모티콘 보내기
 *   /fortune       오늘의 운세
 *   /doll          인형 쟁탈전 시작
 *   /grab 번호     인형 잡기 (예: /grab 3)
 *   /raw 한줄      프로토콜 문자열을 그대로 보내기 (예: /raw CHAT|방|x|hi)
 *   /quit          종료
 *   그 외 입력      지금 방에 채팅 보내기
 */
public class ConsoleClient {
    public static void main(String[] args) throws IOException {
        String host = args.length > 0 ? args[0] : "localhost";
        BufferedReader keyboard = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

        try (Socket socket = new Socket(host, Protocol.PORT)) {
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            // 서버에서 오는 메시지를 따로 받는 스레드 (안 그러면 키보드 입력을 기다리는 동안 못 받는다)
            Thread receiver = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) System.out.println("  << " + line);
                } catch (IOException ignored) {}
                System.out.println("  (서버 연결 종료)");
            });
            receiver.setDaemon(true);
            receiver.start();

            System.out.print("닉네임: ");
            String nickname = keyboard.readLine();
            out.println(new Message(Protocol.LOGIN, "", nickname, "").toLine());

            String currentRoom = "";
            String input;
            while ((input = keyboard.readLine()) != null) {
                if (input.equals("/quit")) break;
                else if (input.startsWith("/join ")) {
                    currentRoom = input.substring(6).trim();
                    out.println(new Message(Protocol.ROOM_JOIN, currentRoom, "", "").toLine());
                } else if (input.equals("/exit")) {
                    out.println(new Message(Protocol.ROOM_EXIT, currentRoom, "", "").toLine());
                    currentRoom = "";
                } else if (input.equals("/rooms")) {
                    out.println(new Message(Protocol.ROOM_LIST, "", "", "").toLine());
                } else if (input.startsWith("/emoji ")) {
                    out.println(new Message(Protocol.EMOJI, currentRoom, "", input.substring(7).trim()).toLine());
                } else if (input.equals("/fortune")) {
                    out.println(new Message(Protocol.FORTUNE, currentRoom, "", "").toLine());
                } else if (input.equals("/doll")) {
                    out.println(new Message(Protocol.DOLL_START, currentRoom, "", "").toLine());
                } else if (input.startsWith("/grab ")) {
                    out.println(new Message(Protocol.DOLL_GRAB, currentRoom, "", input.substring(6).trim()).toLine());
                } else if (input.startsWith("/raw ")) {
                    out.println(input.substring(5));
                } else if (!input.isBlank()) {
                    out.println(new Message(Protocol.CHAT, currentRoom, "", input).toLine());
                }
            }
        }
    }
}
