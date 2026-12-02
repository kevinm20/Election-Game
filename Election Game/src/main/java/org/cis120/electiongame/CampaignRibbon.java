package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.net.URL;
import javax.swing.ImageIcon;
import javax.swing.JLabel;

/** The ribbon includes its own Washington emblem and title on a transparent canvas. */
final class CampaignRibbon extends JLabel {
    private static final int REFERENCE_WIDTH = 1920;
    private final ImageIcon ribbon;
    private BufferedImage scaled;

    CampaignRibbon(int cardSize) {
        super("Campaign Mode", CENTER);
        setFont(GameFonts.font(Font.BOLD, Math.max(28, 34 * cardSize / 275)));
        setForeground(new Color(248, 238, 215));
        URL url = RunElectionGameCombined.loadResourceURL("files/campaign-rally-ribbon.png");
        ribbon = url == null ? null : new ImageIcon(url);
        getAccessibleContext().setAccessibleDescription(
                "Build your active deck, play matches, and spend Political Capital in the Store.");
    }

    @Override
    public Dimension getPreferredSize() {
        if (ribbon == null || ribbon.getIconHeight() <= 0) {
            return super.getPreferredSize();
        }
        int width = getParent() == null ? 0 : getParent().getWidth();
        int height = scale(ribbon.getIconHeight(), width > 0 ? width : REFERENCE_WIDTH);
        return new Dimension(0, height);
    }

    private static int scale(int pixels, int viewWidth) {
        return Math.max(1, (int) Math.round((double) pixels * viewWidth / REFERENCE_WIDTH));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (ribbon == null || ribbon.getIconWidth() <= 0) {
            super.paintComponent(graphics);
            return;
        }
        int width = scale(ribbon.getIconWidth(), getWidth());
        int height = scale(ribbon.getIconHeight(), getWidth());
        int x = (getWidth() - width) / 2;
        int y = (getHeight() - height) / 2;
        if (width == ribbon.getIconWidth() && height == ribbon.getIconHeight()) {
            ribbon.paintIcon(this, graphics, x, y);
            return;
        }
        if (scaled == null || scaled.getWidth() != width || scaled.getHeight() != height) {
            scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = scaled.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(ribbon.getImage(), 0, 0, width, height, this);
            } finally {
                g.dispose();
            }
        }
        graphics.drawImage(scaled, x, y, this);
    }
}
