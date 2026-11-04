package chatchat.client;

import java.awt.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import javax.swing.*;

/** 서버 이벤트와 로컬 입력을 말풍선으로 표시하는 대화 영역. */
final class ChatTimeline extends JPanel implements Scrollable {
    private static final long serialVersionUID = 1L;
    private final StringBuilder transcript = new StringBuilder();
    private final JPanel welcome;
    private boolean hasMessages;

    ChatTimeline() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBackground(ChatTheme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(22, 28, 22, 28));
        JLabel date = ChatTheme.label(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy. MM. dd.")),
                11, false, ChatTheme.MUTED);
        date.setAlignmentX(CENTER_ALIGNMENT);
        add(date);
        add(Box.createVerticalStrut(28));
        welcome = ChatTheme.panel(new BorderLayout(0, 12));
        welcome.setBorder(BorderFactory.createEmptyBorder(22, 12, 28, 12));
        welcome.setAlignmentX(CENTER_ALIGNMENT);
        welcome.add(ChatTheme.label("작은 인사로 시작하는 하루", 22, true, ChatTheme.INK), BorderLayout.NORTH);
        welcome.add(ChatTheme.label("서버에 접속하거나 로컬 연습으로 첫 메시지를 남겨보세요.", 13, false,
                ChatTheme.MUTED), BorderLayout.CENTER);
        welcome.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        add(welcome);
    }

    String getText() { return transcript.toString(); }

    void append(String sender, String message, boolean own, boolean noticeMessage) {
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        transcript.append("[").append(time).append("] ").append(sender).append(": ").append(message).append('\n');
        if (!noticeMessage && !hasMessages) {
            remove(welcome);
            hasMessages = true;
        }
        JPanel row = new JPanel(new BorderLayout()) {
            private static final long serialVersionUID = 1L;
            @Override public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        row.setOpaque(false);
        row.setAlignmentX(CENTER_ALIGNMENT);
        if (noticeMessage) {
            JTextArea notice = new JTextArea(message);
            notice.setFont(ChatTheme.font(12, false));
            notice.setForeground(ChatTheme.MUTED);
            notice.setOpaque(false);
            notice.setEditable(false);
            notice.setLineWrap(true);
            notice.setWrapStyleWord(true);
            notice.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
            row.add(notice);
        } else {
            JPanel stack = ChatTheme.panel(new BorderLayout(0, 7));
            JLabel name = ChatTheme.label(own ? "나 · " + sender : sender, 12, true, ChatTheme.MUTED);
            name.putClientProperty("html.disable", Boolean.TRUE);
            name.setHorizontalAlignment(own ? SwingConstants.RIGHT : SwingConstants.LEFT);
            stack.add(name, BorderLayout.NORTH);
            ChatTheme.RoundPanel bubble = new ChatTheme.RoundPanel(new BorderLayout(),
                    own ? new Color(221, 234, 215) : Color.WHITE, 22);
            bubble.setBorder(BorderFactory.createEmptyBorder(13, 16, 13, 16));
            bubble.add(new BubbleText(message));
            stack.add(bubble);
            JLabel timestamp = ChatTheme.label(time, 10, false, ChatTheme.MUTED);
            timestamp.setHorizontalAlignment(own ? SwingConstants.RIGHT : SwingConstants.LEFT);
            stack.add(timestamp, BorderLayout.SOUTH);
            row.add(stack, own ? BorderLayout.EAST : BorderLayout.WEST);
        }
        row.setBorder(BorderFactory.createEmptyBorder(0, 0, 16, 0));
        add(row);
        revalidate();
        repaint();
        SwingUtilities.invokeLater(() -> scrollRectToVisible(new Rectangle(0, Math.max(0, getHeight() - 1), 1, 1)));
    }

    private final class BubbleText extends JTextArea {
        private static final long serialVersionUID = 1L;
        BubbleText(String text) {
            super(text);
            setFont(ChatTheme.font(14, false));
            setForeground(ChatTheme.INK);
            setOpaque(false);
            setEditable(false);
            setLineWrap(true);
            setWrapStyleWord(true);
        }
        @Override public Dimension getPreferredSize() {
            int maximumWidth = Math.max(100, Math.min(310, ChatTimeline.this.getWidth() - 100));
            int textWidth = getFontMetrics(getFont()).stringWidth(getText());
            int width = Math.max(40, Math.min(maximumWidth, textWidth + 6));
            setSize(width, Short.MAX_VALUE);
            Dimension preferred = super.getPreferredSize();
            return new Dimension(width, preferred.height);
        }
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return new Dimension(500, 400); }
    @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }
    @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) { return visible.height; }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
