package chatchat.client;

import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

/** 방 하나에 고정되는 모델리스 게임 창. 창을 닫아도 방에서는 퇴장하지 않습니다. */
final class DollGameDialog extends JDialog {
    private static final long serialVersionUID = 1L;
    private final transient ChatSession session;
    private final String room;
    private final JButton startButton = new ChatTheme.SoftButton("게임 시작");
    private final JLabel progress = ChatTheme.label("", 14, true, ChatTheme.ACCENT);
    private final JTextArea status = area(13, false);
    private final JTextArea result = area(17, true);
    private final JTextArea scoreText = area(14, false);
    private final JTextArea basketText = area(13, false);
    private final JPanel basket = new ChatTheme.RoundPanel(new BorderLayout(0, 12), new Color(245, 229, 218), 24);
    private final JPanel shelf = ChatTheme.panel(new BorderLayout());
    private final transient Map<Integer, JButton> tiles = new LinkedHashMap<>();
    private transient DollGameState displayedState;
    private int displayedRound = -1;

    DollGameDialog(JFrame owner, ChatSession session, String room) {
        super(owner, "인형뺏기 · " + room, false);
        this.session = session;
        this.room = room;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(820, 660));
        setSize(970, 780);
        setLocationRelativeTo(owner);
        JPanel root = new JPanel(new BorderLayout(0, 18));
        root.setBackground(ChatTheme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(26, 26, 22, 26));
        setContentPane(root);
        JPanel header = ChatTheme.panel(new BorderLayout(0, 8));
        JLabel title = ChatTheme.label("인형뺏기 · " + room, 23, true, ChatTheme.INK);
        title.putClientProperty("html.disable", Boolean.TRUE);
        title.setToolTipText(room);
        header.add(title, BorderLayout.NORTH);
        header.add(ChatTheme.label("서버가 먼저 도착한 요청을 인정해요 · 같은 방 2명 이상 · 많이 모으면 승리", 13, false,
                ChatTheme.MUTED));
        root.add(header, BorderLayout.NORTH);

        JPanel game = ChatTheme.panel(new BorderLayout(18, 0));
        JScrollPane shelfScroll = new JScrollPane(shelf);
        shelfScroll.setBorder(BorderFactory.createEmptyBorder());
        shelfScroll.getViewport().setBackground(ChatTheme.BACKGROUND);
        shelfScroll.getVerticalScrollBar().setUnitIncrement(24);
        game.add(shelfScroll);
        JPanel sidebar = ChatTheme.panel(new GridLayout(2, 1, 0, 16));
        sidebar.setPreferredSize(new Dimension(220, 0));
        ChatTheme.RoundPanel scoreboard = new ChatTheme.RoundPanel(new BorderLayout(0, 12), new Color(230, 236, 222), 24);
        scoreboard.setBorder(BorderFactory.createEmptyBorder(18, 16, 16, 16));
        scoreboard.add(ChatTheme.label("SCORE · 획득 점수", 14, true, ChatTheme.ACCENT), BorderLayout.NORTH);
        scoreboard.add(transparentScroll(scoreText));
        sidebar.add(scoreboard);
        basket.setName("내 바구니");
        basket.setBorder(BorderFactory.createEmptyBorder(18, 16, 16, 16));
        basket.add(ChatTheme.label("MY BASKET · 내 바구니", 14, true, ChatTheme.INK), BorderLayout.NORTH);
        basket.add(transparentScroll(basketText));
        basket.add(ChatTheme.label("인형을 이곳으로 끌어오세요.", 12, false, ChatTheme.MUTED), BorderLayout.SOUTH);
        sidebar.add(basket);
        game.add(sidebar, BorderLayout.EAST);
        root.add(game);

        JPanel footer = ChatTheme.panel(new BorderLayout(12, 10));
        JPanel notices = ChatTheme.panel(new BorderLayout(0, 8));
        notices.add(result, BorderLayout.NORTH);
        notices.add(status);
        footer.add(notices, BorderLayout.NORTH);
        footer.add(progress);
        ChatTheme.button(startButton, true);
        startButton.addActionListener(event -> session.startDolls(room));
        footer.add(startButton, BorderLayout.EAST);
        footer.add(ChatTheme.label("클릭 또는 바구니로 드래그 · 점수는 서버 결과로만 반영 · 게임 창을 닫아도 방 참여 유지",
                12, false, ChatTheme.MUTED), BorderLayout.SOUTH);
        root.add(footer, BorderLayout.SOUTH);
        refresh();
    }

    String room() { return room; }

    void refresh() {
        DollGameState state = session.dollGame(room);
        boolean joined = session.canPlayDolls(room);
        if (state != displayedState || displayedRound != state.round()) {
            rebuildShelf(state);
            displayedState = state;
            displayedRound = state.round();
        }
        startButton.setText(state.finished() ? "다시 시작" : "게임 시작");
        startButton.setEnabled(joined && session.members(room).size() >= 2 && !state.active() && !state.starting());
        progress.setText(state.observedStart() ? "남은 인형 " + state.remaining() + " / " + state.shelf().size()
                : "현재 방 참여 " + session.members(room).size() + "명");
        if (!joined) {
            status.setText("이 방에 참여 중이 아니에요. 방에 다시 입장한 뒤 게임을 열어주세요.");
        } else if (!state.active() && !state.finished() && session.members(room).size() < 2) {
            status.setText("친구를 기다리고 있어요. 같은 방에 2명 이상 모이면 시작할 수 있어요.");
        } else { status.setText(state.status()); }
        result.setText(state.finished() ? state.status() : state.active() ? "진행 중 · 인형을 골라보세요!" : "친구들과 인형 모으기");
        StringBuilder scores = new StringBuilder();
        state.scores().entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey())).forEach(entry ->
                    scores.append(entry.getKey()).append("   ").append(entry.getValue()).append("개\n"));
        scoreText.setText(scores.length() == 0 ? "게임이 시작되면\n획득 점수가 표시돼요." : scores.toString());
        StringBuilder collected = new StringBuilder();
        state.owners().forEach((id, name) -> {
            if (name.equals(session.nickname())) {
                collected.append("#").append(id).append(" ").append(state.shelf().getOrDefault(id, "인형")).append("\n");
            }
        });
        basketText.setText(collected.length() == 0 ? "아직 빈 바구니예요.\n인형을 골라 담아보세요!" : collected.toString());
        for (Map.Entry<Integer, JButton> entry : tiles.entrySet()) {
            int id = entry.getKey();
            JButton tile = entry.getValue();
            String owner = state.owners().get(id);
            boolean pending = state.pending(id);
            String detail = owner != null ? owner + "님 획득" : pending ? "서버 판정 중" : "클릭 · 드래그";
            ((DollTile) tile).detail = "#" + id + " · " + detail;
            tile.getAccessibleContext().setAccessibleDescription(detail);
            tile.setToolTipText("#" + id + " " + state.shelf().get(id) + " · " + detail);
            tile.setEnabled(joined && state.active() && owner == null && !pending);
            tile.setBackground(owner == null ? Color.WHITE
                    : owner.equals(session.nickname()) ? new Color(221, 234, 215) : new Color(233, 232, 227));
        }
        revalidate();
        repaint();
    }

    private void rebuildShelf(DollGameState state) {
        shelf.removeAll();
        tiles.clear();
        if (state.shelf().isEmpty()) {
            JTextArea empty = area(17, true);
            empty.setText("어떤 인형이 기다리고 있을까요?\n\n"
                    + "게임을 시작하면 서버가 보낸 진열장이 열려요.\n\n"
                    + "이미 진행 중인 판에 늦게 들어왔다면\n전체 진열장 정보는 제공되지 않아요.\n다음 판 시작부터 참여해주세요.");
            empty.setBorder(BorderFactory.createEmptyBorder(40, 24, 24, 24));
            shelf.add(empty);
            return;
        }
        JPanel grid = ChatTheme.panel(new GridLayout(0, 4, 10, 10));
        state.shelf().forEach((id, kind) -> {
            JButton tile = new DollTile(id, kind);
            tiles.put(id, tile);
            grid.add(tile);
        });
        grid.setPreferredSize(new Dimension(560, ((tiles.size() + 3) / 4) * 152));
        shelf.add(grid, BorderLayout.NORTH);
    }

    private final class DollTile extends JButton {
        private static final long serialVersionUID = 1L;
        private Point pressPoint;
        private boolean dragging;
        private final String kind;
        private String detail = "";

        DollTile(int id, String kind) {
            this.kind = kind;
            setContentAreaFilled(false);
            setOpaque(false);
            setBackground(Color.WHITE);
            setForeground(ChatTheme.INK);
            setFont(ChatTheme.font(12, true));
            setBorder(BorderFactory.createEmptyBorder(12, 5, 12, 5));
            setFocusPainted(false);
            setIcon(new DollPortrait(kind));
            setDisabledIcon(getIcon());
            setHorizontalAlignment(SwingConstants.CENTER);
            setHorizontalTextPosition(SwingConstants.CENTER);
            setVerticalTextPosition(SwingConstants.BOTTOM);
            setIconTextGap(8);
            getAccessibleContext().setAccessibleName("인형 " + id + " " + kind);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addActionListener(event -> { if (!dragging) { session.grabDoll(room, id); } });
            MouseAdapter drag = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent event) {
                    pressPoint = event.getPoint();
                    dragging = false;
                }
                @Override public void mouseDragged(MouseEvent event) {
                    if (isEnabled() && pressPoint != null && pressPoint.distance(event.getPoint()) > 6) {
                        dragging = true;
                        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                    }
                }
                @Override public void mouseReleased(MouseEvent event) {
                    if (dragging && isEnabled()) {
                        Point drop = SwingUtilities.convertPoint(DollTile.this, event.getPoint(), basket);
                        if (basket.contains(drop)) { session.grabDoll(room, id); }
                    }
                    pressPoint = null;
                    setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                }
            };
            addMouseListener(drag);
            addMouseMotionListener(drag);
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = ChatTheme.smooth(graphics);
            g.setColor(getBackground());
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 22, 22);
            if (isEnabled() && (getModel().isRollover() || hasFocus())) {
                g.setColor(ChatTheme.ACCENT);
                g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 22, 22);
            }
            getIcon().paintIcon(this, g, (getWidth() - getIcon().getIconWidth()) / 2, 10);
            g.setColor(ChatTheme.INK);
            g.setFont(ChatTheme.font(13, true));
            drawCentered(g, kind, 106);
            g.setFont(ChatTheme.font(12, false));
            drawCentered(g, detail, 127);
            g.dispose();
        }

        private void drawCentered(Graphics2D graphics, String text, int baseline) {
            FontMetrics metrics = graphics.getFontMetrics();
            String visible = text;
            while (visible.length() > 1 && metrics.stringWidth(visible) > getWidth() - 14) {
                visible = visible.substring(0, visible.length() - 1);
            }
            if (!visible.equals(text) && visible.length() > 1) { visible = visible.substring(0, visible.length() - 1) + "…"; }
            graphics.drawString(visible, Math.max(5, (getWidth() - metrics.stringWidth(visible)) / 2), baseline);
        }
    }

    /** 공식 캐릭터 이미지 대신 사용하는 원본 Java2D 인형 아이콘. */
    private static final class DollPortrait implements Icon {
        private static final List<String> KINDS = List.of("치이카와", "하치와레", "우사기", "모몽가", "쿠리만쥬", "랏코");
        private static final Color[] COLORS = {new Color(248, 223, 222), new Color(205, 226, 237),
                new Color(246, 232, 176), new Color(220, 213, 235), new Color(221, 205, 189), new Color(213, 231, 211)};
        private final String kind;
        DollPortrait(String kind) { this.kind = kind; }
        @Override public int getIconWidth() { return 74; }
        @Override public int getIconHeight() { return 78; }
        @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g = ChatTheme.smooth(graphics);
            g.translate(x, y);
            int index = Math.max(0, KINDS.indexOf(kind));
            Color color = COLORS[index];
            g.setColor(color.darker());
            g.fillOval(16, "우사기".equals(kind) ? 0 : 13, 15, "우사기".equals(kind) ? 35 : 20);
            g.fillOval(44, "우사기".equals(kind) ? 0 : 13, 15, "우사기".equals(kind) ? 35 : 20);
            g.setColor(color);
            g.fillOval(6, 22, 62, 49);
            g.setColor(ChatTheme.INK);
            g.fillOval(23, 42, 4, 5);
            g.fillOval(48, 42, 4, 5);
            g.drawArc(32, 48, 10, 7, 180, 180);
            g.setColor(new Color(228, 157, 163));
            g.fillOval(14, 51, 10, 5);
            g.fillOval(51, 51, 10, 5);
            g.dispose();
        }
    }

    private static JTextArea area(int size, boolean bold) {
        JTextArea area = new JTextArea();
        area.setFont(ChatTheme.font(size, bold));
        area.setForeground(ChatTheme.INK);
        area.setOpaque(false);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        return area;
    }

    private static JScrollPane transparentScroll(JTextArea content) {
        JScrollPane pane = new JScrollPane(content);
        pane.setOpaque(false);
        pane.getViewport().setOpaque(false);
        pane.setBorder(BorderFactory.createEmptyBorder());
        return pane;
    }

}
