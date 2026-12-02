package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** The Collector's Leaf shown when an edition is opened in the album or Hall of Fame. */
final class CampaignCardDetailView extends JPanel {
    private static final int PAGE_WIDTH = 1840;
    private static final int PAGE_HEIGHT = 742;
    private static final Color INK = new Color(0x192e35);
    private static final Color BODY = new Color(0x33291e);
    private static final Color SECONDARY = new Color(0x61503b);
    private static final Color GREEN = new Color(0x214436);
    private static final Color CREAM = new Color(0xf8efd7);
    private static final String DASH = "\u2014";
    private static final String DOT = "  \u00b7  ";
    private static final Font TITLE = GameFonts.titleFont(1f);
    private static final Font REGULAR = GameFonts.font(Font.PLAIN, 1);
    private static final Font BOLD = GameFonts.font(Font.BOLD, 1);

    private final CollectionAlbumArt art;
    private final CampaignImageCache images;
    private final President card;
    private final boolean owned, favorite, hasRecord;
    private final JLabel face = new JLabel("", SwingConstants.CENTER);
    private final List<Line> lines = new ArrayList<>();
    private final JButton favoriteButton, backButton;
    private final JLabel cardValue;
    private int faceWidth = -1, faceHeight = -1, pinSize = -1;

    CampaignCardDetailView(CollectionAlbumArt art, CampaignImageCache images, President card,
            CampaignCardRecord record, boolean owned, boolean favorite, int duplicates,
            String acquiredOn, long currentPlayMillis, Runnable toggleFavorite, Runnable back) {
        super(null);
        this.art = art;
        this.images = images;
        this.card = card;
        this.owned = owned;
        this.favorite = owned && favorite;
        this.hasRecord = record != null;
        setOpaque(false);
        getAccessibleContext().setAccessibleName(card.getName() + " card detail");

        face.getAccessibleContext().setAccessibleName(card.getName() + (owned ? " card face" : " missing card face"));
        face.setForeground(CREAM);
        add(face);
        text(card.getName(), 674, 68, 686, TITLE, 56, INK);
        String ownership = owned ? "Owned card" + DOT + duplicates + (duplicates == 1 ? " extra copy" : " extra copies")
                : "Missing card";
        text(ownership + DOT + String.format(Locale.US, "Rating %.2f", card.getAv()),
                674, 123, 1096, BOLD, 28, SECONDARY);
        if (this.favorite) {
            centered("Favorite", 315, 691, 118, TITLE, 30, CREAM);
        }
        int plays = record == null ? 0 : record.getTimesPlayed();
        summary(674, 200, "Rounds played", record == null ? DASH : String.valueOf(plays));
        summary(889, 222, "Round wins\u2013losses", record == null ? DASH
                : record.getTimesWon() + "\u2013" + record.getTimesLost());
        summary(1130, 278, "Win rate", plays == 0 ? DASH : percent(record.getPlayWinPercentage()));
        cardValue = text(String.format(Locale.US, "%,.0f", card.getValue()),
                1430, 196, 340, TITLE, 43, INK);
        cardValue.getAccessibleContext().setAccessibleName("Card value " + cardValue.getText() + " Political Capital");
        cardValue.setHorizontalTextPosition(SwingConstants.LEFT);
        text("Card value", 1430, 233, 340, BOLD, 23, SECONDARY);

        text("Performance",        674, 297, 492, TITLE, 32, INK);
        text("Top policies",       674, 533, 492, TITLE, 32, INK);
        text("Match usage",       1256, 297, 514, TITLE, 32, INK);
        text("Collection history",1256, 510, 514, TITLE, 32, INK);
        if (record == null) {
            text("No Campaign history for this card yet.", 674, 350, 492, REGULAR, 25, BODY);
            text(DASH, 674, 580, 492, REGULAR, 25, BODY);
            text("No Campaign usage recorded.", 1256, 344, 514, REGULAR, 25, BODY);
            text(owned ? "History unavailable." : "Never acquired in this Campaign.",
                    1256, 559, 514, REGULAR, 24, BODY);
        } else {
            addPerformance(record, plays);
            addUsage(record);
            row("First acquired", record.getFirstAcquiredSourceDisplayName(), 1256, 559, 514, 24);
            row("Campaign time", record.getFirstAcquiredCampaignText(), 1256, 594, 514, 24);
            row("Acquired on", acquiredOn, 1256, 629, 514, 24);
            row("Last used", record.getLastUsedCampaignText(currentPlayMillis), 1256, 664, 514, 24);
        }
        favoriteButton = owned ? action(this.favorite ? "Remove Favorite" : "Add Favorite", 207, toggleFavorite) : null;
        backButton = action("Back", 174, back);
    }

    private void addPerformance(CampaignCardRecord record, int plays) {
        row("Marquee plays", record.getMarqueePlays() + " / " + plays + DOT
                + (plays == 0 ? DASH : percent(record.getMarqueePlayPercentage())), 674, 350, 492, 25);
        row("Average round score", plays == 0 ? DASH : String.format(Locale.US, "%.1f", record.getAverageScore()),
                674, 389, 492, 25);
        row("Highest round score", plays == 0 ? DASH : String.valueOf(record.getHighestScore()), 674, 428, 492, 25);
        int year = record.getMostWonElectionYear();
        int wins = record.getMostWonElectionYearWins();
        row("Most-won election", year < 0 || wins == 0 ? DASH : year + DOT + wins + (wins == 1 ? " win" : " wins"),
                674, 467, 492, 25);

        List<Map.Entry<String, Integer>> policies = record.getTopPolicies(3);
        if (policies.isEmpty()) text(DASH, 674, 580, 492, REGULAR, 25, BODY);
        int y = 580;
        for (Map.Entry<String, Integer> policy : policies) {
            int count = policy.getValue();
            row(policy.getKey(), count + (count == 1 ? " play" : " plays"), 674, y, 492, 25);
            y += 37;
        }
    }

    private void addUsage(CampaignCardRecord record) {
        row("Games used / won", record.getGamesUsed() + " / " + record.getGamesWonWhenUsed(), 1256, 344, 514, 25);
        String[] modes = {"Quick Play", "League", "Tournament"};
        int[] counts = {record.getQuickPlayGamesUsed(), record.getLeagueGamesUsed(), record.getTournamentGamesUsed()};
        for (int i = 0; i < modes.length; i++) {
            int center = 1342 + i * 171;
            JLabel number = centered(String.valueOf(counts[i]), center, 388, 168, TITLE, 31, GREEN);
            number.getAccessibleContext().setAccessibleName(modes[i] + " games used " + counts[i]);
            centered(modes[i], center, 414, 168, BOLD, 20, SECONDARY);
        }
        row("League seasons / tournament titles",
                record.getLeagueSeasonsUsed() + " / " + record.getTournamentTitlesWhenUsed(), 1256, 451, 514, 23);
    }

    private static String percent(double value) {
        return String.format(Locale.US, "%.1f%%", value);
    }

    private void summary(int x, int width, String caption, String value) {
        JLabel number = text(value, x, 196, width, TITLE, 46, INK);
        number.getAccessibleContext().setAccessibleName(caption + " " + value);
        text(caption, x, 233, width, BOLD, 23, SECONDARY);
    }

    private JButton action(String caption, int width, Runnable select) {
        JButton button = MatchedWalnutArt.action(caption, width, 58);
        button.addActionListener(event -> select.run());
        add(button);
        return button;
    }

    private JLabel text(String value, int x, int cy, int width, Font type, int size, Color ink) {
        Line line = new Line(value, null, x, cy, width, type, size, ink);
        lines.add(line);
        add(line);
        return line.label;
    }

    private JLabel centered(String value, int cx, int cy, int width, Font type, int size, Color ink) {
        JLabel label = text(value, cx - width / 2, cy, width, type, size, ink);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }

    private void row(String caption, String value, int x, int cy, int width, int size) {
        Line line = new Line(caption, value, x, cy, width, REGULAR, size, BODY);
        lines.add(line);
        add(line);
    }

    /** Fit a single line or a label/value pair together so long dates and policy names still read in full. */
    private static final class Line extends JPanel {
        final JLabel label, value;
        final int x, cy, width, size;
        final Font type;

        Line(String caption, String detail, int x, int cy, int width, Font type, int size, Color ink) {
            super(null);
            this.x = x;
            this.cy = cy;
            this.width = width;
            this.size = size;
            this.type = type;
            setOpaque(false);
            label = new JLabel(caption);
            label.setForeground(ink);
            add(label);
            value = detail == null ? null : new JLabel(detail, SwingConstants.RIGHT);
            if (value != null) {
                value.setForeground(INK);
                value.getAccessibleContext().setAccessibleName(caption + " " + detail);
                add(value);
            }
        }

        private int textWidth(JLabel field, Font font) {
            int imageWidth = field.getIcon() == null ? 0 : field.getIcon().getIconWidth() + field.getIconTextGap();
            return imageWidth + getFontMetrics(font).stringWidth(field.getText());
        }

        void place(double sx, double sy) {
            double scale = Math.min(sx, sy);
            int available = Math.max(1, rounded(width * sx));
            int gap = value == null ? 0 : rounded(12 * scale);
            float pixels = Math.max(1f, (float) (size * scale));
            Font normal = type.deriveFont(pixels);
            Font bold = BOLD.deriveFont(pixels);
            int needed = textWidth(label, normal) + (value == null ? 0 : textWidth(value, bold));
            int room = Math.max(1, available - gap - 2);
            // Java 8 hints glyph advances to whole pixels; verify the fitted width after resizing.
            while (needed > room && pixels > 1f) {
                pixels = Math.max(1f, Math.min(pixels - 0.5f, pixels * room / needed));
                normal = type.deriveFont(pixels);
                bold = BOLD.deriveFont(pixels);
                needed = textWidth(label, normal) + (value == null ? 0 : textWidth(value, bold));
            }
            label.setFont(normal);
            FontMetrics metrics = getFontMetrics(normal);
            int height = metrics.getHeight() + 2;
            int trailing = 0;
            if (value != null) {
                value.setFont(bold);
                height = Math.max(height, getFontMetrics(bold).getHeight() + 2);
                trailing = Math.min(available, textWidth(value, bold) + 1);
                value.setBounds(available - trailing, 0, trailing, height);
            }
            if (label.getIcon() != null) height = Math.max(height, label.getIcon().getIconHeight());
            setBounds(rounded(x * sx), rounded(cy * sy) - height / 2, available, height);
            label.setBounds(0, 0, Math.max(0, available - trailing - gap / 2), height);
        }
    }

    @Override public Dimension getPreferredSize() {
        return new Dimension(0, 0);
    }

    private static int rounded(double value) {
        return (int) Math.round(value);
    }

    private static void placeButton(JButton button, int cx, int width, double sx, double sy) {
        double s = Math.min(sx, sy);
        int w = Math.max(1, rounded(width * s)), h = Math.max(1, rounded(58 * s));
        button.setBounds(rounded(cx * sx) - w / 2, rounded(77 * sy) - h / 2, w, h);
        if (!button.getSize().equals(button.getPreferredSize())) button.setPreferredSize(button.getSize());
    }

    @Override public void doLayout() {
        double sx = getWidth() / (double) PAGE_WIDTH, sy = getHeight() / (double) PAGE_HEIGHT;
        if (sx <= 0 || sy <= 0) return;
        int width = Math.max(1, rounded(427 * sx)), height = Math.max(1, rounded(567 * sy));
        face.setBounds(rounded(102 * sx), rounded(78 * sy), width, height);
        if (faceWidth != width || faceHeight != height) {
            ImageIcon icon = images.get(card.getImageURL(), width, height, !owned, true);
            face.setIcon(icon);
            face.setText(icon == null ? "Image unavailable" : "");
            face.setFont(BOLD.deriveFont(Math.max(1f, (float) (26 * Math.min(sx, sy)))));
            faceWidth = width;
            faceHeight = height;
        }
        int diameter = Math.max(1, rounded(38 * Math.min(sx, sy)));
        if (pinSize != diameter) {
            cardValue.setIcon(PoliticalCapitalDisplay.iconAtDiameter(diameter));
            cardValue.setIconTextGap(Math.max(1, rounded(7 * sx)));
            pinSize = diameter;
        }
        for (Line line : lines) line.place(sx, sy);
        if (favoriteButton != null) placeButton(favoriteButton, 1485, 207, sx, sy);
        placeButton(backButton, 1686, 174, sx, sy);
    }

    @Override protected void paintChildren(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            super.paintChildren(g);
        } finally {
            g.dispose();
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.scale(getWidth() / (double) PAGE_WIDTH, getHeight() / (double) PAGE_HEIGHT);
            art.paint(g, "leaf.png", 0, 0, PAGE_WIDTH, PAGE_HEIGHT);
            if (favorite) art.paint(g, "favorite-star.png", 229, 679, 25, 25);
            if (hasRecord) art.paint(g, "mode-dividers.png", 1427, 380, 172, 39);
        } finally {
            g.dispose();
        }
    }
}
