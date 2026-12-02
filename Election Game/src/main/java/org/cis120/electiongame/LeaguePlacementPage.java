package org.cis120.electiongame;

import javax.swing.JButton;
import javax.swing.SwingConstants;

/** Collection-based placement and division history on the left ledger page. */
final class LeaguePlacementPage extends LeaguePage {
    private static final int LEFT = 105;
    private static final int RIGHT = 792;
    private static final int WIDTH = RIGHT - LEFT;

    LeaguePlacementPage(CampaignMode campaign, JButton divisions, JButton records, JButton collection) {
        super(false);
        CampaignPlayer player = campaign == null ? null : campaign.getPlayer();
        CampaignLeagueDivision current = campaign == null ? null : campaign.getCurrentLeagueDivision();
        CampaignLeagueDivision next = campaign == null ? null : campaign.getNextLeagueDivision();
        CampaignLeagueDivision locked = campaign == null ? null : campaign.getActiveLeagueSeasonDivision();
        int owned = player == null ? 0 : player.getCollectionSize();

        heading("League placement");
        String caption = current == null ? "First division" : "Current division";
        text(caption + "  ·  By collection size", LEFT, 166, WIDTH, bold(25), ACCENT, SwingConstants.CENTER);
        String nextName = next == null ? CampaignEconomy.LEAGUE_D5_NAME : next.getName();
        String name = current == null ? nextName : current.getName();
        text(name, LEFT, 210, WIDTH, title(54), INK, SwingConstants.LEFT);
        int nextThreshold = next == null ? CampaignEconomy.LEAGUE_D5_MIN_COLLECTION_SIZE : next.getMinimumCollectionSize();
        String entry = current == null ? "Locked  ·  Entry at " + nextThreshold + " cards"
                : "Division " + current.getDivisionNumber() + "  ·  Entry at " + current.getMinimumCollectionSize() + " cards";
        text(entry, LEFT, 257, WIDTH, body(28), BODY, SwingConstants.LEFT);

        boolean topLeague = current != null && next == null;
        int target = topLeague ? current.getMinimumCollectionSize() : nextThreshold;
        text(owned + (owned == 1 ? " card owned" : " cards owned"),
                LEFT, 326, 440, bold(31), INK, SwingConstants.LEFT);
        text(String.valueOf(target), LEFT + 450, 326, WIDTH - 450, bold(26), MUTED, SwingConstants.RIGHT);
        progress(LEFT, 354, WIDTH, 12, owned, target);
        int needed = Math.max(0, target - owned);
        String nextStep = topLeague ? "Top league reached."
                : needed + (needed == 1 ? " more card unlocks " : " more cards unlock ") + nextName + ".";
        text(nextStep, LEFT, 395, WIDTH, body(28), BODY, SwingConstants.LEFT);
        text(seasonHint(campaign, current, locked), LEFT, 434, WIDTH, body(25), MUTED, SwingConstants.LEFT);

        rule(LEFT, RIGHT, 499);
        CampaignLeagueRecord history = current == null ? null : campaign.getLeagueRecord(current);
        if (history != null && history.getSeasonsPlayed() > 0) {
            String division = current.getName();
            if (division.endsWith(" League")) {
                division = division.substring(0, division.length() - " League".length());
            }
            text("Last completed " + division + " season", LEFT, 534, 500, body(25), MUTED, SwingConstants.LEFT);
            text(history.getLastResult(), LEFT + 510, 534, WIDTH - 510, title(38), INK, SwingConstants.RIGHT);
        } else {
            text("No completed season in this division yet.", LEFT, 534, WIDTH, body(25), MUTED, SwingConstants.LEFT);
        }
        int buttonWidth = 160;
        int gap = 16;
        int x = (PAGE_WIDTH - 3 * buttonWidth - 2 * gap) / 2;
        control(divisions, x, 572, buttonWidth, 53, 25);
        control(records, x + buttonWidth + gap, 572, buttonWidth, 53, 25);
        control(collection, x + 2 * (buttonWidth + gap), 572, buttonWidth, 53, 25);
    }

    private static String seasonHint(CampaignMode campaign, CampaignLeagueDivision placement, CampaignLeagueDivision locked) {
        if (locked != null) {
            if (campaign.getActiveLeagueSeason().isTrophyRun()) {
                return placement == null ? "Title run in " + locked.getName() + "."
                        : "Your placement is " + placement.getName() + " during this title run.";
            }
            if (placement != null && !locked.equals(placement)) {
                return "Playing Division " + locked.getDivisionNumber() + " this season. Your new placement starts next season.";
            }
            return "This season stays in Division " + locked.getDivisionNumber() + " through Game 10.";
        }
        if (placement != null) {
            int missing = 0;
            String name = "";
            for (CampaignLeagueDivision division : campaign.getLeagueDivisions()) {
                if (campaign.canStartLeagueTrophyRun(division)) {
                    missing++;
                    name = division.getName();
                }
            }
            if (missing == 1) return "The " + name + " trophy is still available in Divisions.";
            if (missing > 1) return missing + " earlier league trophies are available in Divisions.";
        }
        return "Game 1 locks in your highest qualifying division for all ten games.";
    }
}
