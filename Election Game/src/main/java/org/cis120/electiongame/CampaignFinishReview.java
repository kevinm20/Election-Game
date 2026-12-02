package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JPanel;

/** The final League ledger and Tournament program, printed from the settled run. */
final class CampaignFinishReview extends JPanel {
    private static final int WIDTH = 1856, HEIGHT = 803;
    private static final Color NAVY = new Color(0x263749), INK = new Color(0x43382e);
    private static final Color MUTED = new Color(0x6a553d), RED = new Color(0x873c2b);
    private static final Color GREEN = new Color(0x34503c), GOLD = new Color(0xffe2a2);
    private static final Color RULE = new Color(0xb6a280), DARK_RULE = new Color(0x887350);
    private static final String DASH = "\u2014";
    private static final String PROGRAM = "files/tournament-programs/";
    private static final String STORE = "files/store/";
    private static final String TROPHIES = "files/trophy-cabinet/Trophies/";
    private final List<Consumer<Graphics2D>> print = new ArrayList<>();
    private final Map<JButton, Rectangle> buttons = new LinkedHashMap<>();
    private final StringBuilder description = new StringBuilder();
    private final int pageX, pageY;

    private CampaignFinishReview(String name, int pageX, int pageY) {
        super(null);
        this.pageX = pageX;
        this.pageY = pageY;
        setOpaque(false);
        getAccessibleContext().setAccessibleName(name);
    }

    static CampaignFinishReview league(CampaignLeagueSeason season, CampaignLeagueDivision division,
            List<String> scores, long seasonPC, JButton action) {
        CampaignFinishReview review = new CampaignFinishReview("League Season Review", 32, 125);
        review.leagueLedger(season, division, scores, seasonPC, action);
        return review;
    }

    private void leagueLedger(CampaignLeagueSeason season, CampaignLeagueDivision division,
            List<String> scores, long seasonPC, JButton action) {
        artwork("files/league/season-ledger.png", 0, 0, 1792, 666);
        artwork("files/league/season-review-pennant.png", 428, -122, 936, 109);
        centered("League", 896, -88, 420, title(52), new Color(0xfff1cb));
        centered("Season complete", 896, -43, 460, body(27), new Color(0xf6e8cc));

        CampaignLeagueDivision.RewardTier tier = division.getRewardTierForWins(season.getWins());
        pageTitle(96, 800, "DIVISION " + division.getDivisionNumber(), division.getName());
        pageTitle(982, 1691, "SEASON REWARD", tier == null ? "Season complete" : "League Reward Pack");
        boolean champion = season.getWins() >= CampaignLeagueDivision.THIRD_REWARD_WIN_THRESHOLD;
        if (champion) trophy(division.getId(), 161, 218, 129, 131);
        int left = champion ? 248 : 96;
        label("Division finish", left, 182, 300, body(27), MUTED);
        label(champion ? "Champion" : "Season complete", left, 231, 570-left, title(49), champion ? GREEN : NAVY);
        vertical(579, 172, 262);
        label("Final record", 630, 182, 170, body(27), MUTED);
        label(record(season.getWins(), season.getLosses()), 630, 232, 170, title(57), NAVY);
        rule(96, 800, 292, false);
        label("Game results", 96, 325, 330, title(34), NAVY);
        right("Your score first", 800, 327, 240, body(23), MUTED);
        int count = season.getGamesPlayed();
        int rows = Math.max(1, (count + 1) / 2);
        for (int col = 0; col < 2; col++) {
            int x = col == 0 ? 96 : 475;
            int edge = col == 0 ? 425 : 800;
            label("GAME", x+4, 371, 75, bold(19), MUTED);
            centered("SCORE", x+156, 371, 120, bold(19), MUTED);
            right("RESULT", edge-4, 371, 104, bold(19), MUTED);
            rule(x, edge, 391, true);
            int pitch = Math.min(43, 219 / rows);
            for (int row = 0; row < rows && col*rows+row < count; row++) {
                int index = col*rows + row;
                int y = 393 + pitch/2 + row*pitch;
                Score score = new Score(scores, index, "");
                label(Integer.toString(index+1), x+7, y, 75, body(Math.min(28, pitch)), INK);
                centered(score.points, x+156, y, 110, title(Math.min(32, pitch)), NAVY);
                right(score.result, edge-4, y, 106, bold(Math.min(26, pitch)), score.color());
                rule(x, edge, y+pitch/2, false);
            }
        }
        vertical(450, 355, 612);

        int infoX = tier == null ? 986 : 1290;
        if (tier != null) {
            wrapper("league-reward-pack", 1118, 347, 354);
            Polygon tag = new Polygon(new int[]{1290,1468,1478,1468,1290},
                    new int[]{175,175,192,209,209}, 5);
            print.add(g -> {
                g.setColor(GREEN);
                g.fill(tag);
                g.setColor(DARK_RULE);
                g.draw(tag);
            });
            centered(tier.getWinsRequired()+"-WIN TIER", 1378, 192, 160, bold(20), Color.WHITE);
            label(candidates(CampaignEconomy.LEAGUE_REWARD_PACK_CARD_COUNT), infoX, 266, 395, title(44), NAVY);
            label(String.format(Locale.US, "Each rated %.1f or higher", tier.getMinimumRating()),
                    infoX, 314, 395, body(30), INK);
        } else {
            label("No final pack earned", infoX, 245, 680, title(44), NAVY);
            if (!division.getRewardTiers().isEmpty()) {
                label("The first pack tier starts at " + division.getRewardTiers().get(0).getWinsRequired() + " wins.",
                        infoX, 301, 680, body(30), MUTED);
            }
        }
        rule(infoX, 1684, 359, false);
        label("Political Capital earned", infoX, 400, 1690-infoX, body(28), MUTED);
        if (seasonPC >= 0) {
            money(seasonPC, infoX, 449, 47, -1);
            label("Paid over the " + (count == 10 ? "ten" : count) + " games", infoX, 496, 1690-infoX, body(25), MUTED);
        } else {
            label("Total unavailable", infoX, 449, 1690-infoX, title(37), MUTED);
            label("Earlier payouts were not recorded.", infoX, 496, 1690-infoX, body(25), MUTED);
        }
        rule(983, 1690, 538, false);
        button(action, 1165, 554, 345, 63);
        finishDescription();
    }

    static CampaignFinishReview tournament(CampaignTournamentFinish finish, JButton back, JButton reveal) {
        CampaignFinishReview review = new CampaignFinishReview("Tournament Finish", 0, 0);
        review.tournamentProgram(finish, back, reveal);
        return review;
    }

    private void tournamentProgram(CampaignTournamentFinish finish, JButton back, JButton reveal) {
        CampaignTournament event = finish.getTournament();
        BufferedImage parchment = read(PROGRAM + event.getId() + ".jpg");
        if (parchment == null) parchment = read(PROGRAM + "generic.jpg");
        picture(parchment, 0, 0, WIDTH, HEIGHT);
        artwork(PROGRAM + "header.png", 480, 11, 896, 115);
        centered(event.getTournamentName().toUpperCase(Locale.US), 928, 68, 575, title(49), GOLD);
        String years = event.hasElectionYearRange()
                ? "Elections " + event.getElectionStartYear() + "\u2013" + event.getElectionEndYear()
                : event.getElectionYearRangeText();
        centered(event.getScopeName() + (event.isTagTournament() ? " tag" : "") + "   \u00b7   " + years,
                928, 144, 952, bold(26), NAVY);

        int wins = finish.getWins();
        boolean champion = wins == 3;
        label("Tournament result", 341, 210, 541, title(41), NAVY);
        label(champion ? "Final rewards" : "Rewards kept", 934, 210, 591, title(41), NAVY);
        rule(341, 882, 244, true);
        rule(934, 1525, 244, true);
        int x = 341;
        if (champion) {
            trophy(event.getId(), 402, 320, 133, 130);
            x += 144;
        }
        String placement;
        switch (wins) {
        case 3: placement = "Champion"; break;
        case 2: placement = "Finalist"; break;
        case 1: placement = "Round 2 exit"; break;
        default: placement = "Round 1 exit"; break;
        }
        label(finish.isFirstTitle() ? "FIRST TITLE" : "FINISH", x, 289, 756-x, bold(23), RED);
        label(placement, x, 344, 747-x, title(50), NAVY);
        vertical(756, 273, 370);
        right("Record", 877, 289, 116, body(25), MUTED);
        right(record(wins, champion ? 0 : 1), 877, 346, 116, title(53), NAVY);
        rule(341, 882, 392, false);
        label("Round results", 341, 430, 310, title(32), NAVY);
        right("Your score first", 882, 430, 220, body(23), MUTED);
        int played = champion ? 3 : wins+1;
        for (int i = 0; i < played; i++) {
            int y = 493+i*58;
            Score score = new Score(finish.getScores(), i, i<wins ? "Win" : "Loss");
            label(i == 2 ? "Final" : "Round " + (i+1), 341, y, 146, title(30), NAVY);
            label(event.getRoundDifficulty(i+1), 495, y, 148, body(27), MUTED);
            centered(score.points, 740, y, 100, title(32), NAVY);
            right(score.result, 882, y, 91, bold(27), score.color());
            rule(341, 882, y+26, false);
        }
        label("Total PC this run", 341, 676, 280, body(29), INK);
        if (finish.getTotalPC() >= 0) money(finish.getTotalPC(), 882, 676, 35, 1);
        else right("Unavailable", 882, 676, 238, body(26), MUTED);
        vertical(906, 200, 694);
        if (champion) finalPrizes(finish);
        else rewardsKept(finish);
        rule(341, 1525, 711, true);
        if (reveal == null) {
            button(back, 779, 728, 299, 58);
        } else {
            button(back, 619, 728, 299, 58);
            button(reveal, 940, 728, 299, 58);
        }
        finishDescription();
    }

    private void finalPrizes(CampaignTournamentFinish finish) {
        boolean first = finish.isFirstTitle();
        int width = first ? 295 : 591;
        prizeColumn(finish, false, first ? 1081 : 1229, width, finish.getFinalRoundPC());
        if (first) {
            vertical(1229, 284, 677);
            prizeColumn(finish, true, 1376, width, finish.getFirstTitlePC());
        }
    }

    private void prizeColumn(CampaignTournamentFinish finish, boolean bonus, int center, int width, int amount) {
        CampaignCardRecord.Source source = bonus ? CampaignCardRecord.Source.TOURNAMENT_CHAMPION
                : CampaignCardRecord.Source.TOURNAMENT_SOUVENIR;
        int count = 0;
        for (CampaignMode.OpenedPack pack : finish.getFinalPacks()) {
            if (pack.source == source) count += pack.cards.size();
        }
        centered(bonus ? "FIRST TITLE" : "FINAL WIN", center, 277, width-12, bold(22), RED);
        if (count > 0) {
            wrapper(bonus ? "tournament-champion-pack" : "tournament-souvenir-pack", center, 412, 211);
            centered(candidates(count), center, 557, width-12, title(32), NAVY);
            double min = bonus ? CampaignEconomy.TOURNAMENT_CHAMPION_MIN_RATING : CampaignEconomy.TOURNAMENT_SOUVENIR_MIN_RATING;
            double max = bonus ? CampaignEconomy.TOURNAMENT_CHAMPION_MAX_RATING : CampaignEconomy.TOURNAMENT_SOUVENIR_MAX_RATING;
            centered(String.format(Locale.US, "Rated %.2f\u2013%.2f", min, max), center, 602, width-12, body(26), MUTED);
        } else {
            centered("Political Capital", center, 413, width-12, title(35), NAVY);
            centered(bonus ? "No champion card to reveal" : "No souvenir cards to reveal",
                    center, 483, width-12, body(24), MUTED);
        }
        money(amount, center, 664, 35, 0);
    }

    private void rewardsKept(CampaignTournamentFinish finish) {
        int wins = finish.getWins();
        if (wins == 0) {
            label("No round rewards earned", 934, 318, 588, title(39), NAVY);
            label("Win Round 1 to earn a Souvenir Pack.", 934, 398, 588, body(29), MUTED);
            return;
        }
        label(wins == 1 ? "Earned in Round 1" : "Earned in rounds 1 and 2", 934, 288, 591, title(35), NAVY);
        int count = finish.getPriorSouvenirCount();
        if (count > 0) wrapper("tournament-souvenir-pack", 1018, 460, 217);
        label(count + (count == 1 ? " souvenir card" : " souvenir cards"), 1130, 360, 394, title(34), NAVY);
        List<President> prior = finish.getPriorSouvenirCards();
        int line = 0;
        for (President card : prior) {
            label(card.getName(), 1130, 409 + line*40, 395, body(27), INK);
            line++;
        }
        if (line < count) {
            label(line == 0 ? "Earlier card names unavailable" : "Earlier card not recorded",
                    1130, 409 + line*40, 394, body(23), MUTED);
        }
        rule(1130, 1525, 483, false);
        if (finish.getTotalPC() >= 0) money(finish.getTotalPC(), 1130, 528, 36, -1);
        else label("Amount unavailable", 1130, 528, 394, body(28), MUTED);
        label("Paid during this run", 1130, 568, 394, body(25), MUTED);
        rule(934, 1525, 628, false);
        label("Earlier round rewards are already yours.", 934, 669, 591, body(26), INK);
    }

    private void pageTitle(int x, int right, String kicker, String title) {
        label(kicker, x, 59, right-x, bold(22), RED);
        label(title, x, 103, right-x, title(49), NAVY);
        rule(x, right, 139, true);
    }

    private static String record(int wins, int losses) {
        return wins + "\u2013" + losses;
    }

    private static String candidates(int count) {
        return count + (count == 1 ? " candidate" : " candidates");
    }

    private static Font title(int size) { return GameFonts.titleFont(size); }
    private static Font body(int size) { return GameFonts.font(Font.PLAIN, size); }
    private static Font bold(int size) { return GameFonts.font(Font.BOLD, size); }

    private void label(String words, int x, int y, int width, Font font, Color color) {
        words(words, x, y, width, font, color, -1);
    }

    private void centered(String words, int x, int y, int width, Font font, Color color) {
        words(words, x, y, width, font, color, 0);
    }

    private void right(String words, int x, int y, int width, Font font, Color color) {
        words(words, x, y, width, font, color, 1);
    }

    private void words(String words, int x, int y, int width, Font font, Color color, int align) {
        if (words == null || words.isEmpty()) return;
        description.append(words).append(". ");
        print.add(g -> {
            TextLayout layout = new TextLayout(words, font, g.getFontRenderContext());
            if (layout.getAdvance() > width) {
                Font fitted = font.deriveFont(font.getSize2D() * width / layout.getAdvance());
                layout = new TextLayout(words, fitted, g.getFontRenderContext());
            }
            Rectangle2D ink = layout.getBounds();
            float left = (float)(x - (align+1)*ink.getWidth()/2 - ink.getX());
            g.setColor(color);
            layout.draw(g, left, (float)(y-ink.getCenterY()));
        });
    }

    private void money(long value, int x, int y, int size, int align) {
        if (value < 0) {
            words("Unavailable", x, y, 214, body(27), MUTED, align);
            return;
        }
        String number = NumberFormat.getIntegerInstance(Locale.US).format(value);
        int diameter = Math.round(size * .79f);
        ImageIcon pin = PoliticalCapitalDisplay.iconAtDiameter(diameter);
        String printed = pin == null ? number + " PC" : number;
        description.append(number).append(" Political Capital. ");
        print.add(g -> {
            TextLayout layout = new TextLayout(printed, title(size), g.getFontRenderContext());
            float gap = size * .19f;
            float width = layout.getAdvance() + (pin == null ? 0 : gap + diameter);
            float left = x - (align+1)*width/2;
            g.setColor(GREEN);
            layout.draw(g, left, (float)(y-layout.getBounds().getCenterY()));
            if (pin != null) {
                g.drawImage(pin.getImage(), Math.round(left+layout.getAdvance()+gap), y-diameter/2,
                        diameter, diameter, this);
            }
        });
    }

    private void rule(int left, int right, int y, boolean heavy) {
        print.add(g -> {
            g.setColor(heavy ? DARK_RULE : RULE);
            g.fillRect(left, y, right-left, heavy ? 2 : 1);
            if (heavy) g.fillRect(left, y+5, right-left, 1);
        });
    }

    private void vertical(int x, int top, int bottom) {
        print.add(g -> {
            g.setColor(RULE);
            g.fillRect(x, top, 1, bottom-top);
        });
    }

    private void button(JButton button, int x, int y, int width, int height) {
        buttons.put(button, new Rectangle(x, y, width, height));
        add(button);
    }

    private static BufferedImage read(String path) {
        URL url = RunElectionGameCombined.loadResourceURL(path);
        if (url == null) return null;
        try {
            return ImageIO.read(url);
        } catch (IOException ex) {
            System.err.println("Could not load finish artwork " + path + ": " + ex.getMessage());
            return null;
        }
    }

    private void artwork(String path, int x, int y, int width, int height) {
        picture(read(path), x, y, width, height);
    }

    private void picture(BufferedImage art, int x, int y, int width, int height) {
        if (art == null) return;
        // Filter the high-resolution wrapper and trophy masters before painting the small prints.
        Image surface = art.getWidth() > 2 * width
                ? new ImageIcon(art.getScaledInstance(width, height, Image.SCALE_AREA_AVERAGING)).getImage()
                : art;
        print.add(g -> g.drawImage(surface, x, y, width, height, this));
    }

    private void trophy(String id, int cx, int cy, int width, int height) {
        BufferedImage art = read(TROPHIES+id+".png");
        if (art == null) art = read(TROPHIES+"Federal Cup.png");
        if (art == null) return;
        int x1 = art.getWidth(), y1 = art.getHeight(), x2 = -1, y2 = -1;
        int[] row = new int[art.getWidth()];
        for (int y = 0; y < art.getHeight(); y++) {
            art.getRGB(0, y, row.length, 1, row, 0, row.length);
            for (int x = 0; x < row.length; x++) {
                if ((row[x] >>> 24) != 0) {
                    x1 = Math.min(x, x1);
                    y1 = Math.min(y, y1);
                    x2 = Math.max(x, x2);
                    y2 = Math.max(y, y2);
                }
            }
        }
        if (x2 >= x1) {
            BufferedImage cut = art.getSubimage(x1, y1, x2-x1+1, y2-y1+1);
            double fit = Math.min((double)width/cut.getWidth(), (double)height/cut.getHeight());
            int w = (int)Math.round(cut.getWidth()*fit), h = (int)Math.round(cut.getHeight()*fit);
            picture(cut, cx-w/2, cy-h/2, w, h);
        }
    }

    private void wrapper(String family, int cx, int cy, int height) {
        BufferedImage art = read(STORE+family+".png");
        if (art == null) return;
        // The Store exports use a 1100 x 1400 canvas with a transparent margin around the foil.
        int x = art.getWidth()*84/1100, y = art.getHeight()*31/1400;
        int w = art.getWidth()*931/1100, h = art.getHeight()*1338/1400;
        BufferedImage foil = art.getSubimage(x, y, w, h);
        int width = (int)Math.round(height*(double)w/h);
        picture(foil, cx-width/2, cy-height/2, width, height);
    }

    private void finishDescription() {
        getAccessibleContext().setAccessibleDescription(description.toString());
    }

    @Override public Dimension getPreferredSize() {
        return new Dimension(0, 380);
    }

    private double scale() {
        return Math.min(getWidth()/(double)WIDTH, getHeight()/(double)HEIGHT);
    }

    @Override public void doLayout() {
        double scale = scale();
        if (scale <= 0) return;
        double left = (getWidth()-WIDTH*scale)/2 + pageX*scale;
        double top = (getHeight()-HEIGHT*scale)/2 + pageY*scale;
        for (Map.Entry<JButton,Rectangle> entry : buttons.entrySet()) {
            Rectangle r = entry.getValue();
            JButton button = entry.getKey();
            button.setBounds((int)Math.round(left+r.x*scale), (int)Math.round(top+r.y*scale),
                    (int)Math.round(r.width*scale), (int)Math.round(r.height*scale));
            button.setFont(title(Math.max(1,(int)Math.round(r.height*.46*scale))));
            if (!button.getSize().equals(button.getPreferredSize())) button.setPreferredSize(button.getSize());
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        double scale = scale();
        if (scale <= 0) return;
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.translate((getWidth()-WIDTH*scale)/2, (getHeight()-HEIGHT*scale)/2);
            g.scale(scale, scale);
            g.translate(pageX, pageY);
            for (Consumer<Graphics2D> layer : print) layer.accept(g);
        } finally {
            g.dispose();
        }
    }

    private static final class Score {
        final String points, result;
        Score(List<String> scores, int index, String knownResult) {
            String entry = scores != null && index < scores.size() ? scores.get(index) : null;
            String[] parts = entry == null ? new String[]{""} : entry.split("\\|", 2);
            String numbers = parts[0].trim().replace('-', '\u2013');
            points = numbers.isEmpty() ? DASH : numbers;
            String outcome = parts.length == 2 ? parts[1].trim() : knownResult;
            if (outcome.isEmpty() && numbers.matches("[0-9]+\u2013[0-9]+")) {
                String[] sides = numbers.split("\u2013");
                int us = Integer.parseInt(sides[0]), them = Integer.parseInt(sides[1]);
                if (us != them) outcome = us > them ? "Win" : "Loss";
            }
            result = outcome.isEmpty() ? DASH : outcome;
        }
        Color color() {
            if ("Win".equalsIgnoreCase(result)) return GREEN;
            return DASH.equals(result) ? MUTED : RED;
        }
    }
}

