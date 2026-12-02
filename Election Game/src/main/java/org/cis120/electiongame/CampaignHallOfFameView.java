package org.cis120.electiongame;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

/** Five live collection records displayed in the Mahogany Breakfront. */
final class CampaignHallOfFameView extends JPanel {
    static final class Slot {
        final String category;
        final President card;
        final String value;

        Slot(String category, President card, String value) {
            this.category = category;
            this.card = card;
            this.value = value;
        }
    }

    private static final int[] CARD_CENTER = {198, 538, 878, 1218, 1558};
    private static final int[] PLAQUE_CENTER = {194, 538, 878, 1218, 1558};
    private static final int[] VALUE_SIZE = {25, 23, 25, 25, 23};
    private static final Color CATEGORY_INK = new Color(0x51271b);
    private static final Color VALUE_INK = new Color(0x312b1e);

    private final DeckCaseArt art;
    private final CampaignImageCache images;
    private final Slot[] slots;
    private final CardButton[] faces = new CardButton[CARD_CENTER.length];
    private final Rectangle cabinet = new Rectangle();
    private double scale;

    CampaignHallOfFameView(DeckCaseArt art, CampaignImageCache images, List<Slot> slots,
            Consumer<President> showDetail) {
        super(null);
        if (slots.size() != CARD_CENTER.length) {
            throw new IllegalArgumentException("The Hall of Fame requires five record slots.");
        }
        this.art = art;
        this.images = images;
        this.slots = slots.toArray(new Slot[0]);
        StringBuilder records = new StringBuilder();
        for (int i = 0; i < this.slots.length; i++) {
            Slot slot = this.slots[i];
            if (records.length() > 0) records.append(". ");
            records.append(description(slot));
            if (slot.card != null) {
                faces[i] = new CardButton(slot, showDetail);
                add(faces[i]);
            }
        }
        getAccessibleContext().setAccessibleName("Hall of Fame");
        getAccessibleContext().setAccessibleDescription(records.toString());
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    private static String description(Slot slot) {
        return slot.category + " · " + (slot.card == null ? "" : slot.card.getName() + " · ") + slot.value;
    }

    private int scaled(int units) {
        return (int) Math.round(units * scale);
    }

    @Override public void doLayout() {
        scale = Math.min(getWidth() / 1840.0, getHeight() / 742.0);
        cabinet.setBounds((int) Math.round((getWidth() - 1840 * scale) / 2 + 43 * scale),
                (int) Math.round((getHeight() - 742 * scale) / 2 + 31 * scale),
                scaled(1754), scaled(682));
        int maxWidth = scaled(278);
        int maxHeight = scaled(430);
        for (int i = 0; i < faces.length; i++) {
            CardButton face = faces[i];
            if (face == null) continue;
            face.image = images.getFitted(slots[i].card.getImageURL(), maxWidth, maxHeight);
            int width = face.image == null ? maxWidth : face.image.getIconWidth();
            int height = face.image == null ? scaled(370) : face.image.getIconHeight();
            face.setBounds(cabinet.x + scaled(CARD_CENTER[i]) - width / 2,
                    cabinet.y + scaled(482) - height, width, height);
        }
    }

    @Override public String getToolTipText(MouseEvent event) {
        if (scale <= 0) return null;
        double y = (event.getY() - cabinet.y) / scale;
        if (y < 575 || y > 656) return null;
        double x = (event.getX() - cabinet.x) / scale;
        for (int i = 0; i < slots.length; i++) {
            if (Math.abs(x - PLAQUE_CENTER[i]) <= 135) return description(slots[i]);
        }
        return null;
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        art.paintCase(graphics, getWidth(), getHeight());
        if (cabinet.isEmpty()) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            drawCabinetLayer(g, art.hallImage("hof_breakfront.png"));
            BufferedImage shadow = art.hallImage("hof_card_shadow.png");
            BufferedImage retainers = art.hallImage("hof_brass_retainers.png");
            Area occupied = new Area();
            for (int i = 0; i < faces.length; i++) {
                CardButton face = faces[i];
                if (face == null) continue;
                Rectangle r = face.getBounds();
                occupied.add(new Area(r));
                if (shadow != null) drawShadow(g, shadow, r);
                if (face.image != null) {
                    face.image.paintIcon(this, g, r.x, r.y);
                } else {
                    g.setColor(new Color(0xf3ead6));
                    g.fill(r);
                    drawLine(g, slots[i].card.getName(), GameFonts.titleFont(Math.max(1, scaled(24))),
                            VALUE_INK, r.x + r.width / 2, r.y + r.height / 2, r.width - scaled(12));
                }
                if (retainers != null) {
                    g.drawImage(retainers, cabinet.x + scaled(CARD_CENTER[i] - 73), cabinet.y + scaled(480),
                            scaled(retainers.getWidth()), scaled(retainers.getHeight()), this);
                }
            }
            drawGlass(g, occupied);
            for (int i = 0; i < slots.length; i++) drawPlaque(g, i);
        } finally {
            g.dispose();
        }
    }

    private void drawCabinetLayer(Graphics2D g, BufferedImage image) {
        if (image != null) g.drawImage(image, cabinet.x, cabinet.y, cabinet.width, cabinet.height, this);
    }

    private void drawShadow(Graphics2D g, BufferedImage shadow, Rectangle face) {
        int x = face.x - scaled(8);
        int y = face.y - scaled(8);
        int width = face.width + scaled(20);
        int height = face.height + scaled(20);
        int cap = Math.min(scaled(24), Math.min(width, height) / 2);
        int[] dx = {x, x + cap, x + width - cap, x + width};
        int[] dy = {y, y + cap, y + height - cap, y + height};
        int[] sx = {0, 24, shadow.getWidth() - 24, shadow.getWidth()};
        int[] sy = {0, 24, shadow.getHeight() - 24, shadow.getHeight()};
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                g.drawImage(shadow, dx[col], dy[row], dx[col + 1], dy[row + 1],
                        sx[col], sy[row], sx[col + 1], sy[row + 1], this);
            }
        }
    }

    private void drawGlass(Graphics2D g, Area occupied) {
        BufferedImage glass = art.hallImage("hof_glass.png");
        if (glass == null) return;
        Area outside = new Area(cabinet);
        outside.subtract(occupied);
        Graphics2D reflections = (Graphics2D) g.create();
        try {
            reflections.clip(outside);
            drawCabinetLayer(reflections, glass);
        } finally {
            reflections.dispose();
        }
        if (occupied.isEmpty()) return;
        Graphics2D overCards = (Graphics2D) g.create();
        try {
            overCards.clip(occupied);
            overCards.setComposite(AlphaComposite.SrcOver.derive(0.13f));
            drawCabinetLayer(overCards, glass);
        } finally {
            overCards.dispose();
        }
    }

    private void drawPlaque(Graphics2D g, int i) {
        int center = cabinet.x + scaled(PLAQUE_CENTER[i]);
        drawLine(g, slots[i].category, GameFonts.titleFont((float) (27 * scale)), CATEGORY_INK,
                center, cabinet.y + scaled(601), scaled(265));
        Font valueFont = GameFonts.font(Font.BOLD, VALUE_SIZE[i]).deriveFont((float) (VALUE_SIZE[i] * scale));
        String value = slots[i].value;
        if (i == 1 && slots[i].card != null) {
            value = fitAcquisitionSource(value, g.getFontMetrics(valueFont), scaled(270));
        }
        drawLine(g, value, valueFont, VALUE_INK, center, cabinet.y + scaled(633), scaled(270));
    }

    private static String fitAcquisitionSource(String value, FontMetrics metrics, int maxWidth) {
        String separator = " · ";
        int split = value.indexOf(separator);
        if (split < 0 || metrics.stringWidth(value) <= maxWidth) return value;
        int sourceStart = split + separator.length();
        String visible = value;
        while (visible.length() > sourceStart && metrics.stringWidth(visible + "…") > maxWidth) {
            visible = visible.substring(0, visible.offsetByCodePoints(visible.length(), -1));
        }
        return visible.trim() + "…";
    }

    private static void drawLine(Graphics2D g, String text, Font font, Color ink,
            int centerX, int centerY, int maxWidth) {
        if (maxWidth <= 0) return;
        FontMetrics metrics = g.getFontMetrics(font);
        int width = metrics.stringWidth(text);
        if (width > maxWidth) {
            font = font.deriveFont(font.getSize2D() * maxWidth / width);
            metrics = g.getFontMetrics(font);
        }
        g.setFont(font);
        g.setColor(ink);
        g.drawString(text, centerX - metrics.stringWidth(text) / 2,
                centerY + (metrics.getAscent() - metrics.getDescent()) / 2);
    }

    /** This transparent button follows the printed face beneath the glass. */
    private static final class CardButton extends JButton {
        private ImageIcon image;

        CardButton(Slot slot, Consumer<President> open) {
            super(slot.card.getName());
            DeckCaseArt.plainButton(this);
            setRequestFocusEnabled(false);
            String detail = description(slot);
            setToolTipText(detail);
            getAccessibleContext().setAccessibleName(detail);
            getAccessibleContext().setAccessibleDescription("Open card details");
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0, false), "pressed");
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0, true), "released");
            addActionListener(e -> open.accept(slot.card));
            CardInspection.onRightClick(this, () -> doClick(0));
        }

        @Override protected void paintComponent(Graphics graphics) {
            if (ButtonFocus.isKeyboardFocused(this)) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setColor(DeckCaseArt.CREAM);
                    g.setStroke(new BasicStroke(2));
                    int w = getWidth();
                    int y = getHeight() - 4;
                    int tab = Math.max(6, w / 12);
                    g.drawLine(4, y, 4 + tab, y);
                    g.drawLine(w - 5 - tab, y, w - 5, y);
                } finally {
                    g.dispose();
                }
            }
        }
    }
}
