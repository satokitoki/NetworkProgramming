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
 *   /typing        풀뽑기 타자 퀴즈 시작 (진행 중에는 입력한 글자가 정답으로 전송됨)
 *   /raw 한줄      프로토콜 문자열을 그대로 보내기 (예: /raw CHAT|방|x|hi)
 *   /quit          종료
 *   그 외 입력      지금 방에 채팅 보내기
 */
public class ConsoleClient {
    /** 타자 퀴즈 진행 중이면 true. 받는 스레드가 바꾸고 입력 스레드가 읽으므로 volatile. */
    private static volatile boolean typingMode = false;

    /** 서버가 아직 안 떴으면 0.5초 간격으로 10번까지 다시 시도한다. */
    private static Socket connectWithRetry(String host) throws IOException {
        for (int i = 0; i < 10; i++) {
            try {
                return new Socket(host, Protocol.PORT);
            } catch (IOException e) {
                try { Thread.sleep(500); } catch (InterruptedException ignored) {}
            }
        }
        return new Socket(host, Protocol.PORT); // 마지막 시도 (실패하면 오류 표시)
    }

    public static void main(String[] args) throws IOException {
        String host = args.length > 0 ? args[0] : "localhost";
        BufferedReader keyboard = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

        try (Socket socket = connectWithRetry(host)) {
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            // 서버에서 오는 메시지를 따로 받는 스레드 (안 그러면 키보드 입력을 기다리는 동안 못 받는다)
            Thread receiver = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        System.out.println("  << " + line);
                        // 타자 퀴즈 중에는 그냥 입력한 글자를 정답으로 보내도록 모드를 바꾼다
                        if (line.startsWith(Protocol.TYPING_START + "|")) {
                            typingMode = true;
                            System.out.println("  ** 타자 퀴즈 모드: 떠 있는 단어를 그대로 입력하세요 **");
                        } else if (line.startsWith(Protocol.TYPING_END + "|")) {
                            typingMode = false;
                            System.out.println("  ** 타자 퀴즈 끝: 다시 채팅 모드 **");
                        }
                    }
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
                } else if (input.equals("/typing")) {
                    out.println(new Message(Protocol.TYPING_START, currentRoom, "", "").toLine());
                } else if (input.startsWith("/raw ")) {
                    out.println(input.substring(5));
                } else if (typingMode && !input.isBlank()) {
                    out.println(new Message(Protocol.TYPING_ANSWER, currentRoom, "", input.trim()).toLine());
                } else if (!input.isBlank()) {
                    out.println(new Message(Protocol.CHAT, currentRoom, "", input).toLine());
                }
            }
        }
    }
}
