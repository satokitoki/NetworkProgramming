package chatchat.client;

import common.Protocol;
import java.awt.*;
import java.awt.event.*;
import java.util.HashMap;
import java.util.Map;
import javax.swing.*;

/** 화면과 입력 이벤트. 로그인/방/프로토콜 상태는 ChatSession이 관리합니다. */
public final class ChatWindow extends JFrame {
    private static final long serialVersionUID = 1L;
    private ChatTimeline conversation = new ChatTimeline();
    private final transient Map<String, ChatTimeline> conversations = new HashMap<>();
    private final transient Map<String, String> drafts = new HashMap<>();
    private String displayedRoom;
    private final JTextField messageInput = new JTextField();
    private final JTextField nicknameInput = new JTextField("연홍");
    private final JTextField hostInput = new JTextField("127.0.0.1");
    private final JTextField portInput = new JTextField(String.valueOf(Protocol.PORT));
    private final JTextField roomInput = new JTextField("라운지");
    private final JLabel status = ChatTheme.label("서버에 연결되지 않았어요.", 12, false, ChatTheme.MUTED);
    private final JLabel modeBadge = ChatTheme.label("OFFLINE", 11, true, ChatTheme.MUTED);
    private final JLabel profileName = ChatTheme.label("연홍", 14, true, ChatTheme.INK);
    private final JLabel roomTitle = ChatTheme.label("채팅방을 선택해주세요", 21, true, ChatTheme.INK);
    private final JLabel membersLabel = ChatTheme.label("로그인 후 채팅방에 입장할 수 있어요.", 12, false, ChatTheme.MUTED);
    private final JButton connectButton = new ChatTheme.SoftButton("서버 접속");
    private final JButton disconnectButton = new ChatTheme.SoftButton("종료");
    private final JButton localButton = new ChatTheme.SoftButton("로컬 연습");
    private final JButton sendButton = new ChatTheme.SoftButton("보내기 →");
    private final JButton joinButton = new ChatTheme.SoftButton("입장");
    private final JButton leaveButton = new ChatTheme.SoftButton("방 나가기");
    private final JButton refreshButton = new ChatTheme.SoftButton("새로고침");
    private final JButton emojiButton = new ChatTheme.SoftButton("표정 보내기");
    private transient DollGameDialog dollDialog;
    private final JButton dollButton = new ChatTheme.SoftButton("인형뺏기");
    private final JButton fortuneButton = new ChatTheme.SoftButton("오늘의 운세");
    private final JComboBox<String> emojiPicker = new JComboBox<>(ChatSession.EMOJI_NAMES);
    private final DefaultListModel<String> roomModel = new DefaultListModel<>();
    private final JList<String> roomList = new JList<>(roomModel);
    private final JScrollPane conversationScroll = new JScrollPane(conversation);
    private JPanel activitiesPanel;
    private boolean updatingView;
    private final transient ChatSession session = new ChatSession(new ChatSession.Listener() {
        @Override public void changed() { updateView(); }
        @Override public void reset() {
            conversations.clear();
            drafts.clear();
            displayedRoom = null;
            conversation = new ChatTimeline();
            conversationScroll.setViewportView(conversation);
            messageInput.setText("");
        }
        @Override public void message(String room, String sender, String text, boolean own, boolean notice) {
            ChatTimeline target = room == null ? conversation : conversations.computeIfAbsent(room, key -> new ChatTimeline());
            target.append(sender, text, own, notice);
        }
    });

    public ChatWindow() {
        super("치이카와톡 · ChatChat");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(980, 740));
        setSize(1220, 850);
        setLocationRelativeTo(null);
        JPanel root = new JPanel(new BorderLayout()) {
            private static final long serialVersionUID = 1L;
            @Override public void doLayout() {
                if (activitiesPanel != null) { activitiesPanel.setVisible(getWidth() >= 1120); }
                super.doLayout();
            }
        };
        root.setBackground(ChatTheme.BACKGROUND);
        setContentPane(root);
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(buildChat(), BorderLayout.CENTER);
        activitiesPanel = buildActivities();
        root.add(activitiesPanel, BorderLayout.EAST);
        connectButton.addActionListener(event -> connect());
        disconnectButton.addActionListener(event -> session.close());
        localButton.addActionListener(event -> session.startLocal(nicknameInput.getText().strip()));
        sendButton.addActionListener(event -> sendMessage());
        messageInput.addActionListener(event -> sendMessage());
        joinButton.addActionListener(event -> session.join(roomInput.getText()));
        roomInput.addActionListener(event -> session.join(roomInput.getText()));
        leaveButton.addActionListener(event -> session.leave());
        refreshButton.addActionListener(event -> session.refreshRooms());
        emojiButton.addActionListener(event -> session.emoji(emojiPicker.getSelectedIndex() + 1));
        dollButton.addActionListener(event -> openDolls());
        fortuneButton.addActionListener(event -> session.fortune());
        roomList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !updatingView && roomList.getSelectedValue() != null) {
                String selected = roomList.getSelectedValue();
                roomInput.setText(selected);
                session.select(selected);
            }
        });
        roomList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2 && roomList.getSelectedValue() != null) {
                    session.join(roomList.getSelectedValue());
                }
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) {
                if (dollDialog != null) { dollDialog.dispose(); }
                session.close();
            }
        });
        for (JLabel label : new JLabel[]{roomTitle, membersLabel, profileName, status}) {
            label.putClientProperty("html.disable", Boolean.TRUE);
        }
        status.addPropertyChangeListener("text", event -> status.setToolTipText(status.getText()));
        updateView();
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 20));
        sidebar.setBackground(new Color(239, 241, 232));
        sidebar.setPreferredSize(new Dimension(260, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(26, 20, 20, 20));
        JPanel brand = column();
        brand.add(ChatTheme.label("CHIIKAWA TALK", 12, true, ChatTheme.ACCENT));
        brand.add(Box.createVerticalStrut(8));
        brand.add(ChatTheme.label("치이카와톡", 25, true, ChatTheme.INK));
        brand.add(Box.createVerticalStrut(6));
        brand.add(ChatTheme.label("우리의 작고 즐거운 아지트", 12, false, ChatTheme.MUTED));
        sidebar.add(brand, BorderLayout.NORTH);

        JPanel rooms = ChatTheme.panel(new BorderLayout(0, 10));
        JPanel roomHeader = ChatTheme.panel(new BorderLayout(0, 8));
        roomHeader.add(ChatTheme.label("CHATS · 방 선택 / 만들기", 12, true, ChatTheme.ACCENT), BorderLayout.NORTH);
        JPanel roomComposer = ChatTheme.panel(new BorderLayout(6, 0));
        ChatTheme.field(roomInput, "입장하거나 만들 방 이름");
        ChatTheme.button(joinButton, true);
        roomComposer.add(roomInput);
        roomComposer.add(joinButton, BorderLayout.EAST);
        roomHeader.add(roomComposer);
        rooms.add(roomHeader, BorderLayout.NORTH);
        roomList.setFont(ChatTheme.font(13, false));
        roomList.setFixedCellHeight(40);
        roomList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roomList.setBackground(new Color(247, 248, 242));
        roomList.setCellRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                label.putClientProperty("html.disable", Boolean.TRUE);
                String room = String.valueOf(value);
                label.setText(room + (session.joinedRooms().contains(room) ? " · 참여 중" : ""));
                label.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
                label.setForeground(ChatTheme.INK);
                label.setBackground(selected ? new Color(221, 234, 215) : new Color(247, 248, 242));
                return label;
            }
        });
        roomList.getAccessibleContext().setAccessibleName("서버 채팅방 목록");
        JScrollPane roomScroll = new JScrollPane(roomList);
        roomScroll.setBorder(BorderFactory.createEmptyBorder());
        rooms.add(roomScroll);
        JPanel roomActions = ChatTheme.panel(new GridLayout(1, 2, 6, 0));
        ChatTheme.button(refreshButton, false);
        ChatTheme.button(leaveButton, false);
        roomActions.add(refreshButton);
        roomActions.add(leaveButton);
        rooms.add(roomActions, BorderLayout.SOUTH);
        sidebar.add(rooms);

        JPanel bottom = column();
        bottom.add(ChatTheme.label("CONNECTION", 12, true, ChatTheme.MUTED));
        bottom.add(Box.createVerticalStrut(8));
        bottom.add(fieldGroup("닉네임", nicknameInput));
        bottom.add(Box.createVerticalStrut(8));
        JPanel address = ChatTheme.panel(new BorderLayout(6, 0));
        address.add(fieldGroup("서버 주소", hostInput));
        JPanel port = fieldGroup("포트", portInput);
        port.setPreferredSize(new Dimension(65, 58));
        address.add(port, BorderLayout.EAST);
        address.setAlignmentX(LEFT_ALIGNMENT);
        bottom.add(address);
        bottom.add(Box.createVerticalStrut(10));
        JPanel actions = ChatTheme.panel(new GridLayout(1, 2, 6, 0));
        ChatTheme.button(connectButton, true);
        ChatTheme.button(disconnectButton, false);
        actions.add(connectButton);
        actions.add(disconnectButton);
        actions.setAlignmentX(LEFT_ALIGNMENT);
        bottom.add(actions);
        bottom.add(Box.createVerticalStrut(6));
        ChatTheme.button(localButton, false);
        localButton.setAlignmentX(LEFT_ALIGNMENT);
        localButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        bottom.add(localButton);
        bottom.add(Box.createVerticalStrut(16));
        JPanel profile = ChatTheme.panel(new BorderLayout(12, 0));
        profile.add(new FaceIcon(40), BorderLayout.WEST);
        JPanel names = ChatTheme.panel(new GridLayout(2, 1, 0, 3));
        names.add(profileName);
        names.add(ChatTheme.label("나의 프로필", 12, false, ChatTheme.MUTED));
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
        heading.add(roomTitle, BorderLayout.NORTH);
        heading.add(membersLabel);
        header.add(heading);
        header.add(modeBadge, BorderLayout.EAST);
        chat.add(header, BorderLayout.NORTH);
        conversationScroll.setBorder(BorderFactory.createEmptyBorder());
        conversationScroll.getViewport().setBackground(ChatTheme.BACKGROUND);
        conversationScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        conversationScroll.getVerticalScrollBar().setUnitIncrement(24);
        conversationScroll.getVerticalScrollBar().setPreferredSize(new Dimension(7, 0));
        chat.add(conversationScroll);

        JPanel footer = ChatTheme.panel(new BorderLayout(0, 12));
        footer.setBorder(BorderFactory.createEmptyBorder(12, 24, 22, 24));
        footer.add(status, BorderLayout.NORTH);
        ChatTheme.RoundPanel composer = new ChatTheme.RoundPanel(new BorderLayout(10, 8), Color.WHITE, 24);
        composer.setBorder(BorderFactory.createEmptyBorder(10, 14, 12, 12));
        JPanel tools = ChatTheme.panel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        emojiPicker.setFont(ChatTheme.font(12, false));
        emojiPicker.setPreferredSize(new Dimension(80, 32));
        emojiPicker.getAccessibleContext().setAccessibleName("보낼 이모티콘");
        ChatTheme.button(emojiButton, false);
        ChatTheme.button(fortuneButton, false);
        ChatTheme.button(dollButton, true);
        tools.add(emojiPicker);
        tools.add(emojiButton);
        tools.add(fortuneButton);
        tools.add(dollButton);
        composer.add(tools, BorderLayout.NORTH);
        ChatTheme.field(messageInput, "메시지 입력");
        messageInput.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        messageInput.setToolTipText("메시지를 입력하고 Enter 또는 보내기를 누르세요.");
        composer.add(messageInput);
        ChatTheme.button(sendButton, true);
        composer.add(sendButton, BorderLayout.EAST);
        footer.add(composer);
        footer.add(ChatTheme.label("Enter로 전송 · 운세는 현재 방의 친구들에게도 공유돼요.", 12, false,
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
        activities.add(ChatTheme.label("PLAY TOGETHER", 12, true, ChatTheme.ACCENT));
        activities.add(Box.createVerticalStrut(14));
        activities.add(ChatTheme.label("놀다 가도 괜찮아", 19, true, ChatTheme.INK));
        activities.add(Box.createVerticalStrut(8));
        activities.add(ChatTheme.label("친구들과 함께할 작은 즐거움", 12, false, ChatTheme.MUTED));
        activities.add(Box.createVerticalStrut(22));
        activities.add(activity("01", "화살 맞히기", "화살을 튕겨 표적에 명중!", new Color(245, 229, 218), "준비 중"));
        activities.add(Box.createVerticalStrut(12));
        JPanel dollActivity = activity("02", "인형뺏기", "먼저 골라 내 바구니에 담기", new Color(230, 236, 222), "플레이 가능");
        dollActivity.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter openGame = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) { openDolls(); }
        };
        makeClickable(dollActivity, openGame);
        activities.add(dollActivity);
        activities.add(Box.createVerticalStrut(12));
        activities.add(activity("03", "풀뽑기 타자 게임", "빠른 타자로 아이템 획득", new Color(232, 232, 242), "준비 중"));
        activities.add(Box.createVerticalStrut(28));
        activities.add(ChatTheme.label("A LITTLE LUCK", 12, true, ChatTheme.MUTED));
        activities.add(Box.createVerticalStrut(12));
        activities.add(activity("04", "오늘의 운세", "채팅창의 운세 버튼을 눌러보세요.", new Color(248, 238, 209), "방에 공유"));
        rail.add(activities, BorderLayout.NORTH);
        JPanel signature = ChatTheme.panel(new BorderLayout(0, 10));
        signature.add(new FaceIcon(68), BorderLayout.NORTH);
        signature.add(ChatTheme.label("작은 대화, 큰 즐거움.", 12, true, ChatTheme.ACCENT), BorderLayout.SOUTH);
        rail.add(signature, BorderLayout.SOUTH);
        return rail;
    }

    private JPanel activity(String number, String title, String description, Color fill, String badge) {
        ChatTheme.RoundPanel item = new ChatTheme.RoundPanel(new BorderLayout(0, 9), fill, 20);
        item.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        JPanel top = ChatTheme.panel(new BorderLayout());
        top.add(ChatTheme.label(number, 12, true, ChatTheme.ACCENT), BorderLayout.WEST);
        top.add(ChatTheme.label(badge, 12, false, ChatTheme.MUTED), BorderLayout.EAST);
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
        group.add(ChatTheme.label(label, 12, false, ChatTheme.MUTED), BorderLayout.NORTH);
        group.add(input);
        group.setAlignmentX(LEFT_ALIGNMENT);
        return group;
    }

    private static JPanel column() {
        JPanel panel = ChatTheme.panel(null);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    private void connect() {
        int port;
        try { port = Integer.parseInt(portInput.getText().strip()); }
        catch (NumberFormatException exception) {
            status.setText("포트는 1~65535 사이의 숫자로 입력하세요.");
            return;
        }
        session.connect(hostInput.getText().strip(), port, nicknameInput.getText().strip());
    }

    private void updateView() {
        boolean busy = session.busy();
        boolean ready = session.loggedIn();
        boolean canSend = session.canSend();
        nicknameInput.setEnabled(!busy);
        hostInput.setEnabled(!busy);
        portInput.setEnabled(!busy);
        connectButton.setEnabled(!busy);
        localButton.setEnabled(!busy);
        disconnectButton.setEnabled(busy);
        messageInput.setEnabled(canSend);
        sendButton.setEnabled(canSend);
        emojiButton.setEnabled(canSend);
        emojiPicker.setEnabled(canSend);
        fortuneButton.setEnabled(ready && canSend);
        dollButton.setEnabled(ready && canSend);
        roomInput.setEnabled(ready && session.pendingJoin() == null);
        joinButton.setEnabled(ready && session.pendingJoin() == null);
        refreshButton.setEnabled(ready);
        leaveButton.setEnabled(ready && session.currentRoom() != null && session.pendingJoin() == null);
        roomList.setEnabled(ready);
        status.setText(session.status());
        modeBadge.setText(session.local() ? "LOCAL" : ready ? "ONLINE" : busy ? "CONNECTING" : "OFFLINE");
        modeBadge.setForeground(canSend ? ChatTheme.ACCENT : ChatTheme.MUTED);
        profileName.setText(session.nickname().isBlank() ? nicknameInput.getText().strip() : session.nickname());
        updatingView = true;
        try {
            roomModel.clear();
            for (String room : session.rooms()) { roomModel.addElement(room); }
            roomList.setSelectedValue(session.currentRoom(), true);
        } finally { updatingView = false; }
        String room = session.currentRoom();
        if (room != null && !room.equals(displayedRoom)) {
            if (displayedRoom != null) { drafts.put(displayedRoom, messageInput.getText()); }
            displayedRoom = room;
            conversation = conversations.computeIfAbsent(room, key -> new ChatTimeline());
            conversationScroll.setViewportView(conversation);
            messageInput.setText(drafts.getOrDefault(room, ""));
        }
        roomTitle.setText(room == null ? ready ? "채팅방을 선택해주세요" : "치이카와톡" : room);
        roomTitle.setToolTipText(roomTitle.getText());
        String names = String.join(", ", session.currentMembers());
        String description = session.local() ? "나만의 연습 공간 · 서버에는 전송되지 않아요."
                : room == null ? "로그인 후 방에 입장하면 대화할 수 있어요."
                : "참여 " + session.currentMembers().size() + "명 · " + names;
        membersLabel.setText(description);
        membersLabel.setToolTipText(description);
        if (dollDialog != null && dollDialog.isDisplayable()) { dollDialog.refresh(); }
    }

    private void openDolls() {
        String room = session.currentRoom();
        if (room == null || !session.canPlayDolls(room)) {
            status.setText("서버에 로그인하고 채팅방에 입장한 뒤 인형뺏기를 열어주세요.");
            return;
        }
        if (dollDialog == null || !dollDialog.isDisplayable() || !room.equals(dollDialog.room())) {
            if (dollDialog != null) { dollDialog.dispose(); }
            dollDialog = new DollGameDialog(this, session, room);
        }
        dollDialog.setVisible(true);
        dollDialog.toFront();
    }

    private static void makeClickable(Component component, MouseListener listener) {
        component.addMouseListener(listener);
        component.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) { makeClickable(child, listener); }
        }
    }

    private void sendMessage() {
        if (!session.canSend() || messageInput.getText().isBlank()) { return; }
        session.chat(messageInput.getText());
        messageInput.setText("");
        messageInput.requestFocusInWindow();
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

}
