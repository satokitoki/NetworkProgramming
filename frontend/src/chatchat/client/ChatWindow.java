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
    private final JLabel profileStatus = ChatTheme.label("오프라인", 12, false, ChatTheme.MUTED);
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
    private final DefaultListModel<String> memberModel = new DefaultListModel<>();
    private final JList<String> memberList = new JList<>(memberModel);
    private final JTabbedPane peopleTabs = new JTabbedPane();
    private final JLabel memberHint = ChatTheme.label("방에 입장하면 함께 있는 사람이 보여요.", 12, false, ChatTheme.MUTED);
    private final JScrollPane conversationScroll = new JScrollPane(conversation);
    private JPanel connectionFields;
    private final JButton connectionSettingsButton = new ChatTheme.SoftButton("- 연결 설정");
    private final JLabel profileAvatar = new JLabel();
    private boolean wasLoggedIn;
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
        setSize(1280, 880);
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
        JPanel sidebar = new JPanel(new BorderLayout(0, 18));
        sidebar.setBackground(new Color(255, 252, 250));
        sidebar.setPreferredSize(new Dimension(288, 0));
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, ChatTheme.LINE),
                BorderFactory.createEmptyBorder(22, 18, 18, 18)));
        JPanel top = column();
        JPanel logo = ChatTheme.panel(new BorderLayout(10, 0));
        logo.add(new JLabel(new ChatTheme.Avatar("치이카와", 38)), BorderLayout.WEST);
        JPanel brand = ChatTheme.panel(new BorderLayout(0, 3));
        brand.add(ChatTheme.label("치이카와톡", 24, true, ChatTheme.INK), BorderLayout.NORTH);
        brand.add(ChatTheme.label("CHATCHAT MESSENGER", 12, false, ChatTheme.MUTED));
        logo.add(brand);
        logo.setAlignmentX(LEFT_ALIGNMENT);
        top.add(logo);
        top.add(Box.createVerticalStrut(18));
        ChatTheme.RoundPanel profile = new ChatTheme.RoundPanel(new BorderLayout(12, 12), ChatTheme.PINK, 24);
        profile.setBorder(BorderFactory.createEmptyBorder(16, 14, 14, 14));
        profileAvatar.setIcon(new ChatTheme.Avatar("연홍", 56));
        profile.add(profileAvatar, BorderLayout.WEST);
        JPanel names = ChatTheme.panel(new GridLayout(2, 1, 0, 5));
        profileName.setFont(ChatTheme.font(18, true));
        names.add(profileName);
        names.add(profileStatus);
        profile.add(names);
        profile.add(ChatTheme.label("작고 소중한 이야기를 나눠요.", 12, false, ChatTheme.MUTED), BorderLayout.SOUTH);
        profile.setAlignmentX(LEFT_ALIGNMENT);
        profile.setMaximumSize(new Dimension(Integer.MAX_VALUE, 116));
        top.add(profile);
        sidebar.add(top, BorderLayout.NORTH);

        JPanel rooms = ChatTheme.panel(new BorderLayout(0, 10));
        JPanel roomHeader = ChatTheme.panel(new BorderLayout(0, 8));
        roomHeader.add(ChatTheme.label("함께 이야기할 방", 13, true, ChatTheme.ACCENT), BorderLayout.NORTH);
        JPanel roomComposer = ChatTheme.panel(new BorderLayout(6, 0));
        ChatTheme.field(roomInput, "입장하거나 만들 방 이름");
        ChatTheme.button(joinButton, true);
        roomComposer.add(roomInput);
        roomComposer.add(joinButton, BorderLayout.EAST);
        roomHeader.add(roomComposer);
        rooms.add(roomHeader, BorderLayout.NORTH);
        roomList.setFont(ChatTheme.font(13, true));
        roomList.setFixedCellHeight(52);
        roomList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roomList.setBackground(Color.WHITE);
        roomList.setCellRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                label.putClientProperty("html.disable", Boolean.TRUE);
                String room = String.valueOf(value);
                label.setText(room + (session.joinedRooms().contains(room) ? " · 참여 중" : ""));
                label.setIcon(new ChatTheme.Avatar(room, 30));
                label.setIconTextGap(10);
                label.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
                label.setForeground(ChatTheme.INK);
                label.setBackground(selected ? ChatTheme.PINK : Color.WHITE);
                return label;
            }
        });
        roomList.getAccessibleContext().setAccessibleName("서버 채팅방 목록");
        rooms.add(listScroll(roomList));
        JPanel roomActions = ChatTheme.panel(new GridLayout(1, 2, 6, 0));
        ChatTheme.button(refreshButton, false);
        ChatTheme.button(leaveButton, false);
        roomActions.add(refreshButton);
        roomActions.add(leaveButton);
        rooms.add(roomActions, BorderLayout.SOUTH);

        JPanel people = ChatTheme.panel(new BorderLayout(0, 10));
        people.add(ChatTheme.label("지금 이 방에 함께 있어요", 13, true, ChatTheme.ACCENT), BorderLayout.NORTH);
        memberList.setFixedCellHeight(68);
        memberList.setBackground(Color.WHITE);
        memberList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        memberList.setCellRenderer(new MemberRenderer());
        memberList.getAccessibleContext().setAccessibleName("현재 방 참여자");
        people.add(listScroll(memberList));
        memberHint.setBorder(BorderFactory.createEmptyBorder(10, 0, 4, 0));
        people.add(memberHint, BorderLayout.SOUTH);
        peopleTabs.setUI(new MessengerTabsUI());
        peopleTabs.setFont(ChatTheme.font(13, true));
        peopleTabs.setBackground(Color.WHITE);
        peopleTabs.setForeground(ChatTheme.INK);
        peopleTabs.addTab("대화방", rooms);
        peopleTabs.addTab("방 친구 0", people);
        peopleTabs.setToolTipTextAt(1, "현재 방의 실제 참여자입니다. 별도의 친구 등록 목록은 아닙니다.");
        sidebar.add(peopleTabs);

        JPanel bottom = ChatTheme.panel(new BorderLayout(0, 8));
        ChatTheme.button(connectionSettingsButton, false);
        connectionSettingsButton.setHorizontalAlignment(SwingConstants.LEFT);
        connectionSettingsButton.addActionListener(event -> {
            connectionFields.setVisible(!connectionFields.isVisible());
            connectionSettingsButton.setText(connectionFields.isVisible() ? "- 연결 설정" : "+ 연결 설정");
            sidebar.revalidate();
        });
        bottom.add(connectionSettingsButton, BorderLayout.NORTH);
        connectionFields = column();
        connectionFields.add(fieldGroup("닉네임", nicknameInput));
        connectionFields.add(Box.createVerticalStrut(8));
        JPanel address = ChatTheme.panel(new BorderLayout(6, 0));
        address.add(fieldGroup("서버 주소", hostInput));
        JPanel port = fieldGroup("포트", portInput);
        port.setPreferredSize(new Dimension(65, 58));
        address.add(port, BorderLayout.EAST);
        address.setAlignmentX(LEFT_ALIGNMENT);
        connectionFields.add(address);
        bottom.add(connectionFields);
        JPanel actions = column();
        JPanel loginActions = ChatTheme.panel(new GridLayout(1, 2, 6, 0));
        ChatTheme.button(connectButton, true);
        ChatTheme.button(disconnectButton, false);
        loginActions.add(connectButton);
        loginActions.add(disconnectButton);
        loginActions.setAlignmentX(LEFT_ALIGNMENT);
        actions.add(loginActions);
        actions.add(Box.createVerticalStrut(6));
        ChatTheme.button(localButton, false);
        localButton.setAlignmentX(LEFT_ALIGNMENT);
        localButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        actions.add(localButton);
        bottom.add(actions, BorderLayout.SOUTH);
        sidebar.add(bottom, BorderLayout.SOUTH);
        return sidebar;
    }

    private JPanel buildChat() {
        JPanel chat = new JPanel(new BorderLayout());
        chat.setBackground(ChatTheme.BACKGROUND);
        JPanel header = ChatTheme.panel(new BorderLayout(14, 0));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ChatTheme.LINE),
                BorderFactory.createEmptyBorder(24, 26, 22, 26)));
        JPanel heading = ChatTheme.panel(new BorderLayout(0, 6));
        heading.add(roomTitle, BorderLayout.NORTH);
        heading.add(membersLabel);
        header.add(heading);
        ChatTheme.RoundPanel badge = new ChatTheme.RoundPanel(new FlowLayout(FlowLayout.CENTER, 12, 8),
                ChatTheme.BLUE, 20);
        badge.add(modeBadge);
        JPanel badgeHolder = ChatTheme.panel(new FlowLayout(FlowLayout.RIGHT, 0, 8));
        badgeHolder.add(badge);
        header.add(badgeHolder, BorderLayout.EAST);
        chat.add(header, BorderLayout.NORTH);
        conversationScroll.setBorder(BorderFactory.createEmptyBorder());
        conversationScroll.getViewport().setBackground(ChatTheme.BACKGROUND);
        conversationScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        conversationScroll.getVerticalScrollBar().setUnitIncrement(24);
        conversationScroll.getVerticalScrollBar().setPreferredSize(new Dimension(7, 0));
        chat.add(conversationScroll);

        JPanel footer = ChatTheme.panel(new BorderLayout(0, 10));
        footer.setBorder(BorderFactory.createEmptyBorder(12, 24, 20, 24));
        footer.add(status, BorderLayout.NORTH);
        ChatTheme.RoundPanel composer = new ChatTheme.RoundPanel(new BorderLayout(10, 12), Color.WHITE, 28);
        composer.setBorder(BorderFactory.createEmptyBorder(12, 14, 14, 14));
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
        messageInput.setFont(ChatTheme.font(15, false));
        messageInput.setToolTipText("메시지를 입력하고 Enter 또는 보내기를 누르세요.");
        composer.add(messageInput);
        ChatTheme.button(sendButton, true);
        sendButton.setPreferredSize(new Dimension(92, 40));
        composer.add(sendButton, BorderLayout.EAST);
        footer.add(composer);
        footer.add(ChatTheme.label("Enter로 보내기 · 운세는 같은 방의 친구들과 함께 봐요.", 12, false,
                ChatTheme.MUTED), BorderLayout.SOUTH);
        chat.add(footer, BorderLayout.SOUTH);
        return chat;
    }

    private JPanel buildActivities() {
        JPanel rail = new JPanel(new BorderLayout());
        rail.setBackground(new Color(255, 252, 250));
        rail.setPreferredSize(new Dimension(222, 0));
        rail.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 1, 0, 0, ChatTheme.LINE),
                BorderFactory.createEmptyBorder(26, 16, 22, 16)));
        JPanel activities = column();
        activities.add(ChatTheme.label("AFTER SCHOOL", 12, true, ChatTheme.ACCENT));
        activities.add(Box.createVerticalStrut(12));
        activities.add(ChatTheme.label("소소한 놀이터", 21, true, ChatTheme.INK));
        activities.add(Box.createVerticalStrut(8));
        activities.add(ChatTheme.label("친구랑 같이 놀면 더 즐거워!", 12, false, ChatTheme.MUTED));
        activities.add(Box.createVerticalStrut(22));
        JPanel dollActivity = activity("PLAY 01", "인형뺏기", "인형을 골라 내 바구니에 쏙!", ChatTheme.PINK, "같이 놀기");
        makeClickable(dollActivity, new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) { openDolls(); }
        });
        activities.add(dollActivity);
        activities.add(Box.createVerticalStrut(12));
        JPanel fortuneActivity = activity("TODAY", "오늘의 운세", "오늘은 어떤 행운이 올까요?", ChatTheme.YELLOW, "방에 공유");
        makeClickable(fortuneActivity, new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) {
                if (session.loggedIn() && session.canSend()) { session.fortune(); }
                else { status.setText("채팅방에 입장한 뒤 운세를 확인해주세요."); }
            }
        });
        activities.add(fortuneActivity);
        activities.add(Box.createVerticalStrut(24));
        activities.add(ChatTheme.label("다음에 함께 놀아요", 12, true, ChatTheme.MUTED));
        activities.add(Box.createVerticalStrut(12));
        activities.add(activity("SOON", "화살 맞히기", "튕겨서 표적에 명중!", ChatTheme.BLUE, "준비 중"));
        activities.add(Box.createVerticalStrut(12));
        activities.add(activity("SOON", "풀뽑기 타자 게임", "빠른 타자로 아이템 획득", ChatTheme.LAVENDER, "준비 중"));
        rail.add(activities, BorderLayout.NORTH);
        JPanel signature = ChatTheme.panel(new BorderLayout(0, 10));
        JLabel faces = new JLabel(new ChatTheme.Avatar("치이카와", 56));
        faces.setHorizontalAlignment(SwingConstants.CENTER);
        signature.add(faces);
        signature.add(ChatTheme.label("오늘도 만나서 반가워.", 13, true, ChatTheme.ACCENT), BorderLayout.SOUTH);
        rail.add(signature, BorderLayout.SOUTH);
        return rail;
    }

    private JPanel activity(String number, String title, String description, Color fill, String badge) {
        ChatTheme.RoundPanel item = new ChatTheme.RoundPanel(new BorderLayout(0, 10), fill, 24);
        item.setBorder(BorderFactory.createEmptyBorder(16, 14, 16, 14));
        JPanel top = ChatTheme.panel(new BorderLayout());
        top.add(ChatTheme.label(number, 12, true, ChatTheme.ACCENT), BorderLayout.WEST);
        top.add(ChatTheme.label(badge, 12, false, ChatTheme.MUTED), BorderLayout.EAST);
        item.add(top, BorderLayout.NORTH);
        item.add(ChatTheme.label(title, 15, true, ChatTheme.INK));
        item.add(ChatTheme.label("<html><div style='width:115px'>" + description + "</div></html>",
                12, false, ChatTheme.MUTED), BorderLayout.SOUTH);
        item.setAlignmentX(LEFT_ALIGNMENT);
        item.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        return item;
    }

    private static JScrollPane listScroll(JList<String> list) {
        JScrollPane scroll = new JScrollPane(list);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(6, 0));
        return scroll;
    }

    private final class MemberRenderer extends JPanel implements ListCellRenderer<String> {
        private static final long serialVersionUID = 1L;
        private final JLabel avatar = new JLabel();
        private final JLabel name = ChatTheme.label("", 14, true, ChatTheme.INK);
        private final JLabel detail = ChatTheme.label("같은 방에서 대화 중", 12, false, ChatTheme.MUTED);
        MemberRenderer() {
            super(new BorderLayout(10, 0));
            setBorder(BorderFactory.createEmptyBorder(10, 8, 10, 8));
            add(avatar, BorderLayout.WEST);
            JPanel labels = ChatTheme.panel(new GridLayout(2, 1, 0, 4));
            labels.add(name);
            labels.add(detail);
            add(labels);
            name.putClientProperty("html.disable", Boolean.TRUE);
        }
        @Override public Component getListCellRendererComponent(JList<? extends String> list, String value,
                int index, boolean selected, boolean focus) {
            avatar.setIcon(new ChatTheme.Avatar(value, 40));
            name.setText(value + (value.equals(session.nickname()) ? " · 나" : ""));
            setBackground(selected ? ChatTheme.LAVENDER : Color.WHITE);
            return this;
        }
    }

    private static final class MessengerTabsUI extends javax.swing.plaf.basic.BasicTabbedPaneUI {
        @Override protected void installDefaults() {
            super.installDefaults();
            tabInsets = new Insets(10, 18, 10, 18);
            contentBorderInsets = new Insets(12, 0, 0, 0);
        }
        @Override protected void paintTabBackground(Graphics graphics, int placement, int index,
                int x, int y, int width, int height, boolean selected) {
            Graphics2D g = ChatTheme.smooth(graphics);
            g.setColor(selected ? ChatTheme.PINK : new Color(247, 245, 244));
            g.fillRoundRect(x + 2, y + 2, width - 4, height - 3, 18, 18);
            g.dispose();
        }
        @Override protected void paintTabBorder(Graphics g, int placement, int index,
                int x, int y, int width, int height, boolean selected) { }
        @Override protected void paintContentBorder(Graphics g, int placement, int selected) { }
        @Override protected void paintFocusIndicator(Graphics g, int placement, Rectangle[] rects, int index,
                Rectangle icon, Rectangle text, boolean selected) {
            if (selected && tabPane.hasFocus()) {
                g.setColor(ChatTheme.ACCENT);
                Rectangle r = rects[index];
                g.drawRoundRect(r.x + 4, r.y + 4, r.width - 8, r.height - 8, 14, 14);
            }
        }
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
        String ownName = session.nickname().isBlank() ? nicknameInput.getText().strip() : session.nickname();
        profileName.setText(ownName);
        profileAvatar.setIcon(new ChatTheme.Avatar(ownName, 56));
        profileStatus.setText(session.local() ? "나만의 연습 공간" : ready ? "접속 중" : busy ? "연결 중" : "오프라인");
        profileStatus.setForeground(ready ? ChatTheme.ACCENT : ChatTheme.MUTED);
        if (wasLoggedIn != ready) {
            connectionFields.setVisible(!ready);
            connectionSettingsButton.setText(ready ? "+ 연결 설정" : "- 연결 설정");
            wasLoggedIn = ready;
            revalidate();
        }
        memberModel.clear();
        for (String name : session.currentMembers()) { memberModel.addElement(name); }
        peopleTabs.setTitleAt(1, "방 친구 " + memberModel.size());
        memberHint.setText(memberModel.isEmpty() ? "방에 입장하면 참여자가 보여요." : "현재 방의 참여자 목록이에요.");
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

}
