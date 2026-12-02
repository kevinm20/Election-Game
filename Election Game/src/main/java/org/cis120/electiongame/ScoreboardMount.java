package org.cis120.electiongame;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.swing.ImageIcon;

/** The walnut shelf projects past the score panel onto the table, underneath the live controls. */
final class ScoreboardMount {
    private final ImageIcon shelf;
    private final BufferedImage shelfShadow;
    private final BufferedImage cabinetShadow;
    private ImageIcon scaledShelf;

    ScoreboardMount(ImageIcon shelf, ImageIcon cabinet) {
        this.shelf = shelf;
        shelfShadow = shadow(shelf, 274, 215, 3, 116);
        cabinetShadow = shadow(cabinet, 193, 223, 2, 125);
    }

    private static BufferedImage shadow(ImageIcon art, int w, int h, int radius, int opacity) {
        if (art == null) return null;
        BufferedImage silhouette = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D ink = silhouette.createGraphics();
        try {
            new ImageIcon(art.getImage().getScaledInstance(w, h, Image.SCALE_AREA_AVERAGING))
                    .paintIcon(null, ink, 0, 0);
            ink.setComposite(AlphaComposite.SrcIn);
            ink.setColor(Color.BLACK);
            ink.fillRect(0, 0, w, h);
        } finally { ink.dispose(); }

        BufferedImage soft = new BufferedImage(w + 2 * radius, h + 2 * radius, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D blur = soft.createGraphics();
        try {
            int taps = 0;
            for (int dx = -radius; dx <= radius; dx++)
                for (int dy = -radius; dy <= radius; dy++) if (dx * dx + dy * dy <= radius * radius) taps++;
            blur.setComposite(AlphaComposite.SrcOver.derive(opacity / (255f * (taps + 1))));
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    if (dx * dx + dy * dy <= radius * radius)
                        blur.drawImage(silhouette, radius + dx, radius + dy, null);
                }
            }
        } finally { blur.dispose(); }
        return soft;
    }

    void paint(Graphics graphics, Rectangle cabinet) {
        if (shelf == null || cabinet.isEmpty()) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(cabinet.x, cabinet.y);
            g.scale(cabinet.width / 193.0, cabinet.height / 223.0);
            // Reference coordinates are relative to the face. Shelf begins at (-9,+4).
            if (!g.hitClip(-9, 0, 280, 229)) return;
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(shelfShadow, -9, 6, null);  // (+3,+5) shadow, padded by radius 3
            int w = Math.max(1, (int) Math.round(274 * Math.abs(g.getTransform().getScaleX())));
            int h = Math.max(1, (int) Math.round(215 * Math.abs(g.getTransform().getScaleY())));
            if (scaledShelf == null || scaledShelf.getIconWidth() != w || scaledShelf.getIconHeight() != h) {
                scaledShelf = new ImageIcon(shelf.getImage().getScaledInstance(w, h, Image.SCALE_AREA_AVERAGING));
            }
            g.drawImage(scaledShelf.getImage(), -9, 4, 274, 215, null);
            if (cabinetShadow != null) g.drawImage(cabinetShadow, 0, 1, null); // (+2,+3), radius 2
        } finally { g.dispose(); }
    }
}
