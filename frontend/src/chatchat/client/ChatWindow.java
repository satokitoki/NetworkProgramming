package chatchat.client;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;

/** 화면 구성과 사용자 이벤트. 소켓 처리는 ChatConnection에 위임합니다. */
public final class ChatWindow extends JFrame {
    private static final long serialVersionUID = 1L;
    private final ChatTimeline conversation = new ChatTimeline();
    private final JTextField messageInput = new JTextField();
    private final JTextField nicknameInput = new JTextField("연홍");
    private final JTextField hostInput = new JTextField("127.0.0.1");
    private final JTextField portInput = new JTextField("5000");
    private final JLabel status = ChatTheme.label("서버에 연결되지 않았어요.", 12, false, ChatTheme.MUTED);
    private final JLabel modeBadge = ChatTheme.label("OFFLINE", 11, true, ChatTheme.MUTED);
    private final JLabel profileName = ChatTheme.label("연홍", 14, true, ChatTheme.INK);
    private final JButton connectButton = new ChatTheme.SoftButton("서버 접속");
    private final JButton disconnectButton = new ChatTheme.SoftButton("종료");
    private final JButton localButton = new ChatTheme.SoftButton("로컬 연습");
    private final JButton sendButton = new ChatTheme.SoftButton("보내기  →");
    private transient ChatConnection connection;
    private boolean localMode;
    private String nickname;

    public ChatWindow() {
        super("치이카와톡 · ChatChat");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(940, 700));
        setSize(1190, 820);
        setLocationRelativeTo(null);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(ChatTheme.BACKGROUND);
        setContentPane(root);
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(buildChat(), BorderLayout.CENTER);
        JPanel activities = buildActivities();
        root.add(activities, BorderLayout.EAST);
        root.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent event) {
                boolean visible = root.getWidth() >= 1080;
                if (activities.isVisible() != visible) {
                    activities.setVisible(visible);
                    root.revalidate();
                }
            }
        });
        connectButton.addActionListener(event -> connect());
        disconnectButton.addActionListener(event -> disconnect());
        localButton.addActionListener(event -> startLocalMode());
        sendButton.addActionListener(event -> sendMessage());
        messageInput.addActionListener(event -> sendMessage());
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) { disconnect(); }
        });
        status.addPropertyChangeListener("text", event -> status.setToolTipText(status.getText()));
        updateControls(false, false);
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 20));
        sidebar.setBackground(new Color(239, 241, 232));
        sidebar.setPreferredSize(new Dimension(242, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(30, 22, 22, 22));
        JPanel top = column();
        top.add(ChatTheme.label("CHIIKAWA TALK", 11, true, ChatTheme.ACCENT));
        top.add(Box.createVerticalStrut(8));
        top.add(ChatTheme.label("치이카와톡", 25, true, ChatTheme.INK));
        top.add(Box.createVerticalStrut(6));
        top.add(ChatTheme.label("우리의 작고 즐거운 아지트", 12, false, ChatTheme.MUTED));
        top.add(Box.createVerticalStrut(34));
        top.add(ChatTheme.label("CHATS", 10, true, ChatTheme.MUTED));
        top.add(Box.createVerticalStrut(12));
        ChatTheme.RoundPanel selected = new ChatTheme.RoundPanel(new BorderLayout(0, 5), Color.WHITE, 20);
        selected.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        selected.add(ChatTheme.label("라운지", 15, true, ChatTheme.ACCENT), BorderLayout.NORTH);
        selected.add(ChatTheme.label("함께 이야기 나누는 공간", 11, false, ChatTheme.MUTED));
        selected.setAlignmentX(LEFT_ALIGNMENT);
        selected.setMaximumSize(new Dimension(Integer.MAX_VALUE, 78));
        top.add(selected);
        top.add(Box.createVerticalStrut(18));
        top.add(ChatTheme.label("채팅방 추가 · 추후 지원", 11, false, ChatTheme.MUTED));
        sidebar.add(top, BorderLayout.NORTH);

        JPanel bottom = column();
        bottom.add(ChatTheme.label("CONNECTION", 10, true, ChatTheme.MUTED));
        bottom.add(Box.createVerticalStrut(12));
        bottom.add(fieldGroup("닉네임", nicknameInput));
        bottom.add(Box.createVerticalStrut(10));
        bottom.add(fieldGroup("서버 주소", hostInput));
        bottom.add(Box.createVerticalStrut(10));
        bottom.add(fieldGroup("포트", portInput));
        bottom.add(Box.createVerticalStrut(12));
        JPanel actions = ChatTheme.panel(new GridLayout(1, 2, 6, 0));
        ChatTheme.button(connectButton, true);
        ChatTheme.button(disconnectButton, false);
        actions.add(connectButton);
        actions.add(disconnectButton);
        actions.setAlignmentX(LEFT_ALIGNMENT);
        bottom.add(actions);
        bottom.add(Box.createVerticalStrut(8));
        ChatTheme.button(localButton, false);
        localButton.setAlignmentX(LEFT_ALIGNMENT);
        localButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        bottom.add(localButton);
        bottom.add(Box.createVerticalStrut(24));
        JPanel profile = ChatTheme.panel(new BorderLayout(12, 0));
        profile.add(new FaceIcon(40), BorderLayout.WEST);
        JPanel names = ChatTheme.panel(new GridLayout(2, 1, 0, 3));
        names.add(profileName);
        names.add(ChatTheme.label("나의 프로필", 10, false, ChatTheme.MUTED));
        profile.add(names);
        profile.setAlignmentX(LEFT_ALIGNMENT);
        bottom.add(profile);
        sidebar.add(bottom, BorderLayout.SOUTH);
        return sidebar;
    }

    private JPanel buildChat() {
        JPanel chat = new JPanel(new BorderLayout());
        chat.setBackground(ChatTheme.BACKGROUND);
        JPanel header = ChatTheme.panel(new BorderLayout(14, 0));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ChatTheme.LINE),
                BorderFactory.createEmptyBorder(25, 28, 23, 28)));
        JPanel heading = ChatTheme.panel(new BorderLayout(0, 6));
        heading.add(ChatTheme.label("우리들의 라운지", 21, true, ChatTheme.INK), BorderLayout.NORTH);
        heading.add(ChatTheme.label("오늘의 이야기를 들려주세요.", 12, false, ChatTheme.MUTED));
        header.add(heading);
        header.add(modeBadge, BorderLayout.EAST);
        chat.add(header, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(conversation);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(ChatTheme.BACKGROUND);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(7, 0));
        chat.add(scroll);

        JPanel footer = ChatTheme.panel(new BorderLayout(0, 12));
        footer.setBorder(BorderFactory.createEmptyBorder(12, 24, 22, 24));
        footer.add(status, BorderLayout.NORTH);
        ChatTheme.RoundPanel composer = new ChatTheme.RoundPanel(new BorderLayout(10, 0), Color.WHITE, 24);
        composer.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 12));
        ChatTheme.field(messageInput, "메시지 입력");
        messageInput.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        messageInput.setToolTipText("메시지를 입력하고 Enter 또는 보내기를 누르세요.");
        composer.add(messageInput);
        ChatTheme.button(sendButton, true);
        composer.add(sendButton, BorderLayout.EAST);
        footer.add(composer);
        footer.add(ChatTheme.label("Enter로 전송  ·  로컬 연습에서는 내 화면에만 표시돼요.", 10, false,
                ChatTheme.MUTED), BorderLayout.SOUTH);
        chat.add(footer, BorderLayout.SOUTH);
        return chat;
    }

    private JPanel buildActivities() {
        JPanel rail = new JPanel(new BorderLayout());
        rail.setBackground(new Color(253, 252, 248));
        rail.setPreferredSize(new Dimension(236, 0));
        rail.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 1, 0, 0, ChatTheme.LINE),
                BorderFactory.createEmptyBorder(30, 20, 24, 20)));
        JPanel activities = column();
        activities.add(ChatTheme.label("PLAY TOGETHER", 10, true, ChatTheme.ACCENT));
        activities.add(Box.createVerticalStrut(14));
        activities.add(ChatTheme.label("놀다 가도 괜찮아", 19, true, ChatTheme.INK));
        activities.add(Box.createVerticalStrut(8));
        activities.add(ChatTheme.label("친구들과 함께할 작은 즐거움", 11, false, ChatTheme.MUTED));
        activities.add(Box.createVerticalStrut(22));
        activities.add(activity("01", "화살 튕기기", "조준하고, 튕기고, 명중!", new Color(245, 229, 218)));
        activities.add(Box.createVerticalStrut(12));
        activities.add(activity("02", "인형 쟁탈전", "내 바구니에 쏙, 인형 모으기", new Color(230, 236, 222)));
        activities.add(Box.createVerticalStrut(12));
        activities.add(activity("03", "풀뽑기 퀴즈", "정답을 맞히고 한 뿌리씩", new Color(232, 232, 242)));
        activities.add(Box.createVerticalStrut(28));
        activities.add(ChatTheme.label("A LITTLE LUCK", 10, true, ChatTheme.MUTED));
        activities.add(Box.createVerticalStrut(12));
        activities.add(activity("✦", "오늘의 운세", "오늘은 어떤 행운이 기다릴까?", new Color(248, 238, 209)));
        rail.add(activities, BorderLayout.NORTH);
        JPanel signature = ChatTheme.panel(new BorderLayout(0, 10));
        signature.add(new FaceIcon(68), BorderLayout.NORTH);
        signature.add(ChatTheme.label("작은 대화, 큰 즐거움.", 12, true, ChatTheme.ACCENT), BorderLayout.SOUTH);
        rail.add(signature, BorderLayout.SOUTH);
        return rail;
    }

    private JPanel activity(String number, String title, String description, Color fill) {
        ChatTheme.RoundPanel item = new ChatTheme.RoundPanel(new BorderLayout(0, 9), fill, 20);
        item.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        JPanel top = ChatTheme.panel(new BorderLayout());
        top.add(ChatTheme.label(number, 11, true, ChatTheme.ACCENT), BorderLayout.WEST);
        top.add(ChatTheme.label("준비 중", 10, false, ChatTheme.MUTED), BorderLayout.EAST);
        item.add(top, BorderLayout.NORTH);
        item.add(ChatTheme.label(title, 15, true, ChatTheme.INK));
        item.add(ChatTheme.label("<html><div style='width:125px'>" + description + "</div></html>",
                12, false, ChatTheme.MUTED), BorderLayout.SOUTH);
        item.setAlignmentX(LEFT_ALIGNMENT);
        item.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        return item;
    }

    private JPanel fieldGroup(String label, JTextField input) {
        JPanel group = ChatTheme.panel(new BorderLayout(0, 5));
        ChatTheme.field(input, label);
        group.add(ChatTheme.label(label, 11, false, ChatTheme.MUTED), BorderLayout.NORTH);
        group.add(input);
        group.setAlignmentX(LEFT_ALIGNMENT);
        return group;
    }

    private static JPanel column() {
        JPanel panel = ChatTheme.panel(null);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    /** 외부 이미지 없이 그린 작은 오리지널 프로필 아이콘. */
    private static final class FaceIcon extends JComponent {
        private static final long serialVersionUID = 1L;
        private final int size;
        FaceIcon(int size) { this.size = size; setPreferredSize(new Dimension(size, size)); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = ChatTheme.smooth(graphics);
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;
            g.setColor(new Color(239, 220, 215));
            g.fillOval(x, y, size, size);
            g.setColor(new Color(255, 253, 245));
            g.fillRoundRect(x + size / 6, y + size / 4, size * 2 / 3, size * 3 / 5, size / 2, size / 2);
            g.setColor(ChatTheme.INK);
            int eye = Math.max(2, size / 18);
            g.fillOval(x + size / 3, y + size / 2, eye, eye);
            g.fillOval(x + size * 3 / 5, y + size / 2, eye, eye);
            g.drawArc(x + size * 9 / 20, y + size * 11 / 20, size / 8, size / 10, 180, 180);
            g.setColor(new Color(239, 176, 177));
            g.fillOval(x + size / 4, y + size * 3 / 5, size / 7, size / 13);
            g.fillOval(x + size * 5 / 8, y + size * 3 / 5, size / 7, size / 13);
            g.dispose();
        }
    }

    private boolean readNickname() {
        nickname = nicknameInput.getText().strip();
        if (nickname.isEmpty() || nickname.length() > 20) {
            status.setText("닉네임은 1~20자로 입력하세요.");
            nicknameInput.requestFocusInWindow();
            return false;
        }
        return true;
    }

    private void connect() {
        if (!readNickname()) { return; }
        String host = hostInput.getText().strip();
        int port;
        try {
            port = Integer.parseInt(portInput.getText().strip());
            if (port < 1 || port > 65535 || host.isEmpty()) { throw new NumberFormatException(); }
        } catch (NumberFormatException exception) {
            status.setText("서버 주소와 1~65535 사이의 포트를 입력하세요.");
            return;
        }
        localMode = false;
        connection = new ChatConnection(new ChatConnection.Listener() {
            private void dispatch(ChatConnection source, Runnable action) {
                SwingUtilities.invokeLater(() -> {
                    if (connection == source) { action.run(); }
                });
            }
            @Override public void connected(ChatConnection source) {
                dispatch(source, () -> {
                    updateControls(true, true);
                    status.setText("접속됨 · " + host + ":" + port);
                    appendMessage("안내", "서버에 접속했습니다.");
                    messageInput.requestFocusInWindow();
                });
            }
            @Override public void received(ChatConnection source, String message) {
                dispatch(source, () -> {
                    int split = message.indexOf(": ");
                    if (split > 0 && split <= 20) {
                        appendMessage(message.substring(0, split), message.substring(split + 2));
                    } else {
                        appendMessage("서버", message);
                    }
                });
            }
            @Override public void disconnected(ChatConnection source, String reason) {
                dispatch(source, () -> {
                    connection = null;
                    updateControls(false, false);
                    status.setText("연결되지 않음");
                    appendMessage("안내", reason);
                });
            }
        });
        updateControls(true, false);
        status.setText("접속 중 · " + host + ":" + port);
        connection.connect(host, port);
    }

    private void startLocalMode() {
        if (!readNickname()) { return; }
        localMode = true;
        updateControls(true, true);
        status.setText("로컬 연습 모드 · 내 화면에만 표시됩니다.");
        appendMessage("안내", "로컬 연습을 시작합니다.");
        messageInput.requestFocusInWindow();
    }

    private void disconnect() {
        ChatConnection previous = connection;
        connection = null;
        localMode = false;
        if (previous != null) { previous.close(); }
        updateControls(false, false);
        status.setText("연결되지 않음");
    }

    private void updateControls(boolean busy, boolean canSend) {
        nicknameInput.setEnabled(!busy);
        hostInput.setEnabled(!busy);
        portInput.setEnabled(!busy);
        connectButton.setEnabled(!busy);
        localButton.setEnabled(!busy);
        disconnectButton.setEnabled(busy);
        messageInput.setEnabled(canSend);
        sendButton.setEnabled(canSend);
        profileName.setText(nickname == null ? nicknameInput.getText().strip() : nickname);
        modeBadge.setText(localMode ? "LOCAL PRACTICE" : canSend ? "CONNECTED" : busy ? "CONNECTING" : "OFFLINE");
        modeBadge.setForeground(canSend ? ChatTheme.ACCENT : ChatTheme.MUTED);
    }

    private void sendMessage() {
        String message = messageInput.getText().strip();
        if (message.isEmpty() || (!localMode && connection == null)) { return; }
        if (message.contains("\n") || message.contains("\r")) {
            status.setText("메시지는 한 줄씩 입력하세요.");
            return;
        }
        if (localMode) {
            appendMessage(nickname, message);
        } else {
            // 서버가 송신자에게도 메시지를 돌려준다는 임시 규칙입니다.
            connection.send(nickname + ": " + message);
        }
        messageInput.setText("");
        messageInput.requestFocusInWindow();
    }

    public void appendMessage(String sender, String message) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> appendMessage(sender, message));
            return;
        }
        conversation.append(sender, message, sender.equals(nickname));
    }
}
