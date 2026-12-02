package org.cis120.electiongame;

import java.awt.BasicStroke;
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

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingConstants;

/** Live tournament details and controls over the blank Convention Enamel plaque. */
final class TournamentTile extends BackgroundPanel {
    static final String ART = "files/tournaments/enamel.png";
    private static final int WIDTH = 840;
    private static final int HEIGHT = 270;
    private static final Color PAPER = new Color(0xfff1d2);
    private static final Color LIGHT = new Color(0xe3e5dc);
    private static final Color GOLD = new Color(0xf4cc78);
    private static final Color RULE = new Color(0xa98c54);
    private static final Color ELIGIBLE = new Color(0xd6e5b9);
    private static final Color LOCKED = new Color(0xe0b394);
    private static final Font BODY = GameFonts.font(Font.PLAIN, 16);
    private static final Font BOLD = GameFonts.font(Font.BOLD, 17);

    private final List<Field> fields = new ArrayList<>();
    private final JButton enter;
    private final JButton view;
    private final Color statusColor;

    TournamentTile(CampaignMode campaign, CampaignTournament tournament, boolean currentRunHere,
            JButton enter, JButton view, double deckStrength) {
        super(ART, true);
        this.enter = enter;
        this.view = view;
        setLayout(null);
        setBackground(new Color(0x26333c));
        setOpaque(RunElectionGameCombined.loadResourceURL(ART) == null);
        setPreferredSize(new Dimension(WIDTH, HEIGHT));

        int owned = campaign.getOwnedCountForTournament(tournament);
        int required = tournament.getRequiredCards();
        boolean eligible = campaign.canEnterTournament(tournament);
        statusColor = eligible || currentRunHere ? ELIGIBLE : LOCKED;
        String name = tournament.getTournamentName();
        String scope = tournament.getScopeName();
        String years = tournament.hasElectionYearRange()
                ? "Elections " + tournament.getElectionYearRangeText().replace('-', '\u2013') : "All elections";
        String status = currentRunHere ? "Current run"
                : campaign.isTournamentActive(tournament) ? "Active now" : "Rotated out";

        getAccessibleContext().setAccessibleName(name);
        field(name, 56, 17, 408, GameFonts.titleFont(32), PAPER);
        field((tournament.isEraTournament() ? "Era" : "Tag") + "  ·  " + scope + "    |    " + years,
                57, 53, 403, BOLD.deriveFont(16.5f), GOLD);
        field(status + "  ·  " + (eligible || currentRunHere ? "Eligible" : "Locked"),
                496, 23, 288, BOLD, statusColor);
        String counts = owned + " owned / " + required + " required";
        if (eligible || currentRunHere) {
            field(counts + "   ·   Deck strength  " + String.format(Locale.US, "%.2f", deckStrength),
                    484, 51, 300, BODY.deriveFont(16.5f), LIGHT);
        } else {
            field(counts, 484, 42, 300, BODY, LIGHT);
            String need = "Need " + (required - owned) + " more " + scope + (required - owned == 1 ? " card" : " cards");
            field(need, 484, 60, 300, BODY, LIGHT);
        }

        for (int round = 1; round <= 3; round++) {
            String stage = round == 3 ? "Final" : "Round " + round;
            reward(56 + (round - 1) * 186, stage, campaign.getTournamentCpuPool(tournament, round).opponentLabel(),
                    campaign.getTournamentRoundSouvenirCardCount(round), "Souvenir",
                    tournament.getRoundWinPC(round));
        }
        int champions = campaign.getAvailableChampionCardCount(tournament);
        reward(614, "First title bonus", null, champions, "Champion", CampaignEconomy.getFirstTournamentTitleBonusPC(champions));

        description(tournament.getDescription());
        CampaignTournamentRecord record = campaign.getTournamentRecord(tournament);
        field("Best finish  " + record.getBestFinishLabel() + "      ·      Titles  " + record.getTitles(),
                56, 215, 452, BOLD, LIGHT);
        add(enter);
        add(view);
    }

    private Field field(String text, int x, int y, int width, Font font, Color ink) {
        Field field = new Field(text, x, y, width, font);
        field.setForeground(ink);
        fields.add(field);
        add(field);
        return field;
    }

    private void reward(int x, String heading, String opponent, int cards, String kind, int capital) {
        field(heading, x, 90, 168, BOLD, GOLD);
        if (opponent != null) field(opponent, x, 109, 168, BODY, LIGHT);
        if (cards > 0) field(cards + " " + kind + (cards == 1 ? " card" : " cards"), x, 129, 168,
                BOLD, PAPER);
        if (capital > 0) {
            field("+", x, 149, 14, BOLD, PAPER);
            Field amount = field("", x + 12, 149, 150, BOLD, PAPER);
            amount.amount = capital;
            PoliticalCapitalDisplay.setAmount(amount, capital, 18, 4);
            amount.pinSize = 18;
        }
    }

    private void description(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        getAccessibleContext().setAccessibleDescription(text);
        Font font = BODY.deriveFont(16.5f);
        FontMetrics metrics = getFontMetrics(font);
        int split = text.length();
        // Keep whole words on the plaque. A very long second line retains its full tooltip.
        while (split > 0 && metrics.stringWidth(text.substring(0, split)) > 458) {
            split = text.lastIndexOf(' ', split - 1);
        }
        if (split <= 0) {
            split = text.length();
        }
        field(text.substring(0, split), 56, 177, 458, font, LIGHT).fullText = text;
        if (split < text.length()) {
            field(text.substring(split + 1), 56, 195, 458, font, LIGHT).fullText = text;
        }
    }

    @Override
    public void doLayout() {
        double sx = getWidth() / (double) WIDTH;
        double sy = getHeight() / (double) HEIGHT;
        if (sx <= 0 || sy <= 0) {
            return;
        }
        double scale = Math.min(sx, sy);
        for (Field field : fields) {
            field.place(sx, sy, scale);
        }
        placeButton(enter, 528, 116, sx, sy, scale);
        placeButton(view, 654, 130, sx, sy, scale);
    }

    private static void placeButton(JButton button, int x, int width, double sx, double sy, double scale) {
        int w = pixels(width, sx);
        int h = pixels(33, sy);
        Font target = BOLD.deriveFont((float) Math.max(1, 18 * scale));
        int measured = button.getFontMetrics(target).stringWidth(button.getText());
        int available = w - pixels(16, sx);
        if (measured > available && available > 0) {
            target = target.deriveFont((float) Math.max(1, target.getSize2D() * available / measured));
        }
        if (!target.equals(button.getFont())) {
            button.setFont(target);
        }
        Dimension preferred = button.getPreferredSize();
        if (preferred.width != w || preferred.height != h) {
            button.setPreferredSize(new Dimension(w, h));
        }
        button.setBounds(pixels(x, sx), pixels(202, sy), w, h);
    }

    private static int pixels(int value, double scale) {
        return (int) Math.round(value * scale);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.scale(getWidth() / (double) WIDTH, getHeight() / (double) HEIGHT);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(RULE);
            g2.setStroke(new BasicStroke(1f));
            g2.drawLine(56, 88, 784, 88);
            g2.drawLine(56, 174, 784, 174);
            for (int x = 231; x < 614; x += 186) {
                g2.drawLine(x, 98, x, 162);
            }
            g2.setColor(statusColor);
            g2.fillOval(484, 32, 6, 6);
        } finally {
            g2.dispose();
        }
    }

    private static final class Field extends JLabel {
        final int x;
        final int y;
        final int width;
        final Font base;
        int amount;
        int pinSize;
        String fullText;

        Field(String text, int x, int y, int width, Font base) {
            super(text);
            this.x = x;
            this.y = y;
            this.width = width;
            this.base = base;
            putClientProperty("html.disable", Boolean.TRUE);
            setVerticalAlignment(SwingConstants.TOP);
            fullText = text;
            setFont(base);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                super.paintComponent(g);
            } finally {
                g.dispose();
            }
        }

        void place(double sx, double sy, double scale) {
            int w = pixels(width, sx);
            Font font = base.deriveFont((float) Math.max(1, base.getSize2D() * scale));
            int measured = getFontMetrics(font).stringWidth(getText());
            if (measured > w && w > 0) {
                float minimum = (float) Math.max(1, Math.min(12, base.getSize2D()) * scale);
                font = font.deriveFont(Math.max(minimum, font.getSize2D() * w / measured));
            }
            if (!font.equals(getFont())) {
                setFont(font);
            }
            if (amount == 0) {
                setToolTipText(getPreferredSize().width > w ? fullText : null);
            }
            int diameter = Math.max(1, pixels(18, scale));
            if (amount > 0 && diameter != pinSize) {
                PoliticalCapitalDisplay.setAmount(this, amount, diameter, Math.max(1, pixels(4, scale)));
                pinSize = diameter;
            }
            setBounds(pixels(x, sx), pixels(y, sy), w,
                    Math.max(getFontMetrics(font).getHeight() + 1, amount > 0 ? diameter : 0));
        }
    }
}