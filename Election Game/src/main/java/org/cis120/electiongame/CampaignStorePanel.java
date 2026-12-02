package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntSupplier;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JViewport;

/** The illustrated Store and its scoped pack pickers share the same display and browse controls. */
final class CampaignStorePanel extends JPanel {
    private static final int WIDTH = 1844;
    private static final int HEIGHT = 812;
    private static final int TILE_WIDTH = 568;
    private static final int TILE_GAP = 34;
    private static final int VISIBLE_TILES = 3;
    private static final int SUBMENU_RANGE_X = 1408;
    private static final int STATE_PICKER_X = 1235;
    private static final Color INK = new Color(0x1C303C);
    private static final Color CREAM = new Color(0xFFF5E3);
    private static final Color GOLD = new Color(0xEDCF90);
    private static final Color MUTED = new Color(0x405048);
    private static final Color LIGHT_PAPER = new Color(0xEEE5CA);
    private static final Color NAVY = new Color(0x153040);

    static final class Entry {
        final String name;
        final String asset;
        final int cards;
        final String rating;
        final String priceLabel;
        final int cost;
        final String formattedCost;
        final String detail;
        final String actionLabel;
        final boolean available;
        final Runnable action;
        final boolean family;

        Entry(String name, String asset, int cards, double minimum, double maximum, String priceLabel,
                int cost, String detail, String actionLabel, boolean available, Runnable action) {
            this.name = name;
            this.asset = asset;
            this.cards = cards;
            this.rating = ratingText(minimum) + "–" + ratingText(maximum);
            this.priceLabel = priceLabel == null || priceLabel.isEmpty() ? "Pack price" : priceLabel;
            this.cost = cost;
            this.formattedCost = priceNumber(cost);
            this.detail = detail;
            this.actionLabel = actionLabel;
            this.available = available;
            this.action = action;
            family = !"Open Pack".equals(actionLabel);
        }

        private static String ratingText(double rating) {
            return String.format(Locale.ROOT, rating == Math.round(rating * 10) / 10.0 ? "%.1f" : "%.2f", rating);
        }

        String contents() {
            return cards + (cards == 1 ? " candidate" : " candidates");
        }
    }

    static final class Art {
        private final Map<String, BufferedImage> images = new HashMap<>();
        private final Function<String, URL> findResource;

        private final CampaignImageCache covers;

        Art(Function<String, URL> findResource, CampaignImageCache covers) {
            this.findResource = findResource;
            this.covers = covers;
        }

        BufferedImage get(String name) {
            if (!images.containsKey(name)) {
                URL resource = findResource.apply("files/store/" + name);
                BufferedImage image = null;
                if (resource != null) {
                    try {
                        image = prepareForDrawing(ImageIO.read(resource));
                    } catch (IOException e) {
                        System.err.println("Could not open Store image " + name + ": " + e.getMessage());
                    }
                }
                images.put(name, image);
            }
            return images.get(name);
        }

        private static BufferedImage prepareForDrawing(BufferedImage source) {
            if (source == null || source.getType() == BufferedImage.TYPE_INT_ARGB_PRE) return source;
            // Convert PNGs once; Java2D can scale and blend these pixels directly on later repaints.
            BufferedImage image = new BufferedImage(source.getWidth(), source.getHeight(),
                    BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = image.createGraphics();
            try {
                g.drawImage(source, 0, 0, null);
            } finally {
                g.dispose();
            }
            return image;
        }
    }

    private final Art art;
    private final String heading;
    private final String note;
    private final List<Entry> entries;
    private final IntSupplier balance;
    private final List<JButton> tiles = new ArrayList<>();
    private final JPanel packStrip = new JPanel(null);
    private final JScrollPane shelf = new JScrollPane(packStrip, JScrollPane.VERTICAL_SCROLLBAR_NEVER,
            JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
    private final JButton open;
    private final JButton back;
    private final JComboBox<String> jump;
    private final JLabel rangeLabel = new JLabel();
    private int selected;
    private int shelfStep;
    private Double returnPosition;
    private int firstVisible;
    private int lastVisible;
    private double scale = 1.0;
    private int left;
    private boolean updatingJump;

    CampaignStorePanel(Art art, String heading, String note, List<Entry> entries, IntSupplier balance,
            Runnable backAction, List<String> jumpChoices, Runnable buttonSound) {
        super(null);
        this.art = art;
        this.heading = heading;
        this.note = note;
        this.entries = new ArrayList<>(entries);
        this.balance = balance;
        setOpaque(false);
        getAccessibleContext().setAccessibleName(heading);
        open = MatchedWalnutArt.action("Open Pack", 336, 97);
        open.addActionListener(e -> {
            Entry entry = selectedEntry();
            if (entry != null && canUse(entry)) {
                buttonSound.run();
                entry.action.run();
            }
        });
        add(open);
        rangeLabel.setForeground(MUTED);
        rangeLabel.setHorizontalAlignment(JLabel.RIGHT);
        add(rangeLabel);

        packStrip.setOpaque(false);
        shelf.setOpaque(false);
        shelf.setBorder(BorderFactory.createEmptyBorder());
        shelf.getViewport().setOpaque(false);
        shelf.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        shelf.getViewport().addChangeListener(e -> updateVisibleRange());
        JScrollBar scrollbar = shelf.getHorizontalScrollBar();
        GameScrollBarUI.useTrackOnly(scrollbar);
        scrollbar.setFocusable(true);
        scrollbar.getAccessibleContext().setAccessibleName("Scroll through packs");
        add(shelf);

        for (int i = 0; i < this.entries.size(); i++) {
            final int index = i;
            Entry choice = this.entries.get(i);
            JButton tile = new PackTile(index, choice);
            tile.setText(choice.name);
            tile.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent event) {
                    revealTile(index);
                }
            });
            tile.addActionListener(e -> {
                buttonSound.run();
                selectEntry(index);
            });
            tiles.add(tile);
            describeTile(index);
            packStrip.add(tile);
        }
        back = backAction == null ? null : MatchedWalnutArt.action("Back to Store", 220, 48);
        if (back != null) {
            back.addActionListener(e -> {
                buttonSound.run();
                backAction.run();
            });
            add(back);
        }
        jump = jumpChoices.isEmpty() || jumpChoices.size() != entries.size() ? null
                : new JComboBox<>(jumpChoices.toArray(new String[0]));
        if (jump != null) {
            jump.getAccessibleContext().setAccessibleName("Jump to state");
            jump.setToolTipText("Jump to state");
            jump.addActionListener(e -> {
                if (!updatingJump) {
                    int index = jump.getSelectedIndex();
                    selectEntry(index);
                    revealTile(index);
                }
            });
            add(jump);
        }
        refreshSelection();
    }

    private void selectEntry(int index) {
        if (index < 0 || index >= entries.size()) return;
        int previous = selected;
        selected = index;
        if (previous != selected) {
            describeTile(previous);
            describeTile(selected);
        }
        refreshSelection();
    }

    private void describeTile(int index) {
        String price = entries.get(index).formattedCost + " Political Capital";
        tiles.get(index).getAccessibleContext().setAccessibleDescription(
                index == selected ? "Selected. " + price : price);
    }

    private void revealTile(int index) {
        if (index >= 0 && index < tiles.size()) {
            packStrip.scrollRectToVisible(tiles.get(index).getBounds());
        }
    }

    private void updateVisibleRange() {
        Rectangle visible = shelf.getViewport().getViewRect();
        int first = -1;
        int last = -1;
        // Tiles are equally spaced. Only test candidates inside the viewport, including partial tiles.
        int step = Math.max(1, shelfStep);
        int from = Math.max(0, visible.x / step);
        int through = Math.min(tiles.size() - 1, (visible.x + visible.width - 1) / step);
        for (int i = from; i <= through; i++) {
            if (visible.intersects(tiles.get(i).getBounds())) {
                if (first < 0) first = i + 1;
                last = i + 1;
            }
        }
        if (first != firstVisible || last != lastVisible) {
            firstVisible = first;
            lastVisible = last;
            rangeLabel.setText(first < 0 ? entries.size() + " packs" : first + "–" + last + " of " + entries.size());
        }
    }

    private Entry selectedEntry() {
        return entries.isEmpty() ? null : entries.get(selected);
    }

    void restoreBrowsingFrom(CampaignStorePanel previous) {
        Entry choice = previous.selectedEntry();
        if (choice == null || entries.isEmpty()) return;
        int index = Math.min(previous.selected, entries.size() - 1);
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).name.equals(choice.name)) {
                index = i;
                break;
            }
        }
        selectEntry(index);
        if (previous.shelfStep > 0) {
            returnPosition = (double) previous.shelf.getViewport().getViewPosition().x / previous.shelfStep;
            revalidate();
        }
    }

    private boolean canUse(Entry entry) {
        return entry.available && (entry.family || balance.getAsInt() >= entry.cost);
    }

    private void refreshSelection() {
        Entry entry = selectedEntry();
        open.setVisible(entry != null);
        if (entry != null) {
            open.setText(entry.actionLabel);
            open.setEnabled(canUse(entry));
            String status = availability(entry);
            open.setToolTipText(status.isEmpty() ? null : status);
            String description = entry.name + ", " + entry.contents() + ", rating " + entry.rating
                    + ", " + entry.priceLabel + " " + entry.formattedCost + " Political Capital";
            if (entry.detail != null && !entry.detail.isEmpty()) description += ". " + entry.detail;
            if (!status.isEmpty()) description += ". " + status + (entry.available ? " Political Capital" : "");
            getAccessibleContext().setAccessibleDescription(description);
            open.getAccessibleContext().setAccessibleDescription(description);
        }
        if (jump != null && jump.getSelectedIndex() != selected) {
            updatingJump = true;
            jump.setSelectedIndex(selected);
            updatingJump = false;
        }
        repaint();
    }

    private String availability(Entry entry) {
        if (!entry.available) return "Currently unavailable";
        int shortfall = entry.cost - balance.getAsInt();
        if (!entry.family && shortfall > 0) return "Need " + priceNumber(shortfall) + " more";
        return "";
    }

    @Override public Dimension getPreferredSize() {
        return new Dimension(0, 292);
    }

    @Override public void doLayout() {
        scale = Math.max(0.1, Math.min(getWidth() / (double) WIDTH, getHeight() / (double) HEIGHT));
        left = (getWidth() - px(WIDTH)) / 2;
        placeAction(open, 1375, 415, 336, 97);
        rangeLabel.setFont(body(Font.BOLD, 22, 12));
        place(rangeLabel, back == null ? 1646 : SUBMENU_RANGE_X, 595, 160, 39);
        if (back != null) placeAction(back, 1588, 594, 220, 48);
        layoutShelf();
        if (jump != null) {
            jump.setFont(body(Font.BOLD, 21, 12));
            place(jump, STATE_PICKER_X, 597, 149, 42);
        }
    }

    private void layoutShelf() {
        JViewport viewport = shelf.getViewport();
        double oldPosition = shelfStep == 0 ? 0.0 : (double) viewport.getViewPosition().x / shelfStep;
        if (returnPosition != null) {
            oldPosition = returnPosition;
            returnPosition = null;
        }
        int tileWidth = px(TILE_WIDTH);
        int gap = px(TILE_GAP);
        shelfStep = tileWidth + gap;
        int extent = VISIBLE_TILES * shelfStep - gap;
        int stripWidth = Math.max(extent, tiles.size() * shelfStep - gap);
        int tileHeight = px(126);
        int stripHeight = px(132);
        int barHeight = Math.max(10, px(22));
        JScrollBar bar = shelf.getHorizontalScrollBar();
        bar.setPreferredSize(new Dimension(1, barHeight));
        bar.setUnitIncrement(Math.max(8, shelfStep / 6));
        bar.setBlockIncrement(extent - tileWidth / 2);
        packStrip.setPreferredSize(new Dimension(stripWidth, stripHeight));
        for (int i = 0; i < tiles.size(); i++) {
            tiles.get(i).setBounds(i * shelfStep, 0, tileWidth, tileHeight);
        }
        shelf.setBounds(left + px(36), px(649), extent, stripHeight + (stripWidth > extent ? barHeight : 0));
        shelf.doLayout();
        viewport.doLayout();
        int scrollX = Math.min(stripWidth - extent, (int) Math.round(oldPosition * shelfStep));
        viewport.setViewPosition(new Point(scrollX, 0));
        updateVisibleRange();
    }

    private void placeAction(JButton button, int x, int y, int width, int height) {
        place(button, x, y, width, height);
        Dimension size = button.getSize();
        if (!size.equals(button.getPreferredSize())) button.setPreferredSize(size);
    }

    private void place(java.awt.Component c, int x, int y, int w, int h) {
        c.setBounds(left + px(x), px(y), px(w), px(h));
    }

    private int px(double distance) {
        return (int) Math.round(distance * scale);
    }

    private Font title(int size, int minimum) {
        return GameFonts.titleFont(Math.max(px(size), minimum));
    }

    private Font body(int style, int size, int minimum) {
        return GameFonts.font(style, Math.max(px(size), minimum));
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            prepare(g);
            g.translate(left, 0);
            boolean main = "Store".equals(heading);
            boolean sign = draw(g, main ? "awning.png" : "awning-blank.png", 360, 0, 1124, 81);
            if (!main || !sign) {
                drawCentered(g, heading, title(40, 15), INK, px(386), px(1072), px(54));
            }
            if (!draw(g, "cabinet.png", 18, 70, 1808, 522)) {
                g.setColor(NAVY);
                g.fillRoundRect(px(34), px(86), px(1776), px(490), px(12), px(12));
            }
            Entry entry = selectedEntry();
            if (entry != null) {
                paintFeatured(g, entry);
            } else {
                drawCentered(g, "No packs available", title(42, 16), CREAM, px(802), px(910), px(300));
            }
            label(g, "Browse packs", title(40, 16), INK, 38, 618, 246);
            if (!note.isEmpty()) {
                int firstControlX = jump == null ? SUBMENU_RANGE_X : STATE_PICKER_X;
                label(g, note, body(Font.BOLD, 21, 11), MUTED, 292, 618, firstControlX - 292 - 20);
            } else {
                draw(g, "browse-heading-rule.png", 293, 618, 1330, 2);
            }
        } finally {
            g.dispose();
        }
    }

    private void paintFeatured(Graphics2D g, Entry entry) {
        imageFit(g, entry.asset, px(204), px(103), px(327), px(416));
        label(g, entry.name, title(88, 24), CREAM, 812, 168, 910);
        draw(g, "detail-diamond-rule.png", 813, 230, 899, 11);
        label(g, "CONTENTS", body(Font.BOLD, 22, 10), GOLD, 812, 275, 410);
        label(g, "CANDIDATE RATING", body(Font.BOLD, 22, 10), GOLD, 1232, 275, 465);
        label(g, entry.contents(), title(49, 16), CREAM, 812, 327, 410);
        label(g, entry.rating, title(49, 16), CREAM, 1232, 327, 465);
        if (entry.detail != null && !entry.detail.isEmpty()) {
            label(g, entry.detail, body(Font.PLAIN, 22, 12), GOLD, 812, 363, 897);
        }
        draw(g, "detail-plain-rule.png", 813, 383, 899, 2);
        label(g, entry.priceLabel.toUpperCase(Locale.ROOT), body(Font.BOLD, 22, 10), GOLD, 812, 429, 545);
        drawPrice(g, entry.formattedCost, body(Font.BOLD, 51, 16), CREAM,
                px(812), px(490), px(42), "pc-hero.png");
        String status = availability(entry);
        if (!status.isEmpty()) {
            Font font = body(Font.BOLD, 20, 11);
            int x = px(812);
            int center = px(529);
            label(g, status, font, GOLD, 812, 529, 545);
            if (entry.available) {
                int icon = Math.max(8, px(18));
                x += g.getFontMetrics(font).stringWidth(status) + px(7);
                moneyIcon(g, "pc-tile.png", x, center - icon / 2, icon);
            }
        }
    }

    private void paintTile(Graphics2D g, Entry entry, boolean selectedTile, int width) {
        imageFit(g, entry.asset, px(20), px(8), px(85), px(108));
        int start = px(143);
        int room = tileTitleWidth(width, selectedTile);
        drawText(g, tileTitle(entry), title(35, 14), selectedTile ? CREAM : INK, start, room, px(45), false);
        drawPrice(g, entry.formattedCost, body(Font.BOLD, 24, 12),
                selectedTile ? GOLD : MUTED, start, px(88), px(23), "pc-tile.png");
        if (selectedTile) draw(g, "tile-check.png", 516, 19, 29, 29);
    }

    private int tileTitleWidth(int width, boolean selectedTile) {
        return width - px(143) - px(selectedTile ? 61 : 20);
    }

    private String tileTitle(Entry entry) {
        if (back != null) {
            for (String suffix : new String[] { " Prospect Pack", " Campaign Trail Pack", " Star Pack" }) {
                if (entry.name.endsWith(suffix)) {
                    return entry.name.substring(0, entry.name.length() - suffix.length());
                }
            }
        }
        return entry.name;
    }

    private void drawPrice(Graphics2D g, String text, Font font, Color ink, int x, int center, int icon, String symbol) {
        drawText(g, text, font, ink, x, Integer.MAX_VALUE, center, false);
        int after = x + g.getFontMetrics().stringWidth(text) + Math.max(3, px(10));
        moneyIcon(g, symbol, after, center - icon / 2, icon);
    }

    private static String priceNumber(int amount) {
        return String.format(Locale.US, "%,d", amount);
    }

    private void moneyIcon(Graphics2D g, String name, int x, int y, int diameter) {
        BufferedImage pin = art.get(name);
        if (pin != null) {
            g.drawImage(pin, x, y, diameter, diameter, null);
        } else {
            drawText(g, "PC", body(Font.BOLD, 21, 10), GOLD, x, 50, y + diameter / 2, false);
        }
    }

    private void label(Graphics2D g, String text, Font font, Color color, int x, int center, int width) {
        drawText(g, text, font, color, px(x), px(width), px(center), false);
    }

    private static void drawCentered(Graphics2D g, String text, Font font, Color color, int x, int width, int center) {
        drawText(g, text, font, color, x, width, center, true);
    }

    private static void drawText(Graphics2D g, String text, Font font, Color color, int x, int width,
            int center, boolean centered) {
        if (width <= 0 || text.isEmpty()) return;
        FontMetrics metrics = g.getFontMetrics(font);
        if (metrics.stringWidth(text) > width) {
            float fitted = Math.max(10f, font.getSize2D() * width / metrics.stringWidth(text));
            font = font.deriveFont(fitted);
            metrics = g.getFontMetrics(font);
            while (fitted > 10f && metrics.stringWidth(text) > width) {
                fitted = Math.max(10f, fitted - 1f);
                font = font.deriveFont(fitted);
                metrics = g.getFontMetrics(font);
            }
        }
        if (metrics.stringWidth(text) > width) {
            int end = text.length();
            while (end > 0 && metrics.stringWidth(text.substring(0, end) + "…") > width) end--;
            text = text.substring(0, end) + "…";
        }
        g.setFont(font);
        g.setColor(color);
        int start = centered ? x + (width - metrics.stringWidth(text)) / 2 : x;
        g.drawString(text, start, center + (metrics.getAscent() - metrics.getDescent()) / 2);
    }

    private boolean draw(Graphics2D g, String name, int x, int y, int w, int h) {
        BufferedImage image = art.get(name);
        if (image == null) return false;
        g.drawImage(image, px(x), px(y), px(w), px(h), null);
        return true;
    }

    private void imageFit(Graphics2D g, String name, int x, int y, int w, int h) {
        double density = Math.max(1d, Math.max(g.getTransform().getScaleX(), g.getTransform().getScaleY()));
        ImageIcon image = art.covers.getFitted("files/store/" + name,
                (int) Math.ceil(w * density), (int) Math.ceil(h * density));
        if (image == null) return;
        int width = Math.min(w, (int) Math.round(image.getIconWidth() / density));
        int height = Math.min(h, (int) Math.round(image.getIconHeight() / density));
        g.drawImage(image.getImage(), x + (w - width) / 2, y + (h - height) / 2, width, height, null);
    }

    private static void prepare(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    private final class PackTile extends JButton {
        private final int index;
        private final Entry entry;

        PackTile(int index, Entry entry) {
            this.index = index;
            this.entry = entry;
            javax.swing.ToolTipManager.sharedInstance().registerComponent(this);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setRolloverEnabled(true);
        }

        @Override public String getToolTipText() {
            if (entry == null || getWidth() <= 0) return null;
            String caption = tileTitle(entry);
            boolean clipped = getFontMetrics(title(35, 14).deriveFont(10f)).stringWidth(caption)
                    > tileTitleWidth(getWidth(), index == selected);
            return clipped || !caption.equals(entry.name) ? entry.name : null;
        }

        private String state() {
            if (index == selected) return "selected";
            if (!isEnabled()) return "disabled";
            if (getModel().isArmed() && getModel().isPressed()) return "pressed";
            if (ButtonFocus.isHighlighted(this)) return "hover";
            return "normal";
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                prepare(g);
                BufferedImage plate = art.get("tile-" + state() + ".png");
                if (plate != null) {
                    g.drawImage(plate, 0, 0, getWidth(), getHeight(), null);
                } else {
                    g.setColor(index == selected ? NAVY : LIGHT_PAPER);
                    g.fillRect(0, 0, getWidth(), getHeight());
                }
                paintTile(g, entry, index == selected, getWidth());
            } finally {
                g.dispose();
            }
        }
    }
}
