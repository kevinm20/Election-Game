package org.cis120.electiongame;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.net.URL;
import javax.swing.ImageIcon;
import javax.swing.JPanel;

public class BackgroundPanel extends JPanel {
    enum Scaling { STRETCH, SMOOTH_STRETCH, COVER }

    private final Image backgroundImage;
    private final Scaling scaling;
    private final int cornerWidth;
    private final int cornerHeight;
    private BufferedImage scaledImage;

    public BackgroundPanel(String imagePath) {
        this(imagePath, false);
    }

    BackgroundPanel(String imagePath, boolean smoothScaling) {
        this(imagePath, smoothScaling ? Scaling.SMOOTH_STRETCH : Scaling.STRETCH);
    }

    BackgroundPanel(String imagePath, Scaling scaling) {
        this(imagePath, scaling, 0, 0);
    }

    /** Preserve the corner joints and rim thickness of a framed background. */
    BackgroundPanel(String imagePath, int cornerWidth, int cornerHeight) {
        this(imagePath, Scaling.SMOOTH_STRETCH, cornerWidth, cornerHeight);
        setOpaque(backgroundImage == null || backgroundImage.getWidth(this) <= 0);
    }

    private BackgroundPanel(String imagePath, Scaling scaling, int cornerWidth, int cornerHeight) {
        this.cornerWidth = cornerWidth;
        this.cornerHeight = cornerHeight;
        URL resource = RunElectionGameCombined.loadResourceURL(imagePath);
        backgroundImage = resource == null ? null : new ImageIcon(resource).getImage();
        this.scaling = scaling;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int width = getWidth();
        int height = getHeight();
        if (backgroundImage == null || width <= 0 || height <= 0) {
            return;
        }
        int imageWidth = backgroundImage.getWidth(this);
        int imageHeight = backgroundImage.getHeight(this);
        if (imageWidth <= 0 || imageHeight <= 0) {
            return;
        }
        if (scaling == Scaling.STRETCH || (width == imageWidth && height == imageHeight)) {
            g.drawImage(backgroundImage, 0, 0, width, height, this);
            return;
        }

        // Reuse the scaled background while controls repaint at the same window size.
        if (scaledImage == null || scaledImage.getWidth() != width
                || scaledImage.getHeight() != height) {
            scaledImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = scaledImage.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                if (cornerWidth > 0 && cornerHeight > 0) {
                    drawFramed(graphics, width, height, imageWidth, imageHeight);
                } else {
                    int drawWidth = width;
                    int drawHeight = height;
                    if (scaling == Scaling.COVER) {
                        double scale = Math.max((double) width / imageWidth, (double) height / imageHeight);
                        drawWidth = (int) Math.round(imageWidth * scale);
                        drawHeight = (int) Math.round(imageHeight * scale);
                    }
                    graphics.drawImage(backgroundImage, (width - drawWidth) / 2, (height - drawHeight) / 2,
                            drawWidth, drawHeight, this);
                }
            } finally {
                graphics.dispose();
            }
        }
        g.drawImage(scaledImage, 0, 0, this);
    }

    private void drawFramed(Graphics2D g, int width, int height, int imageWidth, int imageHeight) {
        int[] srcX = sliceEdges(imageWidth, cornerWidth);
        int[] srcY = sliceEdges(imageHeight, cornerHeight);
        int[] destX = sliceEdges(width, cornerWidth);
        int[] destY = sliceEdges(height, cornerHeight);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                g.drawImage(backgroundImage,
                        destX[col], destY[row], destX[col + 1], destY[row + 1],
                        srcX[col], srcY[row], srcX[col + 1], srcY[row + 1], this);
            }
        }
    }

    private static int[] sliceEdges(int length, int cap) {
        int edge = Math.min(cap, length / 2);
        return new int[] {0, edge, length - edge, length};
    }
}
