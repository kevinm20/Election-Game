package org.cis120.electiongame;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JPanel;

/** Illustrated event program shared by fresh previews and saved tournament runs. */
final class TournamentProgramPanel extends JPanel {
    private static final int PAGE_WIDTH = 1116;
    private static final int PAGE_HEIGHT = 485;
    private static final String DIRECTORY = "files/tournament-programs/";
    private static final BufferedImage HEADER = load("header.png");
    private static final Color INK = new Color(0x202e39);
    private static final Color BROWN = new Color(0x654329);
    private static final Color RULE = new Color(112, 82, 43, 128);
    private static final Color HIGHLIGHT = new Color(178, 136, 59, 45);
    private static final Color GREEN = new Color(0x40583a);
    private static final Color GOLD = new Color(0xf5d385);
    private static final Font HEADING = GameFonts.titleFont(21);
    private static final Font ROUND = GameFonts.titleFont(16);
    private static final Font DETAIL = GameFonts.font(Font.PLAIN, 14);
    private static final Font BOLD = GameFonts.font(Font.BOLD, 14);
    private static final Font STAMP = GameFonts.font(Font.BOLD, 11);
    private static final Font COMPACT_DETAIL = GameFonts.font(Font.PLAIN, 17);
    private static final Font COMPACT_BOLD = GameFonts.font(Font.BOLD, 17);
    private static final Font COMPACT_STAMP = GameFonts.font(Font.BOLD, 14);

    private final BufferedImage parchment;
    private final String title, scope, deckSummary, deckNote;
    private final String[] rowNames = new String[4];
    private final String[] opponents = new String[3];
    private final boolean explainFullPool;
    private final String[] rewardCards = new String[4];
    private final String[] rewardMoney = new String[4];
    private final int nextRound;
    private final boolean firstTitleWon;
    private final List<JButton> cards = new ArrayList<>();
    private final JButton back, play;

    TournamentProgramPanel(CampaignMode campaign, CampaignTournament tournament, int nextRound,
            List<President> sortedDeck, double strength, DeckCaseArt art, JButton back, JButton play,
            Consumer<President> inspect) {
        super(null);
        this.back = back;
        this.play = play;
        this.nextRound = nextRound;
        BufferedImage venue = load(tournament.getId() + ".jpg");
        parchment = venue == null ? load("generic.jpg") : venue;
        title = tournament.getTournamentName().toUpperCase(Locale.US);
        String years = tournament.hasElectionYearRange()
                ? "Elections " + tournament.getElectionStartYear() + "\u2013" + tournament.getElectionEndYear()
                : tournament.getElectionYearRangeText();
        scope = tournament.getScopeName() + (tournament.isTagTournament() ? " tag" : "") + "   \u00b7   " + years;
        deckSummary = String.format(Locale.US, "%d/%d cards   \u00b7   Strength %.2f",
                sortedDeck.size(), tournament.getRequiredCards(), strength);
        deckNote = tournament.equals(campaign.getActiveTournament())
                ? "Deck locked for this run." : "This deck locks when Round 1 starts.";
        firstTitleWon = campaign.getPlayer().getTournamentRecords().stream()
                .anyMatch(record -> tournament.getId().equalsIgnoreCase(record.getTournamentId()) && record.hasWonTitle());

        StringBuilder description = new StringBuilder(scope).append(". ").append(deckSummary)
                .append(". ").append(deckNote);
        boolean anyFullPool = false;
        for (int i = 0; i < rowNames.length; i++) {
            boolean bonus = i == 3;
            int round = i + 1;
            rowNames[i] = bonus ? "First title bonus" : round == 3 ? "Final" : "Round " + round;
            if (!bonus) {
                CampaignMode.TournamentCpuPool pool = campaign.getTournamentCpuPool(tournament, round);
                opponents[i] = pool.opponentLabel();
                anyFullPool |= pool.allRatings;
            }
            int count = bonus ? campaign.getAvailableChampionCardCount(tournament)
                    : campaign.getTournamentRoundSouvenirCardCount(round);
            int pc = bonus ? CampaignEconomy.getFirstTournamentTitleBonusPC(count) : tournament.getRoundWinPC(round);
            String kind = bonus ? "Champion" : "Souvenir";
            rewardCards[i] = count == 0 ? "" : count + " " + kind + (count == 1 ? " card" : " cards");
            rewardMoney[i] = pc == 0 ? "" : String.format(Locale.US, "%,d", pc);
            description.append(" ").append(rowNames[i]);
            if (!bonus) description.append(" · ").append(opponents[i]);
            description.append(": ").append(rewardCards[i]);
            if (pc > 0) description.append(" ").append(rewardMoney[i]).append(" Political Capital");
            if (!bonus && round == nextRound) description.append(" (up next)");
            if ((!bonus && round < nextRound) || (bonus && firstTitleWon)) description.append(" (won)");
            description.append(".");
        }
        explainFullPool = anyFullPool;
        if (explainFullPool) description.append(" The CPU uses all ratings when fewer than ")
                .append(CampaignTournament.REQUIRED_TOURNAMENT_CARDS).append(" cup cards meet the round minimum.");
        getAccessibleContext().setAccessibleName(tournament.getTournamentName() + " tournament program");
        getAccessibleContext().setAccessibleDescription(description.toString());
        for (President card : sortedDeck) {
            JButton face = new JButton() {
                @Override protected void paintComponent(Graphics graphics) {
                    int w = getWidth(), h = getHeight();
                    graphics.setColor(new Color(62, 43, 23, 55));
                    graphics.fillRect(2, 2, w - 2, h - 2);
                    graphics.setColor(Color.WHITE);
                    graphics.fillRect(0, 0, w - 2, h - 2);
                    art.paintFace(graphics, this, card, 1, 1, w - 4, h - 4);
                }
            };
            DeckCaseArt.plainButton(face);
            face.addActionListener(e -> inspect.accept(card));
            CardInspection.onRightClick(face, () -> face.doClick(0));
            face.getAccessibleContext().setAccessibleName(card.getName());
            face.setToolTipText(String.format(Locale.US, "%s \u00b7 Average %.2f", card.getName(), card.getAv()));
            cards.add(face);
            add(face);
        }
        add(back);
        add(play);
    }

    private static BufferedImage load(String file) {
        URL url = RunElectionGameCombined.loadResourceURL(DIRECTORY + file);
        if (url == null) return null;
        try {
            return ImageIO.read(url);
        } catch (IOException e) {
            System.err.println("Could not read tournament program " + file + ": " + e.getMessage());
            return null;
        }
    }

    @Override public Dimension getPreferredSize() {
        return new Dimension(0, 270);
    }

    private double pageScale() {
        return Math.min(getWidth() / (double) PAGE_WIDTH, getHeight() / (double) PAGE_HEIGHT);
    }

    @Override public void doLayout() {
        double scale = pageScale();
        int left = (int) Math.round((getWidth() - PAGE_WIDTH * scale) / 2);
        int top = (int) Math.round((getHeight() - PAGE_HEIGHT * scale) / 2);
        for (int i = 0; i < cards.size(); i++) {
            place(cards.get(i), left, top, scale, 450 + i % 5 * 94, 153 + i / 5 * 124, 88, 116);
        }
        place(back, left, top, scale, 371, 437, 181, 38);
        place(play, left, top, scale, 563, 437, 181, 38);
    }

    private static void place(Component c, int left, int top, double scale, int x, int y, int w, int h) {
        c.setBounds(left + (int) Math.round(x * scale), top + (int) Math.round(y * scale),
                (int) Math.round(w * scale), (int) Math.round(h * scale));
        // Shared walnut actions use their preferred size to fit their painted face.
        if (c instanceof JButton && !c.getSize().equals(c.getPreferredSize())) c.setPreferredSize(c.getSize());
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        double scale = pageScale();
        if (scale <= 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (parchment != null) {
                g.drawImage(parchment, 0, 0, getWidth(), getHeight(), this);
            } else {
                g.setColor(new Color(0xf5e2bb));
                g.fillRect(0, 0, getWidth(), getHeight());
            }
            g.translate((getWidth() - PAGE_WIDTH * scale) / 2, (getHeight() - PAGE_HEIGHT * scale) / 2);
            g.scale(scale, scale);
            if (HEADER != null) g.drawImage(HEADER, 289, 6, 538, 69, this);
            text(g, title, GameFonts.titleFont(31), HEADER == null ? INK : GOLD, 558, 42, 342, 0);
            Font detailHeading = scale < 0.85 ? COMPACT_BOLD : BOLD;
            text(g, scope, detailHeading, INK, 558, 88, 700, 0);
            text(g, "Tournament program", HEADING, INK, 204, 125, 209, -1);
            text(g, "Tournament deck", HEADING, INK, 450, 125, 215, -1);
            text(g, deckSummary, detailHeading, INK, 915, 126, 242, 1);
            g.setColor(BROWN);
            g.drawLine(204, 142, 411, 142);
            g.drawLine(450, 142, 915, 142);
            g.setColor(RULE);
            g.drawLine(430, 122, 430, 412);
            g.drawLine(204, 427, 915, 427);
            for (int i = 0; i < rowNames.length; i++) paintRow(g, i, scale);
            if (explainFullPool) {
                Font note = scale < 0.85 ? COMPACT_DETAIL : DETAIL;
                text(g, "The CPU uses all ratings when fewer", note, BROWN, 204, 391, 209, -1);
                text(g, "than " + CampaignTournament.REQUIRED_TOURNAMENT_CARDS + " cup cards meet the minimum.",
                        note, BROWN, 204, 407, 209, -1);
            }
            text(g, deckNote, detailHeading, BROWN, 682, 412, 461, 0);
        } finally {
            g.dispose();
        }
    }

    private void paintRow(Graphics2D g, int i, double scale) {
        Font detail = scale < 0.85 ? COMPACT_DETAIL : DETAIL;
        Font bold = scale < 0.85 ? COMPACT_BOLD : BOLD;
        Font stamp = scale < 0.85 ? COMPACT_STAMP : STAMP;
        int y = 150 + 60 * i;
        boolean current = nextRound == i + 1 && i < 3;
        boolean won = i < 3 ? i + 1 < nextRound : firstTitleWon;
        if (current) {
            g.setColor(HIGHLIGHT);
            g.fillRect(198, y, 214, 56);
            g.setColor(BROWN);
            g.fillRect(198, y, 2, 56);
        }
        text(g, rowNames[i], ROUND, current ? INK : BROWN, 206, y + 11, 151, -1);
        if (won) {
            g.setColor(GREEN);
            g.drawRect(362, y + 1, 46, 17);
            // A drawn check works with either the bundled or fallback font.
            g.setStroke(new BasicStroke(1.8f));
            g.drawLine(367, y + 10, 370, y + 13);
            g.drawLine(370, y + 13, 375, y + 6);
            g.setStroke(new BasicStroke(1));
            text(g, "WON", stamp, GREEN, 390, y + 10, 29, 0);
        } else if (current) {
            text(g, "UP NEXT", stamp, INK, 407, y + 11, 49, 1);
        }
        boolean matchRound = i < opponents.length;
        if (matchRound) text(g, opponents[i], detail, INK, 206, y + 28, 201, -1);
        int rewardY = y + (matchRound ? 46 : 35);
        String cardsText = rewardCards[i];
        boolean hasMoney = !rewardMoney[i].isEmpty();
        if (!cardsText.isEmpty() && hasMoney) cardsText += "  +  ";
        FontMetrics metrics = g.getFontMetrics(detail);
        int baseline = rewardY + (metrics.getAscent() - metrics.getDescent()) / 2;
        g.setColor(INK);
        g.setFont(detail);
        g.drawString(cardsText, 206, baseline);
        if (hasMoney) {
            int x = 206 + metrics.stringWidth(cardsText);
            int diameter = 14;
            int devicePixels = Math.max(1, (int) Math.round(diameter * g.getTransform().getScaleX()));
            ImageIcon pin = PoliticalCapitalDisplay.sourceForDrawing(devicePixels);
            g.setFont(bold);
            g.drawString(pin == null ? rewardMoney[i] + " PC" : rewardMoney[i], x, baseline);
            if (pin != null) {
                int afterAmount = x + g.getFontMetrics().stringWidth(rewardMoney[i]) + 3;
                g.drawImage(pin.getImage(), afterAmount, rewardY - diameter / 2, diameter, diameter, this);
            }
        }
        if (i < 3) {
            g.setColor(RULE);
            g.drawLine(204, y + 58, 411, y + 58);
        }
    }

    /** Anchor -1 starts a line, 0 centers it and 1 aligns its right edge. */
    private static void text(Graphics2D g, String value, Font font, Color color, int x, int midY, int width, int align) {
        FontMetrics metrics = g.getFontMetrics(font);
        int length = metrics.stringWidth(value);
        if (length > width) {
            font = font.deriveFont(font.getSize2D() * width / length);
            metrics = g.getFontMetrics(font);
            length = metrics.stringWidth(value);
        }
        g.setFont(font);
        g.setColor(color);
        g.drawString(value, x - (align + 1) * length / 2, midY + (metrics.getAscent() - metrics.getDescent()) / 2);
    }
}
