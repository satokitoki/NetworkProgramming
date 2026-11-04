package chatchat.client;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.basic.BasicButtonUI;

/** 메신저 전용 색상·타이포그래피. 네트워크/서버 설정과 분리된 화면 스타일입니다. */
final class ChatTheme {
    static final Color INK = new Color(58, 52, 57);
    static final Color MUTED = new Color(124, 112, 118);
    static final Color ACCENT = new Color(151, 85, 111);
    static final Color PINK = new Color(252, 225, 231);
    static final Color BLUE = new Color(224, 239, 250);
    static final Color YELLOW = new Color(252, 241, 199);
    static final Color LAVENDER = new Color(235, 228, 252);
    static final Color BACKGROUND = new Color(250, 247, 246);
    static final Color LINE = new Color(237, 228, 229);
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
        button.setForeground(primary ? INK : ACCENT);
        button.setBackground(primary ? PINK : new Color(246, 243, 242));
        button.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }
    static Graphics2D smooth(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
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
            setUI(new BasicButtonUI());
            setContentAreaFilled(false);
            setOpaque(false);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics);
            Color color = isEnabled() ? getBackground() : new Color(243, 238, 237);
            if (isEnabled() && getModel().isPressed()) { color = color.darker(); }
            else if (isEnabled() && getModel().isRollover()) { color = color.brighter(); }
            g.setColor(color);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
            if (hasFocus()) {
                g.setColor(ACCENT);
                g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 18, 18);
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
            g.drawRoundRect(x, y, width - 1, height - 1, 14, 14);
            g.dispose();
        }
    }

    /** 이름에 따라 색상만 정하는 장식 아바타. 실제 프로필 사진이나 친구 관계를 뜻하지 않습니다. */
    static final class Avatar implements Icon {
        private final int size;
        private final Color fill;
        Avatar(String name, int size) {
            this.size = size;
            Color[] colors = {PINK, BLUE, YELLOW, LAVENDER};
            fill = colors[Math.floorMod(name.hashCode(), colors.length)];
        }
        @Override public int getIconWidth() { return size; }
        @Override public int getIconHeight() { return size; }
        @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = smooth(graphics);
            g.translate(x, y);
            g.setColor(fill);
            g.fillRoundRect(0, 0, size, size, size / 2, size / 2);
            g.setColor(new Color(255, 255, 251));
            g.fillOval(size / 6, size / 5, size * 2 / 3, size * 3 / 5);
            g.setColor(INK);
            int eye = Math.max(2, size / 17);
            g.fillOval(size / 3, size * 2 / 5, eye, eye);
            g.fillOval(size * 3 / 5, size * 2 / 5, eye, eye);
            g.drawArc(size * 9 / 20, size / 2, size / 7, size / 10, 180, 180);
            g.setColor(new Color(238, 169, 173));
            g.fillOval(size / 4, size / 2, size / 8, size / 15);
            g.fillOval(size * 5 / 8, size / 2, size / 8, size / 15);
            g.dispose();
        }
    }
}
