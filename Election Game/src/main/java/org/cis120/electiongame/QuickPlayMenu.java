package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** The ticket and three handbills inside Campaign Mode's Tavern Card Tray. */
final class QuickPlayMenu extends JPanel {
    private static final int REFERENCE_WIDTH = 1860;
    private static final int POSTER_WIDTH = 512;
    private static final int POSTER_HEIGHT = 640;
    private static final int POSTER_TOP = 122;
    private static final int CONTENT_HEIGHT = POSTER_TOP + POSTER_HEIGHT + 8;
    private static final double MIN_SCALE = 0.52;
    private static final Map<String, ImageIcon> ART = new HashMap<>();

    private final Ticket ticket;
    private final CampaignMatchPoster[] posters;

    QuickPlayMenu(String subtitle, String help, CampaignMatchPoster easy,
                  CampaignMatchPoster medium, CampaignMatchPoster hard) {
        super(null);
        this.posters = new CampaignMatchPoster[] {easy, medium, hard};
        setOpaque(false);
        ticket = new Ticket(subtitle, help);
        add(ticket);
        for (CampaignMatchPoster poster : posters) {
            add(poster);
        }
    }

    @Override
    public Dimension getPreferredSize() {
        // Short windows scroll the last part of the page before the print gets too small.
        return new Dimension(0, (int) Math.ceil(CONTENT_HEIGHT * MIN_SCALE));
    }

    @Override
    public void doLayout() {
        int width = getWidth();
        // On a laptop, use the outer margins for the posters before reducing the type.
        double widthScale = Math.max(width / (double) REFERENCE_WIDTH, Math.min(0.65, width / 1600.0));
        double scale = Math.min(widthScale, getHeight() / (double) CONTENT_HEIGHT);
        int ticketWidth = scaled(944, scale);
        ticket.setBounds((width - ticketWidth) / 2, scaled(4, scale), ticketWidth, scaled(110, scale));
        int posterWidth = scaled(POSTER_WIDTH, scale);
        int posterHeight = scaled(POSTER_HEIGHT, scale);
        int gap = Math.min(scaled(72, scale), Math.max(0,
                (width - posters.length * posterWidth - scaled(24, scale)) / (posters.length - 1)));
        int x = (width - posters.length * posterWidth - (posters.length - 1) * gap) / 2;
        for (CampaignMatchPoster poster : posters) {
            poster.setBounds(x, scaled(POSTER_TOP, scale), posterWidth, posterHeight);
            x += posterWidth + gap;
        }
    }

    private static int scaled(int pixels, double scale) {
        return (int) Math.round(pixels * scale);
    }

    static ImageIcon art(String path) {
        if (!ART.containsKey(path)) {
            URL url = RunElectionGameCombined.loadResourceURL(path);
            ImageIcon image = url == null ? null : new ImageIcon(url);
            ART.put(path, image != null && image.getIconWidth() > 0 ? image : null);
        }
        return ART.get(path);
    }

    static Font titleFont(float pixels) {
        return GameFonts.titleFont(pixels);
    }

    static void centeredText(Graphics2D g, String text, Font font, Color ink, double x, double y) {
        TextLayout layout = new TextLayout(text, font, g.getFontRenderContext());
        Rectangle2D bounds = layout.getBounds();
        g.setColor(ink);
        layout.draw(g, (float) (x - bounds.getCenterX()), (float) (y - bounds.getCenterY()));
    }

    private static final class Ticket extends JLabel {
        private static final Color TITLE_INK = new Color(0x243549);
        private static final Color SUBTITLE_INK = new Color(0x2A3742);
        private final ImageIcon plate = art("files/quick-play/ticket.png");
        private final String subtitle;

        Ticket(String subtitle, String help) {
            super("Quick Play");
            this.subtitle = subtitle;
            setToolTipText(help);
            getAccessibleContext().setAccessibleDescription(subtitle + " " + help);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (getWidth() <= 0 || getHeight() <= 0) {
                return;
            }
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.scale(getWidth() / 944.0, getHeight() / 110.0);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                if (plate != null) {
                    g.drawImage(plate.getImage(), 0, 0, 944, 110, this);
                } else {
                    g.setColor(new Color(0xC6C3BD));
                    g.fillRoundRect(0, 0, 944, 110, 12, 12);
                }
                centeredText(g, getText(), titleFont(45), TITLE_INK, 472, 38);
                centeredText(g, subtitle, GameFonts.font(Font.PLAIN, 25), SUBTITLE_INK, 472, 76);
            } finally {
                g.dispose();
            }
        }
    }
}