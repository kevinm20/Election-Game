package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** Native controls and live ink on one half of the approved ledger. */
class LeaguePage extends JPanel {
    static final int PAGE_WIDTH = 896;
    static final int PAGE_HEIGHT = 666;
    static final Color INK = new Color(0x263544);
    static final Color BODY = new Color(0x43382E);
    static final Color MUTED = new Color(0x685947);
    static final Color ACCENT = new Color(0x873F2E);
    static final Color GREEN = new Color(0x304E40);
    private static final Color RULE = new Color(0x988265);
    private static final ImageIcon BOOK = LeagueMenu.art("season-ledger.png");
    private final int origin;
    private final List<Item> items = new ArrayList<>();
    private final List<Rectangle> rules = new ArrayList<>();
    private Rectangle track;
    private double filled;
    private BufferedImage paper;

    LeaguePage(boolean right) {
        super(null);
        origin = right ? PAGE_WIDTH : 0;
        setOpaque(false);
    }

    static Font title(int size) { return GameFonts.titleFont(size); }
    static Font body(int size) { return GameFonts.font(Font.PLAIN, size); }
    static Font bold(int size) { return GameFonts.font(Font.BOLD, size); }

    void heading(String name) {
        int start = origin == 0 ? 105 : 980;
        int end = origin == 0 ? 792 : 1688;
        getAccessibleContext().setAccessibleName(name);
        text(name, start, 78, end - start, title(52), INK, SwingConstants.LEFT);
        rules.add(new Rectangle(start - origin, 115, end - start, 2));
        rule(start, end, 120);
    }

    void rule(int x1, int x2, int y) {
        rules.add(new Rectangle(x1 - origin, y, x2 - x1, 1));
    }

    void progress(int x, int y, int width, int height, int owned, int target) {
        track = new Rectangle(x - origin, y, width, height);
        filled = target > 0 ? Math.min(1.0, Math.max(0, owned) / (double) target) : 0;
    }

    void text(String value, int x, int centerY, int width, Font font, Color ink, int align) {
        InkLabel label = new InkLabel(value, align);
        label.setForeground(ink);
        int height = Math.round(font.getSize2D() * 1.36f);
        addItem(label, x, centerY - height / 2, width, height, font);
    }

    void amount(long value, int x, int centerY, int width, int fontPixels, int pinPixels) {
        JLabel label = new JLabel();
        label.setForeground(INK);
        Item item = addItem(label, x, centerY - 22, width, 44, bold(fontPixels));
        item.amount = value;
        item.pinPixels = pinPixels;
    }

    void clearEntries() {
        removeAll();
        items.clear();
        rules.clear();
        track = null;
        paper = null;
    }

    void illustration(ImageIcon icon, int x, int y, int width, int height) {
        if (icon == null) return;
        JComponent image = new JComponent() {
            @Override protected void paintComponent(Graphics graphics) {
                double scale = Math.min(getWidth() / (double) icon.getIconWidth(),
                        getHeight() / (double) icon.getIconHeight());
                int w = (int) Math.round(icon.getIconWidth() * scale);
                int h = (int) Math.round(icon.getIconHeight() * scale);
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(icon.getImage(), (getWidth()-w)/2, (getHeight()-h)/2, w, h, this);
                } finally { g.dispose(); }
            }
        };
        addItem(image, x, y, width, height, body(12));
    }

    void control(JButton button, int x, int y, int width, int height, int fontSize) {
        addItem(button, x, y, width, height, bold(fontSize));
    }

    private Item addItem(JComponent component, int x, int y, int width, int height, Font font) {
        Item item = new Item(component, new Rectangle(x - origin, y, width, height), font);
        if (component instanceof JButton) {
            component.addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    scrollRectToVisible(component.getBounds());
                }
            });
        }
        items.add(item);
        add(component);
        return item;
    }

    @Override
    public void doLayout() {
        double sx = getWidth() / (double) PAGE_WIDTH;
        double sy = getHeight() / (double) PAGE_HEIGHT;
        float scale = (float) Math.min(sx, sy);
        if (scale <= 0) return;
        for (Item item : items) {
            Rectangle r = item.bounds;
            int w = (int) Math.round(r.width * sx);
            int h = (int) Math.round(r.height * sy);
            JComponent c = item.component;
            c.setFont(item.font.deriveFont(Math.max(1f, item.font.getSize2D() * scale)));
            if (c instanceof JButton) {
                Dimension size = new Dimension(w, h);
                if (!size.equals(c.getPreferredSize())) c.setPreferredSize(size);
            } else if (item.pinPixels > 0) {
                int pin = Math.max(1, Math.round(item.pinPixels * scale));
                int gap = Math.max(1, Math.round(7 * scale));
                if (item.lastPin != pin || item.lastGap != gap) {
                    PoliticalCapitalDisplay.setAmount((JLabel) c, item.amount, pin, gap);
                    item.lastPin = pin;
                    item.lastGap = gap;
                }
            }
            c.setBounds((int) Math.round(r.x * sx), (int) Math.round(r.y * sy), w, h);
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (paper == null || paper.getWidth() != w || paper.getHeight() != h) {
            paper = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = paper.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                if (BOOK == null) {
                    g.setColor(new Color(0xF4E7CC));
                    g.fillRect(0, 0, w, h);
                } else {
                    g.drawImage(BOOK.getImage(), 0, 0, w, h, origin, 0, origin + PAGE_WIDTH, PAGE_HEIGHT, this);
                }
                g.scale(w / (double) PAGE_WIDTH, h / (double) PAGE_HEIGHT);
                g.setColor(RULE);
                for (Rectangle r : rules) g.fill(r);
                if (track != null) {
                    g.drawRect(track.x, track.y, track.width - 1, track.height - 1);
                    g.setColor(GREEN);
                    g.fillRect(track.x + 2, track.y + 2, (int) Math.round((track.width - 4) * filled), track.height - 4);
                }
            } finally {
                g.dispose();
            }
        }
        graphics.drawImage(paper, 0, 0, this);
    }

    private static final class Item {
        final JComponent component;
        final Rectangle bounds;
        final Font font;
        long amount;
        int pinPixels, lastPin, lastGap;
        Item(JComponent component, Rectangle bounds, Font font) {
            this.component = component;
            this.bounds = bounds;
            this.font = font;
        }
    }

    /** Place the visible ink at the reference midpoint while keeping the full text accessible. */
    private static final class InkLabel extends JLabel {
        InkLabel(String text, int alignment) {
            super(text, alignment);
            putClientProperty("html.disable", Boolean.TRUE);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (getText().isEmpty() || getWidth() <= 0) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                TextLayout line = new TextLayout(getText(), getFont(), g.getFontRenderContext());
                Rectangle2D bounds = line.getBounds();
                if (bounds.getWidth() > getWidth()) {
                    float size = (float) (getFont().getSize2D() * getWidth() / bounds.getWidth());
                    line = new TextLayout(getText(), getFont().deriveFont(size), g.getFontRenderContext());
                    bounds = line.getBounds();
                }
                double space = getWidth() - bounds.getWidth();
                int align = getHorizontalAlignment();
                double left = align == RIGHT ? space : align == CENTER ? space / 2 : 0;
                g.setColor(getForeground());
                line.draw(g, (float) (left - bounds.getX()), (float) (getHeight() / 2.0 - bounds.getCenterY()));
            } finally {
                g.dispose();
            }
        }
    }
}