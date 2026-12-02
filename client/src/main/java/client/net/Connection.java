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

public class Connection {
    private final Socket socket = new Socket();
    private PrintWriter out;
    private volatile boolean closing;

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

            }
            if (!closing) Platform.runLater(onClosed);
        }, "server-reader");
        reader.setDaemon(true);
        reader.start();
    }

    public synchronized void send(Message message) {
        if (out != null) out.println(message.toLine());
    }

    public void close() {
        closing = true;
        try { socket.close(); } catch (IOException ignored) {}
    }
}
