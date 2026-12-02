package org.cis120.electiongame;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextLayout;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Locale;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JPanel;

/** A live Quick Play handbill. Positions are measured on the approved 500 by 625 proof. */
final class CampaignMatchPoster extends JPanel {
    private static final int WIDTH = 500;
    private static final int HEIGHT = 625;
    private static final Color NAVY = new Color(0x223446);
    private static final Color BROWN = new Color(0x4B4036);
    private static final Color BRICK = new Color(0x913E31);
    private static final Color THIN_RULE = new Color(0x8D7862);
    private static final Color DIVIDER = new Color(105, 78, 51, 100);
    private static final Color PAPER = new Color(0xF4E5C5);

    private final String difficulty;
    private final String opponent;
    private final String win;
    private final String loss;
    private final ImageIcon handbill;
    private final ImageIcon illustration;
    private final JButton button;
    private BufferedImage printed;

    CampaignMatchPoster(String difficulty, String opponent, String illustrationPath,
                        long win, long loss, JButton button) {
        super(null);
        this.difficulty = difficulty;
        this.opponent = opponent;
        this.win = String.format(Locale.US, "%,d", win);
        this.loss = String.format(Locale.US, "%,d", loss);
        this.button = button;
        handbill = QuickPlayMenu.art("files/quick-play/handbill.png");
        illustration = QuickPlayMenu.art(illustrationPath);
        String description = opponent + ". Win " + this.win + " Political Capital. Loss "
                + this.loss + " Political Capital.";
        getAccessibleContext().setAccessibleName(difficulty + " match");
        getAccessibleContext().setAccessibleDescription(description);
        button.getAccessibleContext().setAccessibleDescription(description);
        setOpaque(false);
        add(button);
    }

    @Override
    public void doLayout() {
        double scale = Math.min(getWidth() / (double) WIDTH, getHeight() / (double) HEIGHT);
        int width = (int) Math.round(214 * scale);
        int height = (int) Math.round(71 * scale);
        Dimension size = new Dimension(width, height);
        if (!size.equals(button.getPreferredSize())) {
            button.setPreferredSize(size);
        }
        button.setFont(GameFonts.font(Font.BOLD, Math.max(1, (int) Math.round(24 * scale))));
        int top = (int) Math.round((getHeight() - HEIGHT * scale) / 2 + 514 * scale);
        button.setBounds((getWidth() - width) / 2, top, width, height);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        // Only the Swing button changes on rollover and press; reuse the printed sheet.
        if (printed == null || printed.getWidth() != width || printed.getHeight() != height) {
            printed = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = printed.createGraphics();
            try {
                double scale = Math.min(width / (double) WIDTH, height / (double) HEIGHT);
                g.translate((width - WIDTH * scale) / 2, (height - HEIGHT * scale) / 2);
                g.scale(scale, scale);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                printHandbill(g, scale);
            } finally {
                g.dispose();
            }
        }
        graphics.drawImage(printed, 0, 0, null);
    }

    private void printHandbill(Graphics2D g, double scale) {
        if (handbill == null) {
            g.setColor(PAPER);
            g.fillRect(0, 0, WIDTH, HEIGHT);
        } else {
            g.drawImage(handbill.getImage(), 0, 0, WIDTH, HEIGHT, null);
        }
        QuickPlayMenu.centeredText(g, difficulty, QuickPlayMenu.titleFont(57), NAVY, 250, 79);
        if (illustration != null) {
            double fit = Math.min(420.0 / illustration.getIconWidth(), 244.0 / illustration.getIconHeight());
            int width = (int) Math.round(illustration.getIconWidth() * fit);
            int height = (int) Math.round(illustration.getIconHeight() * fit);
            // Average all source pixels before reducing the fine cuts in the printed silhouettes.
            int pixelWidth = Math.max(1, (int) Math.round(width * scale));
            int pixelHeight = Math.max(1, (int) Math.round(height * scale));
            ImageIcon scaledArt = new ImageIcon(illustration.getImage().getScaledInstance(
                    pixelWidth, pixelHeight, java.awt.Image.SCALE_AREA_AVERAGING));
            g.drawImage(scaledArt.getImage(), (WIDTH - width) / 2, 114 + (244 - height) / 2,
                    width, height, null);
        }

        g.setStroke(new BasicStroke(2.15f));
        g.setColor(NAVY);
        g.draw(new Line2D.Float(49, 372, 451, 372));
        g.draw(new Line2D.Float(49, 493, 451, 493));
        QuickPlayMenu.centeredText(g, opponent, GameFonts.font(Font.PLAIN, 24), BROWN, 250, 396);
        g.setStroke(new BasicStroke(1f));
        g.setColor(THIN_RULE);
        g.drawLine(72, 417, 428, 417);
        g.setColor(DIVIDER);
        g.drawLine(250, 430, 250, 481);

        Font winFont = GameFonts.font(Font.BOLD, 25);
        double winLabelWidth = inkWidth(g, "Win", winFont);
        double start = 155 - (22 + winLabelWidth) / 2;
        drawStar(g, start + 8, 435);
        QuickPlayMenu.centeredText(g, "Win", winFont, NAVY, start + 22 + winLabelWidth / 2, 435);
        QuickPlayMenu.centeredText(g, "Loss", GameFonts.font(Font.PLAIN, 22), BROWN, 336, 435);
        drawPayout(g, win, 155, 46, 31, NAVY, scale);
        drawPayout(g, loss, 336, 30, 25, BROWN, scale);
    }

    private static double inkWidth(Graphics2D g, String text, Font font) {
        return new TextLayout(text, font, g.getFontRenderContext()).getBounds().getWidth();
    }

    private static void drawPayout(Graphics2D g, String amount, int center, int fontSize,
                                   int diameter, Color ink, double scale) {
        ImageIcon pin = PoliticalCapitalDisplay.iconAtDiameter(Math.max(1, (int) Math.round(diameter * scale)));
        String text = pin == null ? amount + " PC" : amount;
        double reserved = pin == null ? 0 : diameter + 6;
        Font font = GameFonts.font(Font.BOLD, fontSize);
        double width = inkWidth(g, text, font);
        // Keep future larger payouts inside their own column.
        double available = 164 - reserved;
        if (width > available) {
            font = font.deriveFont((float) (fontSize * available / width));
            width = inkWidth(g, text, font);
        }
        QuickPlayMenu.centeredText(g, text, font, ink, center - reserved / 2, 466);
        if (pin != null) {
            int x = (int) Math.round(center + (width - reserved) / 2 + 6);
            g.drawImage(pin.getImage(), x, (int) Math.round(466 - diameter / 2.0), diameter, diameter, null);
        }
    }

    private static void drawStar(Graphics2D g, double cx, double cy) {
        Path2D star = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double angle = i * Math.PI / 5 - Math.PI / 2;
            double radius = (i % 2 == 0 ? 8.2 : 8.2 * .43);
            double x = cx + radius * Math.cos(angle);
            double y = cy + radius * Math.sin(angle);
            if (i == 0) {
                star.moveTo(x, y);
            } else {
                star.lineTo(x, y);
            }
        }
        star.closePath();
        g.setColor(BRICK);
        g.fill(star);
    }
}