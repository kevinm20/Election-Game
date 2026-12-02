package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import javax.imageio.ImageIO;
import javax.swing.ButtonModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;

/** Shared artwork for the Collection spine and both fitted-case screens. */
final class DeckCaseArt {
    static final Color CREAM = new Color(0xffedcd);
    private final Function<String, URL> resources;
    private final CampaignImageCache cards;
    private final Runnable clickSound;
    private final Map<String, BufferedImage> artwork = new HashMap<>();

    DeckCaseArt(Function<String, URL> resources, CampaignImageCache cards, Runnable clickSound) {
        this.resources = resources;
        this.cards = cards;
        this.clickSound = clickSound;
    }

    private BufferedImage image(String path) {
        return loadArtwork("files/active-deck/" + path);
    }

    BufferedImage hallImage(String basename) {
        return loadArtwork("files/hall-of-fame/" + basename);
    }

    BufferedImage trophyArt(String path) {
        return loadArtwork("files/trophy-cabinet/" + path + ".png");
    }

    void paintTrophy(Graphics2D g, CabinetTrophy trophy, int center, int base, int maxWidth, int maxHeight) {
        if (maxWidth <= 0 || maxHeight <= 0) return;
        // Cache at device resolution so sharp edges survive Windows display scaling.
        double density = Math.max(1, Math.max(g.getTransform().getScaleX(), g.getTransform().getScaleY()));
        int width = (int) Math.ceil(maxWidth * density);
        int height = (int) Math.ceil(maxHeight * density);
        String folder = "files/trophy-cabinet/Trophies/";
        ImageIcon cup = trophy.qualifier.isEmpty() ? null : cards.getFitted(folder + trophy.id + ".png", width, height);
        if (cup == null) cup = cards.getFitted(folder + "Federal Cup.png", width, height);
        if (cup == null) return;
        int drawWidth = Math.min(maxWidth, (int) Math.round(cup.getIconWidth() / density));
        int drawHeight = Math.min(maxHeight, (int) Math.round(cup.getIconHeight() / density));
        g.drawImage(cup.getImage(), center - drawWidth / 2, base - drawHeight, drawWidth, drawHeight, null);
    }

    BufferedImage objectiveArt(String path) {
        return loadArtwork("files/objective-register/" + path + ".png");
    }

    BufferedImage loadArtwork(String path) {
        if (!artwork.containsKey(path)) {
            URL url = resources.apply(path);
            BufferedImage image = null;
            if (url != null) {
                try {
                    image = ImageIO.read(url);
                } catch (IOException ex) {
                    System.err.println("Could not read deck artwork " + path + ": " + ex.getMessage());
                }
            }
            artwork.put(path, image);
        }
        return artwork.get(path);
    }

    void paint(Graphics graphics, String path, int x, int y, int w, int h) {
        BufferedImage image = image(path);
        if (image == null || w <= 0 || h <= 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.translate(x, y);
            int capX = 0;
            int capY = 0;
            if (path.startsWith("Controls/Filters/")) {
                capX = 8;
            } else if (path.startsWith("Controls/Scrollbar/thumb-") || path.equals("Controls/Scrollbar/track.png")) {
                capY = 1;
            } else if (path.equals("Detail/Card detail mat.png")) {
                capX = capY = 10;
            }
            if (capX == 0 && capY == 0) {
                g.drawImage(image, 0, 0, w, h, null);
            } else {
                double scale = Math.min(w / (double) image.getWidth(), h / (double) image.getHeight());
                drawSections(g, image, edges(image.getWidth(), capX, capX > 0), edges(image.getHeight(), capY, capY > 0),
                        edges(w, (int) Math.round(capX * scale), capX > 0),
                        edges(h, (int) Math.round(capY * scale), capY > 0));
            }
        } finally {
            g.dispose();
        }
    }

    void paintCase(Graphics graphics, int width, int height) {
        if (width <= 0 || height <= 0) return;
        BufferedImage caseArt = image("Surfaces/Fitted case.png");
        if (caseArt == null) {
            graphics.setColor(new Color(0x203d29));
            graphics.fillRect(0, 0, width, height);
            return;
        }
        // Stretch the felt and rails between the four corners and the centered brass clasp.
        double scale = Math.min(width / 1840.0, height / 742.0);
        int side = (int) Math.round(36 * scale);
        int halfClasp = (int) Math.round(60 * scale);
        int[] sx = {0, 36, 860, 980, 1804, 1840};
        int[] sy = {0, 26, 710, 742};
        int[] dx = {0, side, width / 2 - halfClasp, width / 2 + halfClasp, width - side, width};
        int[] dy = {0, (int) Math.round(26 * scale), height - (int) Math.round(32 * scale), height};
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            drawSections(g, caseArt, sx, sy, dx, dy);
        } finally {
            g.dispose();
        }
    }

    private static int[] edges(int length, int cap, boolean framed) {
        if (!framed) return new int[] {0, length};
        int edge = Math.min(length / 2, Math.max(1, cap));
        return new int[] {0, edge, length - edge, length};
    }

    static void drawSections(Graphics2D g, BufferedImage image, int[] sx, int[] sy, int[] dx, int[] dy) {
        for (int y = 0; y < sy.length - 1; y++) {
            for (int x = 0; x < sx.length - 1; x++) {
                g.drawImage(image, dx[x], dy[y], dx[x + 1], dy[y + 1],
                        sx[x], sy[y], sx[x + 1], sy[y + 1], null);
            }
        }
    }

    void paintFace(Graphics graphics, JComponent owner, President card, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0 || card == null) return;
        ImageIcon face = cards.getFitted(card.getImageURL(), w, h);
        if (face != null) {
            face.paintIcon(owner, graphics, x + (w - face.getIconWidth()) / 2,
                    y + (h - face.getIconHeight()) / 2);
        } else {
            Graphics2D g = (Graphics2D) graphics.create(x, y, w, h);
            try {
                g.setColor(new Color(0xf3ead6));
                g.fillRect(0, 0, w, h);
                g.setColor(new Color(0x352418));
                centerText(g, card.getName(), GameFonts.font(Font.BOLD, Math.max(11, w / 9)), w, h, 0);
            } finally {
                g.dispose();
            }
        }
    }

    JButton action(String label, boolean primary, Runnable command) {
        JButton button = new JButton(label) {
            @Override protected void paintComponent(Graphics graphics) {
                ButtonModel m = getModel();
                boolean press = m.isPressed() && m.isArmed();
                String state = !isEnabled() ? "disabled" : (primary ? "primary-" : "")
                        + (press ? "pressed" : ButtonFocus.isHighlighted(this) ? "hover" : "idle");
                DeckCaseArt.this.paint(graphics, "Controls/Actions/" + state + ".png",
                        0, 0, getWidth(), getHeight());
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setColor(!isEnabled() ? new Color(0xc3b5a0) : primary ? new Color(0x2c2017) : CREAM);
                    centerText(g, getText(), GameFonts.titleFont(Math.max(9, getHeight() * .48f)),
                            getWidth(), getHeight(), press ? 0 : -Math.round(getHeight() * .035f));
                } finally {
                    g.dispose();
                }
            }
        };
        plainButton(button);
        button.addActionListener(e -> {
            clickSound.run();
            command.run();
        });
        return button;
    }

    static void plainButton(JButton button) {
        button.setOpaque(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
    }

    static void centerText(Graphics2D g, String text, Font font, int width, int height, int offset) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        FontMetrics metrics = g.getFontMetrics(font);
        int limit = Math.max(1, width - 10);
        if (metrics.stringWidth(text) > limit) {
            font = font.deriveFont(Math.max(8f, font.getSize2D() * limit / metrics.stringWidth(text)));
            metrics = g.getFontMetrics(font);
        }
        g.setFont(font);
        g.drawString(text, (width - metrics.stringWidth(text)) / 2,
                (height + metrics.getAscent() - metrics.getDescent()) / 2 + offset);
    }

}
