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
 * 화면(JavaFX) 없이 서버를 테스트하는 콘솔 클라이언트. 백엔드 개발용.
 * 실행 후 명령어:
 *   /join 방이름   방에 들어가기 (없으면 만들어짐)
 *   /exit          지금 방에서 나가기
 *   /rooms         방 목록 보기
 *   /emoji 번호    왁뿌 이모티콘 보내기 (도감에 있는 왁뿌볼 번호만)
 *   /fortune       오늘의 운세
 *   /machine       왁뿌 뽑기 기계 상태 보기 (지금 방의 공용 기계, 방이 없으면 나만의 기계)
 *   /claw 위치     집게를 위치(0~1000)에 내리기 (예: /claw 540)
 *   /dex           내 왁뿌볼 도감 보기
 *   /arrow         화살 표적 게임 시작
 *   /shoot 각도    화살 쏘기 (예: /shoot 75 → 75도, 90이 바로 위)
 *   /typing        왁스 깨기 타자 퀴즈 시작 (진행 중에는 입력한 글자가 정답으로 전송됨)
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
        // 키보드 입력은 운영체제 기본 인코딩으로 읽는다 (Windows 한국어: MS949)
        String inputEncoding = System.getProperty("stdin.encoding", System.getProperty("native.encoding", "UTF-8"));
        BufferedReader keyboard = new BufferedReader(new InputStreamReader(System.in, java.nio.charset.Charset.forName(inputEncoding)));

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
                } else if (input.equals("/machine")) {
                    out.println(new Message(Protocol.MACHINE, currentRoom, "", "").toLine());
                } else if (input.startsWith("/claw ")) {
                    out.println(new Message(Protocol.CLAW_PLAY, currentRoom, "", input.substring(6).trim()).toLine());
                } else if (input.equals("/dex")) {
                    out.println(new Message(Protocol.COLLECTION, "", "", "").toLine());
                } else if (input.equals("/arrow")) {
                    out.println(new Message(Protocol.ARROW_START, currentRoom, "", "").toLine());
                } else if (input.startsWith("/shoot ")) {
                    int angle10 = (int) Math.round(Double.parseDouble(input.substring(7).trim()) * 10);
                    out.println(new Message(Protocol.ARROW_SHOOT, currentRoom, "", String.valueOf(angle10)).toLine());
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
