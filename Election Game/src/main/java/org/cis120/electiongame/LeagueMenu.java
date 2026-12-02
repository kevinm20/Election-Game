package org.cis120.electiongame;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.net.URL;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

/** League dashboard on the Tavern Card Tray, measured against the 1920 x 1200 artwork. */
class LeagueMenu extends JPanel {
    private static final int SPREAD_WIDTH = 1860;
    private static final int CONTENT_HEIGHT = 801;
    private static final int STACK_WIDTH = 1080;
    private static final int BOOK_TOP = 127;
    private static final int PAGE_GAP = 14;
    private static final ImageIcon PENNANT = art("book-and-quill-pennant.png");
    private final String subtitle;
    private static final ImageIcon BLANK = art("season-review-pennant.png");
    private final JLabel header = new JLabel("League", JLabel.CENTER) {
        @Override
        protected void paintComponent(Graphics graphics) {
            ImageIcon banner = subtitle == null ? PENNANT : BLANK;
            if (banner == null) {
                super.paintComponent(graphics);
                return;
            }
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(banner.getImage(), 0, 0, getWidth(), getHeight(), this);
                if (subtitle != null) {
                    g.scale(getWidth()/940.0, getHeight()/109.0);
                    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g.setColor(new java.awt.Color(0xfff1cb));
                    DeckCaseArt.centerText(g, "League", LeaguePage.title(50), 940, 109, -15);
                    DeckCaseArt.centerText(g, subtitle, LeaguePage.body(27), 940, 109, 24);
                }
            } finally {
                g.dispose();
            }
        }
    };
    private final LeaguePage placement;
    private final LeaguePage season;

    LeagueMenu(LeaguePlacementPage placement, LeagueSeasonPage season) {
        this(placement, season, null);
    }

    LeagueMenu(LeaguePage placement, LeaguePage season, String subtitle) {
        super(null);
        this.subtitle = subtitle;
        this.placement = placement;
        this.season = season;
        setOpaque(false);
        header.getAccessibleContext().setAccessibleDescription(subtitle == null ? "Play a ten-game season with your full collection." : "League " + subtitle);
        getAccessibleContext().setAccessibleName(subtitle == null ? "League season ledger" : "League " + subtitle);
        add(header);
        add(placement);
        add(season);
    }

    static ImageIcon art(String filename) {
        URL url = RunElectionGameCombined.loadResourceURL("files/league/" + filename);
        ImageIcon icon = url == null ? null : new ImageIcon(url);
        return icon != null && icon.getIconWidth() > 0 ? icon : null;
    }

    private static int preferredHeight(int width) {
        if (width < STACK_WIDTH) {
            return (int) Math.ceil((BOOK_TOP + 2 * LeaguePage.PAGE_HEIGHT + PAGE_GAP + 8) * stackScale(width));
        }
        return (int) Math.ceil(CONTENT_HEIGHT * 0.60);
    }

    private static double stackScale(int width) {
        return Math.max(0.1, Math.min(1.0, (width - 12) / 940.0));
    }

    @Override
    public Dimension getPreferredSize() {
        JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, this);
        int width = viewport == null ? getWidth() : viewport.getExtentSize().width;
        return new Dimension(0, preferredHeight(width > 0 ? width : SPREAD_WIDTH));
    }

    @Override
    public void doLayout() {
        int width = getWidth();
        boolean stack = width < STACK_WIDTH;
        double scale = stack ? stackScale(width)
                : Math.min(width / (double) SPREAD_WIDTH, getHeight() / (double) CONTENT_HEIGHT);
        int headWidth = (int) Math.round(940 * scale);
        header.setBounds((width - headWidth) / 2, (int) Math.round(3 * scale), headWidth,
                (int) Math.round(109 * scale));
        int pw = (int) Math.round(LeaguePage.PAGE_WIDTH * scale);
        int ph = (int) Math.round(LeaguePage.PAGE_HEIGHT * scale);
        int top = (int) Math.round(BOOK_TOP * scale);
        int x = (width - (stack ? pw : pw * 2)) / 2;
        placement.setBounds(x, top, pw, ph);
        season.setBounds(stack ? x : x + pw, stack ? top + ph + (int) Math.round(PAGE_GAP * scale) : top, pw, ph);
    }
}