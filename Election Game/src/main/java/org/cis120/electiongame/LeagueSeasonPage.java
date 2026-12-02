package org.cis120.electiongame;

import java.util.List;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.SwingConstants;

/** Live season record, game payouts and final pack tiers on the right ledger page. */
final class LeagueSeasonPage extends LeaguePage {
    private static final int LEFT_EDGE = 980;
    private static final int TEXT_WIDTH = 708;

    LeagueSeasonPage(CampaignMode campaign, JButton primary) {
        super(true);
        CampaignLeagueSeason season = campaign == null ? null : campaign.getActiveLeagueSeason();
        CampaignLeagueDivision placement = campaign == null ? null : campaign.getCurrentLeagueDivision();
        CampaignLeagueDivision division = season == null ? placement : campaign.getActiveLeagueSeasonDivision();
        boolean locked = season == null && placement == null;
        if (locked && campaign != null) {
            division = campaign.getNextLeagueDivision(); // Show the entry division's reward preview.
        }

        String caption = season == null ? "Season opener" : season.isCompleted() ? "Season complete" : "Season in progress";
        if (season != null && season.isTrophyRun() && division != null) {
            caption = division.getName() + " · Title Run";
        }
        heading(caption);
        if (division == null) {
            text("League unavailable", LEFT_EDGE, 170, TEXT_WIDTH, title(44), INK, SwingConstants.LEFT);
            primary.setEnabled(false);
        } else {
            addOverview(season, division, placement, locked);
            addPayouts(division);
            addSeasonReward(season, division);
        }
        int buttonWidth = 288;
        control(primary, PAGE_WIDTH + (PAGE_WIDTH - buttonWidth) / 2, 548, buttonWidth, 66, 29);
    }

    private void addOverview(CampaignLeagueSeason season, CampaignLeagueDivision division,
                             CampaignLeagueDivision placement, boolean locked) {
        String opponent = division.getDifficulty() + " AI   ·   CPU card pool " + floor(division.getCpuMinimumRating());
        if (season == null) {
            text(locked ? "League locked" : "Game 1 of " + division.getSeasonLength(),
                    LEFT_EDGE, 170, TEXT_WIDTH, title(44), INK, SwingConstants.LEFT);
            if (locked) {
                text(division.getName() + " opens at " + division.getMinimumCollectionSize() + " owned cards.",
                        LEFT_EDGE, 215, TEXT_WIDTH, body(26), BODY, SwingConstants.LEFT);
            }
            text(opponent, LEFT_EDGE, locked ? 249 : 216, TEXT_WIDTH, body(locked ? 24 : 28),
                    BODY, SwingConstants.LEFT);
        } else {
            int wins = season.getWins();
            int losses = season.getLosses();
            text(count(wins, "win", "wins") + "  ·  " + count(losses, "loss", "losses"),
                    LEFT_EDGE, 170, 370, title(44), INK, SwingConstants.LEFT);
            if (season.getGamesPlayed() > 0) {
                int resultWidth = 320;
                text("Last result: " + season.getLastResult(), LEFT_EDGE + TEXT_WIDTH - resultWidth,
                        170, resultWidth, body(23), MUTED, SwingConstants.RIGHT);
            }
            int remaining = season.getSeasonLength() - season.getGamesPlayed();
            String games = season.getGamesPlayed() + " of " + season.getSeasonLength() + " games played";
            if (remaining > 0) {
                games += "   ·   " + remaining + " remaining";
            }
            text(games, LEFT_EDGE, 216, TEXT_WIDTH, body(28), BODY, SwingConstants.LEFT);
            if (!season.isTrophyRun() && (placement == null || !division.getId().equals(placement.getId()))) {
                opponent = division.getName() + "   ·   " + opponent;
            }
            text(opponent, LEFT_EDGE, 249, TEXT_WIDTH, body(24), MUTED, SwingConstants.LEFT);
        }
    }

    private void addPayouts(CampaignLeagueDivision division) {
        text("Game rewards", LEFT_EDGE, 286, TEXT_WIDTH, body(24), ACCENT, SwingConstants.LEFT);
        text("Win", LEFT_EDGE, 321, 52, body(24), BODY, SwingConstants.LEFT);
        amount(division.getWinRewardPC(), 1035, 321, 179, 32, 25);
        text("Loss", 1232, 321, 58, body(24), BODY, SwingConstants.LEFT);
        amount(division.getLossRewardPC(), 1292, 321, 187, 28, 23);
        rule(LEFT_EDGE, LEFT_EDGE + TEXT_WIDTH, 357);
    }

    private void addSeasonReward(CampaignLeagueSeason season, CampaignLeagueDivision division) {
        text("Season reward", LEFT_EDGE, 390, 325, title(32), INK, SwingConstants.LEFT);
        text(CampaignEconomy.LEAGUE_REWARD_PACK_CARD_COUNT + "-card pack   ·   minimum rating",
                1305, 390, 383, body(23), MUTED, SwingConstants.RIGHT);
        int wins = season == null ? 0 : season.getWins();
        List<CampaignLeagueDivision.RewardTier> tiers = division.getRewardTiers();
        for (int i = 0; i < tiers.size(); i++) {
            CampaignLeagueDivision.RewardTier tier = tiers.get(i);
            // Evenly space the printed columns, with the outer columns inset from the page edge.
            int center = tiers.size() == 1 ? LEFT_EDGE + TEXT_WIDTH / 2
                    : 1047 + (int) Math.round(i * 533.0 / (tiers.size() - 1));
            boolean earned = wins >= tier.getWinsRequired();
            text(count(tier.getWinsRequired(), "win", "wins"), center - 65, 437, 130,
                    body(24), earned ? GREEN : MUTED, SwingConstants.CENTER);
            text(floor(tier.getMinimumRating()), center - 65, 471, 130,
                    title(36), earned ? GREEN : INK, SwingConstants.CENTER);
        }
        text(rewardProgress(season, division, wins), LEFT_EDGE, 517, TEXT_WIDTH, body(23),
                GREEN, SwingConstants.LEFT);
    }

    private static String rewardProgress(CampaignLeagueSeason season, CampaignLeagueDivision division, int wins) {
        CampaignLeagueDivision.RewardTier earned = division.getRewardTierForWins(wins);
        CampaignLeagueDivision.RewardTier next = division.getNextRewardTierForWins(wins);
        if (season == null) {
            return next == null ? "" : "Win " + count(next.getWinsRequired(), "game", "games")
                    + " to earn a pack. Claim it after Game " + division.getSeasonLength() + ".";
        }
        if (season.isCompleted()) {
            if (season.isRewardClaimed()) {
                return "Season reward settled.";
            }
            return earned == null ? "No final pack earned. Claim to close the season."
                    : "Claim your " + floor(earned.getMinimumRating()) + " pack to finish this season.";
        }
        String current = earned == null ? "" : "Current pack " + floor(earned.getMinimumRating());
        if (next == null || next.getWinsRequired() - wins > season.getSeasonLength() - season.getGamesPlayed()) {
            return earned == null ? "Finish the season to enter the next one."
                    : current + "   ·   Claim after Game " + season.getSeasonLength() + ".";
        }
        int needed = next.getWinsRequired() - wins;
        String target = count(needed, "more win", "more wins") + " for " + floor(next.getMinimumRating());
        return earned == null ? target + " cards in your final pack." : current + "   ·   " + target;
    }

    private static String count(int value, String singular, String plural) {
        return value + " " + (value == 1 ? singular : plural);
    }

    private static String floor(double minimumRating) {
        return String.format(Locale.US, "%.1f+", minimumRating);
    }
}
