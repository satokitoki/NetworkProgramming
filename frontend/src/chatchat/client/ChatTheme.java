package chatchat.client;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.AbstractBorder;

/** 화면 전체에서 공유하는 색상·타이포그래피·컴포넌트 스타일. */
final class ChatTheme {
    static final Color INK = new Color(51, 57, 64);
    static final Color MUTED = new Color(105, 113, 115);
    static final Color ACCENT = new Color(91, 125, 111);
    static final Color BACKGROUND = new Color(249, 248, 244);
    static final Color LINE = new Color(232, 233, 227);
    private ChatTheme() { }

    static Font font(int size, boolean bold) {
        return new Font("맑은 고딕", bold ? Font.BOLD : Font.PLAIN, Math.max(12, size));
    }
    static JLabel label(String text, int size, boolean bold, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font(size, bold));
        label.setForeground(color);
        return label;
    }
    static JPanel panel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }
    static void field(JTextField field, String name) {
        field.setFont(font(13, false));
        field.setForeground(INK);
        field.setDisabledTextColor(MUTED);
        field.setBackground(Color.WHITE);
        field.setCaretColor(ACCENT);
        field.setBorder(new FieldBorder());
        field.getAccessibleContext().setAccessibleName(name);
        field.setPreferredSize(new Dimension(100, 36));
    }
    static void button(JButton button, boolean primary) {
        button.setFont(font(13, true));
        button.setForeground(primary ? Color.WHITE : ACCENT);
        button.setBackground(primary ? ACCENT : new Color(235, 241, 235));
        button.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }
    static Graphics2D smooth(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }
    static final class RoundPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private final Color fill;
        private final int radius;
        RoundPanel(LayoutManager layout, Color fill, int radius) {
            super(layout);
            this.fill = fill;
            this.radius = radius;
            setOpaque(false);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics);
            g.setColor(fill);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
            g.dispose();
            super.paintComponent(graphics);
        }
    }
    static final class SoftButton extends JButton {
        private static final long serialVersionUID = 1L;
        SoftButton(String text) {
            super(text);
            setContentAreaFilled(false);
            setOpaque(false);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics);
            Color color = isEnabled() ? getBackground() : new Color(232, 234, 228);
            if (isEnabled() && getModel().isRollover()) { color = color.darker(); }
            g.setColor(color);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
            if (hasFocus()) {
                g.setColor(ACCENT);
                g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }
    private static final class FieldBorder extends AbstractBorder {
        private static final long serialVersionUID = 1L;
        @Override public Insets getBorderInsets(Component component) { return new Insets(8, 10, 8, 10); }
        @Override public Insets getBorderInsets(Component component, Insets insets) {
            insets.set(8, 10, 8, 10);
            return insets;
        }
        @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int width, int height) {
            Graphics2D g = smooth(graphics);
            g.setColor(c.hasFocus() ? ACCENT : LINE);
            g.drawRoundRect(x, y, width - 1, height - 1, 12, 12);
            g.dispose();
        }
    }
}
