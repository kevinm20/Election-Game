package org.cis120.electiongame;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.net.URL;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JLabel;

/** The three printed stocks in the walnut tray on the far side of the table. */
final class DealerTray {
    enum Kind {
        ELECTION("election-back.png", 19), CANDIDATE("aicard.PNG", 124), POLICY("policy-back.png", 229);

        final String filename;
        final int cardX;

        Kind(String filename, int cardX) {
            this.filename = filename;
            this.cardX = cardX;
        }
    }

    private static final int TRAY_WIDTH = 339, TRAY_HEIGHT = 165;
    private final CpuTableDeal table;
    private final ImageIcon original = load("dealer-tray.png");
    private final ImageIcon[] backs = new ImageIcon[Kind.values().length];
    private ImageIcon scaled;

    DealerTray(CpuTableDeal table) {
        this.table = table;
        for (Kind kind : Kind.values()) {
            ImageIcon source = load(kind.filename);
            if (source != null) {
                backs[kind.ordinal()] = new ImageIcon(source.getImage().getScaledInstance(
                        324, 432, Image.SCALE_AREA_AVERAGING));
            }
        }
    }

    private static ImageIcon load(String filename) {
        URL url = RunElectionGameCombined.loadResourceURL("files/" + filename);
        return url == null ? null : new ImageIcon(url);
    }

    ImageIcon back(Kind kind) {
        return backs[kind.ordinal()];
    }

    private Component panel(String direction) {
        return table.getLayout() instanceof BorderLayout
                ? ((BorderLayout) table.getLayout()).getLayoutComponent(direction) : null;
    }

    /** Visible ink on the far hand, including the gaps between its backs. */
    Rectangle opponentHandBounds() {
        Component north = panel(BorderLayout.NORTH);
        Rectangle result = new Rectangle();
        if (!(north instanceof Container)) return result;
        for (Component child : ((Container) north).getComponents()) {
            if (!(child instanceof JLabel) || !child.isVisible()) continue;
            JLabel label = (JLabel) child;
            Icon icon = label.getIcon();
            if (icon == null || label.getWidth() <= 0 || label.getHeight() <= 0) continue;
            Rectangle r = table.iconBounds(label, icon);
            result = result.isEmpty() ? r : result.union(r);
        }
        return result;
    }

    private Rectangle bounds() {
        int tw = table.getWidth(), th = table.getHeight();
        if (tw <= 0 || th <= 0) return new Rectangle();
        double reference = tw / 1920.0;
        int pad = Math.max(2, (int) Math.round(7 * reference));
        Component north = panel(BorderLayout.NORTH), board = panel(BorderLayout.CENTER);
        Component east = panel(BorderLayout.EAST);
        int left = (int) Math.round(1177 * reference);
        int right = Math.min((int) Math.round(1690 * reference),
                east == null || east.getWidth() == 0 ? tw : east.getX());
        int handHeight = (int) Math.round(96 * reference);
        int northHeight = north == null || north.getHeight() == 0 ? handHeight + 2 * pad : north.getHeight();
        if (north instanceof Container && ((Container) north).getLayout() instanceof FlowLayout
                && ((Container) north).getComponentCount() > 0) {
            Component first = ((Container) north).getComponent(0);
            if (first instanceof JLabel && ((JLabel) first).getIcon() != null) {
                Icon icon = ((JLabel) first).getIcon();
                handHeight = icon.getIconHeight();
                int gap = ((FlowLayout) ((Container) north).getLayout()).getHgap();
                // Keep the stock in place after the CPU plays a candidate or the campaign changes hand size.
                int fullHand = Math.max(5, ((Container) north).getComponentCount());
                int railWidth = fullHand * icon.getIconWidth() + (fullHand - 1) * gap;
                left = Math.max(left, (tw + railWidth) / 2 + pad);
            }
        }

        // The far rack starts about 2.58 small-back heights above the board center:
        // half a candidate face, the 46% rack and its 6.5% gap.
        int floor = board == null || board.getHeight() == 0
                ? (int) Math.round(205 * th / 1200.0)
                : Math.max(northHeight, board.getY() + board.getHeight() / 2 - (int) Math.ceil(2.60 * handHeight));
        if (right - left < TRAY_WIDTH * reference / 3) {
            // A manually narrowed window may leave only the wing directly above the controls.
            right = tw - pad;
            floor = Math.min(floor, northHeight);
        }
        double scale = Math.max(0, Math.min(reference,
                Math.min((right - left) / (double) TRAY_WIDTH, (floor - 2 * pad) / (double) TRAY_HEIGHT)));
        int w = (int) Math.round(TRAY_WIDTH * scale), h = (int) Math.round(TRAY_HEIGHT * scale);
        int y = Math.max(pad, Math.min((int) Math.round(29 * reference), floor - pad - h));
        return new Rectangle(left, y, w, h);
    }

    Rectangle origin(Kind kind) {
        if (original == null || back(kind) == null) return new Rectangle();
        Rectangle r = bounds();
        if (r.isEmpty()) return new Rectangle();
        return new Rectangle(r.x + (int) Math.round(r.width * kind.cardX / (double) TRAY_WIDTH),
                r.y + (int) Math.round(r.height * 16.0 / TRAY_HEIGHT),
                Math.max(1, (int) Math.round(r.width * 87.0 / TRAY_WIDTH)),
                Math.max(1, (int) Math.round(r.height * 116.0 / TRAY_HEIGHT)));
    }

    void paint(Graphics graphics) {
        if (original == null) return;
        Rectangle r = bounds();
        if (r.isEmpty() || !graphics.hitClip(r.x, r.y, r.width, r.height)) return;
        Graphics2D g = (Graphics2D) graphics;
        int w = Math.max(1, (int) Math.round(r.width * Math.abs(g.getTransform().getScaleX())));
        int h = Math.max(1, (int) Math.round(r.height * Math.abs(g.getTransform().getScaleY())));
        if (scaled == null || scaled.getIconWidth() != w || scaled.getIconHeight() != h) {
            scaled = new ImageIcon(original.getImage().getScaledInstance(w, h, Image.SCALE_AREA_AVERAGING));
        }
        g.drawImage(scaled.getImage(), r.x, r.y, r.width, r.height, table);
    }
}
