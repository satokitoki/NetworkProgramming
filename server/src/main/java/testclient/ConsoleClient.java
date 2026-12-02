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

public class ConsoleClient {

    private static volatile boolean typingMode = false;

    private static Socket connectWithRetry(String host) throws IOException {
        for (int i = 0; i < 10; i++) {
            try {
                return new Socket(host, Protocol.PORT);
            } catch (IOException e) {
                try { Thread.sleep(500); } catch (InterruptedException ignored) {}
            }
        }
        return new Socket(host, Protocol.PORT);
    }

    public static void main(String[] args) throws IOException {
        String host = args.length > 0 ? args[0] : "localhost";

        String inputEncoding = System.getProperty("stdin.encoding", System.getProperty("native.encoding", "UTF-8"));
        BufferedReader keyboard = new BufferedReader(new InputStreamReader(System.in, java.nio.charset.Charset.forName(inputEncoding)));

        try (Socket socket = connectWithRetry(host)) {
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            Thread receiver = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        System.out.println("  << " + line);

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
