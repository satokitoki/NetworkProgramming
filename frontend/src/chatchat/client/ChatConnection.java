package chatchat.client;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** UTF-8 한 줄 메시지용 통신 계층. 콜백은 작업 스레드에서 호출됩니다. */
public final class ChatConnection implements AutoCloseable {
    public interface Listener {
        void connected(ChatConnection source);
        void received(ChatConnection source, String message);
        void disconnected(ChatConnection source, String reason);
    }
    private final Listener listener;
    private final Socket socket = new Socket();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final ExecutorService outgoing = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "chatchat-send");
        thread.setDaemon(true);
        return thread;
    });
    private BufferedWriter writer;

    public ChatConnection(Listener listener) { this.listener = listener; }

    public void connect(String host, int port) {
        enqueue(() -> {
            try {
                socket.connect(new InetSocketAddress(host, port), 4000);
                writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                if (closed.get()) { return; }
                listener.connected(this);
                Thread receiver = new Thread(this::readMessages, "chatchat-receive");
                receiver.setDaemon(true);
                receiver.start();
            } catch (IOException exception) {
                disconnect("접속 실패: " + exception.getMessage());
            }
        });
    }

    public void send(String message) {
        if (message.contains("\n") || message.contains("\r")) {
            throw new IllegalArgumentException("한 번에 한 줄만 전송할 수 있습니다.");
        }
        enqueue(() -> {
            try {
                if (writer == null) {
                    disconnect("서버에 연결되지 않았습니다.");
                    return;
                }
                writer.write(message);
                writer.write('\n');
                writer.flush();
            } catch (IOException exception) {
                disconnect("전송 실패: " + exception.getMessage());
            }
        });
    }

    private void enqueue(Runnable task) {
        if (closed.get()) { return; }
        try {
            outgoing.execute(() -> { if (!closed.get()) { task.run(); } });
        } catch (RejectedExecutionException ignored) {
            // 연결 종료와 요청이 겹친 경우입니다.
        }
    }

    private void readMessages() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                socket.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while (!closed.get() && (line = reader.readLine()) != null) {
                listener.received(this, line);
            }
            disconnect("서버가 연결을 종료했습니다.");
        } catch (IOException exception) {
            disconnect("연결 끊김: " + exception.getMessage());
        }
    }

    private void disconnect(String reason) {
        if (!closed.compareAndSet(false, true)) { return; }
        try { socket.close(); } catch (IOException ignored) { }
        outgoing.shutdownNow();
        listener.disconnected(this, reason);
    }

    @Override public void close() { disconnect("연결을 종료했습니다."); }
}
