package testclient;

import common.Message;
import common.Protocol;
import server.ChatServer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * 서버를 임시 포트에 띄우고, 가짜 사용자 2명으로 주요 흐름을 확인한다.
 * 실행: gradlew :server:smokeTest   (실패하면 종료 코드 1)
 */
public class SmokeTest {

    /** 테스트용 사용자 한 명. 받은 메시지를 큐에 쌓는다. */
    static class Bot implements AutoCloseable {
        final Socket socket;
        final PrintWriter out;
        final BlockingQueue<Message> inbox = new LinkedBlockingQueue<>();

        Bot(int port) throws IOException {
            socket = new Socket("localhost", port);
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            Thread t = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        Message m = Message.parse(line);
                        if (m != null) inbox.add(m);
                    }
                } catch (IOException ignored) {}
            });
            t.setDaemon(true);
            t.start();
        }

        void send(String type, String room, String sender, String payload) {
            out.println(new Message(type, room, sender, payload).toLine());
        }

        /** 원하는 종류의 메시지가 올 때까지 기다린다 (다른 메시지는 건너뜀). */
        Message expect(String type) throws InterruptedException {
            long deadline = System.currentTimeMillis() + 3000;
            while (System.currentTimeMillis() < deadline) {
                Message m = inbox.poll(100, TimeUnit.MILLISECONDS);
                if (m != null && m.getType().equals(type)) return m;
            }
            throw new AssertionError(type + " 메시지를 받지 못했습니다.");
        }

        @Override
        public void close() throws IOException { socket.close(); }
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("실패: " + what);
        System.out.println("  OK  " + what);
    }

    public static void main(String[] args) throws Exception {
        Path dataFile = Files.createTempFile("collections", ".txt");
        Files.delete(dataFile);
        System.setProperty("collection.file", dataFile.toString());
        System.setProperty("claw.win", "100");      // 항상 성공하게 해서 결과를 확인한다
        System.setProperty("claw.cooldown", "0");

        int port;
        try (ServerSocket probe = new ServerSocket(0)) { port = probe.getLocalPort(); }
        int serverPort = port;
        Thread serverThread = new Thread(() -> new ChatServer().start(serverPort));
        serverThread.setDaemon(true);
        serverThread.start();
        Thread.sleep(300);

        try (Bot a = new Bot(port); Bot b = new Bot(port)) {
            a.send(Protocol.LOGIN, "", "민주", "");
            check(a.expect(Protocol.LOGIN_OK).getSender().equals("민주"), "로그인");
            check(a.expect(Protocol.COLLECTION).getPayload().equals("0:0:"), "로그인 직후 빈 도감 수신");

            b.send(Protocol.LOGIN, "", "민주", "");
            check(b.expect(Protocol.LOGIN_FAIL) != null, "중복 닉네임 거부");
            b.send(Protocol.LOGIN, "", "연홍", "");
            b.expect(Protocol.LOGIN_OK);

            a.send(Protocol.ROOM_JOIN, "치이카와방", "", "");
            b.send(Protocol.ROOM_JOIN, "치이카와방", "", "");
            Message users = a.expect(Protocol.USER_LIST);
            while (!users.getPayload().contains("연홍")) users = a.expect(Protocol.USER_LIST);
            check(users.getPayload().equals("민주,연홍"), "방 참여자 목록");

            a.send(Protocol.CHAT, "치이카와방", "가짜이름", "안녕 | 반가워");
            Message chat = b.expect(Protocol.CHAT);
            check(chat.getSender().equals("민주") && chat.getPayload().equals("안녕 | 반가워"), "채팅 중계 (보낸사람은 서버가 채움)");

            b.send(Protocol.EMOJI, "치이카와방", "", "0");
            check(b.expect(Protocol.ERROR).getPayload().contains("뽑지 않은"), "도감에 없는 인형 이모티콘 거부");

            a.send(Protocol.MACHINE, "치이카와방", "", "");
            String[] dolls = a.expect(Protocol.MACHINE).getPayload().split(",");
            int[] perKind = new int[common.DollCatalog.size()];
            for (String d : dolls) perKind[Integer.parseInt(d.split(":")[1])]++;
            check(java.util.Arrays.stream(perKind).allMatch(c -> c >= 2 && c <= 3), "기계 안에 6종이 2~3개씩 (" + dolls.length + "개)");

            a.send(Protocol.CLAW_PLAY, "치이카와방", "", "0");
            check(a.expect(Protocol.CLAW_RESULT).getPayload().equals("MISS:-1"), "배출구 위에서 내리면 빈손");

            String[] first = dolls[0].split(":");
            a.send(Protocol.CLAW_PLAY, "치이카와방", "", first[2]);
            Message result = a.expect(Protocol.CLAW_RESULT);
            check(result.getPayload().matches("WIN:\\d+:\\d+:NEW"), "인형 위에서 내리면 성공: " + result.getPayload());
            int dollId = Integer.parseInt(result.getPayload().split(":")[2]);
            Message dex = a.expect(Protocol.COLLECTION);
            while (!dex.getPayload().startsWith("2:")) dex = a.expect(Protocol.COLLECTION);
            check(dex.getPayload().equals("2:1:" + dollId + "x1"), "도감 갱신 " + dex.getPayload());
            String takenUid = result.getPayload().split(":")[1];
            check(b.expect(Protocol.MACHINE_UPDATE).getPayload().startsWith(takenUid + ";"), "같은 방 기계에서 인형이 빠지고 새 인형 채움");
            check(b.expect(Protocol.CLAW_NEWS).getPayload().equals(String.valueOf(dollId)), "같은 방에 획득 소식");

            a.send(Protocol.EMOJI, "치이카와방", "", String.valueOf(dollId));
            check(b.expect(Protocol.EMOJI).getPayload().equals(String.valueOf(dollId)), "뽑은 인형 이모티콘 전송");

            // 화살 게임: 서버 판정이 공용 궤적 계산과 일치하는지
            a.send(Protocol.ARROW_START, "치이카와방", "", "");
            String[] layout = b.expect(Protocol.ARROW_START).getPayload().split(";");
            java.util.List<common.ArrowPhysics.Box> boxes = java.util.Arrays.stream(layout[1].split(",")).map(common.ArrowPhysics.Box::decode).toList();
            java.util.List<common.ArrowPhysics.Target> targets = java.util.Arrays.stream(layout[2].split(",")).map(common.ArrowPhysics.Target::decode).toList();
            check(targets.size() == 3, "화살 게임 시작: 표적 3개, 장애물 " + boxes.size() + "개");
            int hitAngle = -1;
            for (int ang = 80; ang <= 1720 && hitAngle < 0; ang++) {
                if (common.ArrowPhysics.trace(ang / 10.0, boxes, targets).hit() != null) hitAngle = ang;
            }
            check(hitAngle > 0, "맞는 각도 찾기: " + hitAngle / 10.0 + "도");
            common.ArrowPhysics.Shot expected = common.ArrowPhysics.trace(hitAngle / 10.0, boxes, targets);
            a.send(Protocol.ARROW_SHOOT, "치이카와방", "", String.valueOf(hitAngle));
            Message shot = b.expect(Protocol.ARROW_SHOT);
            check(shot.getSender().equals("민주") && shot.getPayload().equals(hitAngle + ":" + expected.hit().id() + ":" + expected.score()),
                    "서버 판정 = 클라이언트 계산 (" + shot.getPayload() + ")");
            check(b.expect(Protocol.ARROW_TARGET) != null, "맞힌 표적 대신 새 표적");
            b.send(Protocol.TYPING_START, "치이카와방", "", "");
            check(b.expect(Protocol.ERROR).getPayload().contains("진행 중"), "게임 중에는 다른 게임 시작 불가");

            check(Files.readString(dataFile, StandardCharsets.UTF_8).contains("민주=2:1:" + dollId + "x1"), "도감 파일 저장");
        }
        System.out.println("모든 점검 통과");
        System.exit(0);
    }
}
