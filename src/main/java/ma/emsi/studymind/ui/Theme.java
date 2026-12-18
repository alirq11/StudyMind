package ma.emsi.studymind.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.*;
import java.awt.*;

/** Petits composants réutilisables pour garder une interface cohérente. */
public final class Theme {
    public static final Color BG = new Color(244, 247, 247);
    public static final Color CARD = Color.WHITE;
    public static final Color NAV = new Color(20, 39, 43);
    public static final Color NAV_ACTIVE = new Color(39, 69, 70);
    public static final Color INK = new Color(24, 43, 47);
    public static final Color MUTED = new Color(92, 113, 116);
    public static final Color ACCENT = new Color(0, 115, 105);
    public static final Color LIGHT = new Color(222, 244, 239);
    public static final Color LINE = new Color(220, 230, 230);
    public static final Color RED = new Color(168, 50, 53);
    public static final Color AMBER = new Color(154, 92, 25);
    private Theme() {}
    public static Font font(int size, int style) { return new Font("SansSerif", style, size); }
    public static JLabel label(String text, int size, int style, Color color) {
        JLabel l = new JLabel(text); l.setFont(font(size, style)); l.setForeground(color); return l;
    }
    public static JLabel title(String text) { return label(text, 23, Font.BOLD, INK); }
    public static JLabel muted(String text) { return label(text, 13, Font.PLAIN, MUTED); }
    public static JPanel transparent(LayoutManager manager) {
        JPanel p = new JPanel(manager); p.setOpaque(false); return p;
    }
    public static JPanel card(LayoutManager manager) {
        JPanel p = new RoundedPanel(manager, CARD, 18);
        p.setBorder(new EmptyBorder(18, 20, 18, 20)); return p;
    }
    public static JPanel vertical() {
        JPanel p = new JPanel(); p.setOpaque(false); p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); return p;
    }
    public static void addVertical(JPanel parent, Component c, int gap) {
        if (c instanceof JComponent jc) jc.setAlignmentX(Component.LEFT_ALIGNMENT);
        parent.add(c); if (gap > 0) parent.add(Box.createVerticalStrut(gap));
    }
    public static JButton button(String text, boolean primary) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color color = primary ? ACCENT : new Color(235, 241, 241);
                if (!isEnabled()) color = new Color(231, 235, 235);
                else if (getModel().isPressed()) color = color.darker();
                else if (getModel().isRollover()) color = primary ? new Color(0, 94, 86) : new Color(218, 231, 231);
                g.setColor(color); g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                if (isFocusOwner()) { g.setColor(primary ? Color.WHITE : ACCENT); g.drawRoundRect(2, 2, getWidth()-5, getHeight()-5, 10, 10); }
                g.dispose(); super.paintComponent(graphics);
            }
        };
        b.setForeground(primary ? Color.WHITE : INK); b.setFont(font(13, Font.BOLD));
        b.setContentAreaFilled(false); b.setBorder(new EmptyBorder(10, 15, 10, 15));
        b.setFocusPainted(false); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
    public static void styleTable(JTable t) {
        t.setRowHeight(38); t.setFont(font(13, Font.PLAIN)); t.setForeground(INK);
        t.setBackground(CARD); t.setSelectionBackground(LIGHT); t.setSelectionForeground(INK);
        t.setGridColor(LINE); t.setShowVerticalLines(false); t.setFillsViewportHeight(true);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setIntercellSpacing(new Dimension(8, 1));
        t.getTableHeader().setFont(font(12, Font.BOLD));
        t.getTableHeader().setBackground(new Color(235, 241, 241)); t.getTableHeader().setForeground(MUTED);
        t.getTableHeader().setReorderingAllowed(false);
        t.getTableHeader().setPreferredSize(new Dimension(0, 33));
        t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                                     boolean focus, int row, int col) {
                super.getTableCellRendererComponent(table, value, selected, focus, row, col);
                setBorder(new EmptyBorder(0, 6, 0, 6)); setForeground(selected ? INK : textColor(value));
                if (!selected) setBackground(row % 2 == 0 ? CARD : new Color(249, 252, 251));
                return this;
            }
            private Color textColor(Object value) {
                String s = String.valueOf(value);
                return switch (s) { case "Haute", "En retard" -> RED; case "Normale", "En cours" -> AMBER; case "Terminée", "Basse" -> ACCENT; default -> INK; };
            }
        });
    }
    public static JScrollPane scroll(Component c) {
        JScrollPane s = new JScrollPane(c); s.setBorder(BorderFactory.createLineBorder(LINE));
        s.getViewport().setBackground(CARD); return s;
    }

    private static final class RoundedPanel extends JPanel {
        private final Color fill; private final int radius;
        RoundedPanel(LayoutManager manager, Color fill, int radius) {
            super(manager); this.fill = fill; this.radius = radius; setOpaque(false);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(fill); g.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
            g.setColor(LINE); g.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, radius, radius);
            g.dispose(); super.paintComponent(graphics);
        }
    }
}
