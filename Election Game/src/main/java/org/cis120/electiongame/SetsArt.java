package org.cis120.electiongame;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** The Brass Teller kit's measured panels, type and controls. */
final class SetsArt {
    static final Color CREAM = new Color(0xf7e8c9), INK = new Color(0x302b20);
    private static final Map<String, BufferedImage> images = new HashMap<>();

    static void paint(Graphics g, String path, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        if (!images.containsKey(path)) {
            URL url = RunElectionGameCombined.loadResourceURL("files/brass-teller/" + path + ".png");
            BufferedImage image = null;
            try {
                if (url != null) image = ImageIO.read(url);
            } catch (IOException problem) {
                System.err.println("Could not load Sets artwork " + path + ": " + problem);
            }
            images.put(path, image);
        }
        BufferedImage image = images.get(path);
        if (image != null) g.drawImage(image, x, y, w, h, null);
    }

    static Graphics2D graphics(Graphics g) {
        Graphics2D copy = (Graphics2D) g.create();
        copy.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        copy.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return copy;
    }

    static void text(Graphics g, String value, Font font, Color ink, int x, int y,
            int w, int h, boolean center) {
        if (w <= 0 || h <= 0 || value.isEmpty()) return;
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int width = fm.stringWidth(value);
        if (width > w) {
            g.setFont(font.deriveFont(Math.max(1f, font.getSize2D() * w / width)));
            fm = g.getFontMetrics();
        }
        g.setColor(ink);
        g.drawString(value, center ? x + (w - fm.stringWidth(value)) / 2 : x,
                y + (h - fm.getHeight()) / 2 + fm.getAscent());
    }

    static class Surface extends JPanel {
        final int designWidth, designHeight;
        Surface(int w, int h) {
            super(null);
            designWidth = w;
            designHeight = h;
            setOpaque(false);
        }
        int x(int n) { return (int)Math.round(n * getWidth() / (double)designWidth); }
        int y(int n) { return (int)Math.round(n * getHeight() / (double)designHeight); }
        int size(int n) { return Math.max(1, Math.min(x(n), y(n))); }
        Font title(int n) { return GameFonts.titleFont(size(n)); }
        Font body(int n, boolean bold) { return GameFonts.font(bold ? Font.BOLD : Font.PLAIN, size(n)); }
        void place(Component c, int left, int top, int w, int h) {
            c.setBounds(x(left), y(top), x(left + w) - x(left), y(top + h) - y(top));
        }
        void art(Graphics g, String name, int left, int top, int w, int h) {
            SetsArt.paint(g, name, x(left), y(top), x(w), y(h));
        }
        void line(Graphics g, String value, Font font, Color ink, int left, int top, int w, int h, boolean center) {
            text(g, value, font, ink, x(left), y(top), x(w), y(h), center);
        }
    }

    static class Button extends JButton {
        private final boolean plank;
        Button(String label, boolean plank, Runnable action) {
            super(label);
            this.plank = plank;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            addActionListener(e -> action.run());
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = graphics(graphics);
            try {
                ButtonModel m = getModel();
                String state = !isEnabled() ? "Disabled" : m.isPressed() && m.isArmed() ? "Pressed"
                        : ButtonFocus.isHighlighted(this) ? "Hover" : "Idle";
                String kind = isSelected() ? "Open" : "Closed";
                String path = plank ? "Category tabs/" + kind + " - " : "Actions/";
                int w = getWidth(), h = getHeight();
                SetsArt.paint(g, "Controls/" + path + state, 0, 0, w, h);
                int left = plank ? w * 53 / 324 : w / 12;
                if (plank) SetsArt.paint(g, "Controls/Category tabs/Caret - " + kind,
                        w * 27 / 324, h * 3 / 8, h / 4, h / 4);
                text(g, getText(), GameFonts.titleFont(Math.max(1,h * (plank ? .50f : .52f))),
                        isEnabled() ? CREAM : new Color(0xbec4c0), left, m.isPressed() ? 1 : 0,
                        w - left - (plank ? 8 : left), h, !plank);
                if (ButtonFocus.isKeyboardFocused(this)) SetsArt.paint(g,"Controls/Keyboard focus",0,0,w,h);
            } finally { g.dispose(); }
        }
    }

    static JScrollPane scroll(JComponent view) {
        JScrollPane pane = new JScrollPane(view, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        pane.setBorder(null);
        pane.setOpaque(false);
        pane.getViewport().setOpaque(false);
        JScrollBar bar = pane.getVerticalScrollBar();
        bar.setOpaque(false);
        bar.setUI(new BasicScrollBarUI() {
            private JButton noArrow() {
                JButton button = new JButton();
                button.setPreferredSize(new Dimension(0,0));
                return button;
            }
            @Override protected JButton createDecreaseButton(int orientation) { return noArrow(); }
            @Override protected JButton createIncreaseButton(int orientation) { return noArrow(); }
            @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
                SetsArt.paint(g,"Controls/Scroll/Track",r.x,r.y,r.width,r.height);
            }
            @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
                String face = isDragging ? "Thumb pressed" : isThumbRollover() ? "Thumb hover" : "Thumb";
                int inset = Math.max(1,r.width/5);
                SetsArt.paint(g,"Controls/Scroll/"+face,r.x+inset,r.y,r.width-2*inset,r.height);
            }
        });
        return pane;
    }
}
