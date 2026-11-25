package client.net;

import common.Message;
import javafx.application.Platform;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/**
 * 서버와의 소켓 연결 하나.
 * - 받는 일은 별도 스레드가 한다 (화면이 멈추지 않도록).
 * - 받은 메시지는 Platform.runLater로 JavaFX 화면 스레드에 넘긴다.
 *   (JavaFX 화면은 반드시 화면 스레드에서만 바꿔야 한다)
 */
public class Connection {
    private final Socket socket = new Socket();
    private PrintWriter out;
    private volatile boolean closing;

    /** 연결한다. 시간이 걸릴 수 있으므로 화면 스레드가 아닌 곳에서 부른다. */
    public void connect(String host, int port, Consumer<Message> onMessage, Runnable onClosed) throws IOException {
        socket.connect(new InetSocketAddress(host, port), 4000);
        out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

        Thread reader = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    Message msg = Message.parse(line);
                    if (msg != null) Platform.runLater(() -> onMessage.accept(msg));
                }
            } catch (IOException ignored) {
                // 연결이 끊기면 아래에서 알린다
            }
            if (!closing) Platform.runLater(onClosed);
        }, "server-reader");
        reader.setDaemon(true);
        reader.start();
    }

    /** 한 줄 보낸다. PrintWriter는 짧은 한 줄 쓰기라 화면 스레드에서 불러도 괜찮다. */
    public synchronized void send(Message message) {
        if (out != null) out.println(message.toLine());
    }

    public void close() {
        closing = true;
        try { socket.close(); } catch (IOException ignored) {}
    }
}
