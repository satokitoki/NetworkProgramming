package chatchat.client;

import javax.swing.SwingUtilities;

public final class ChatClientMain {
    private ChatClientMain() { }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ChatWindow().setVisible(true));
    }
}
