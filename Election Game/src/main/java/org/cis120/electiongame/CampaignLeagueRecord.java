package org.cis120.electiongame;

/**
 * Permanent history for one League Mode division.
 *
 * CampaignLeagueSeason is the current run. CampaignLeagueRecord is the historical
 * summary shown later in League Records / Trophy-style screens.
 */
public class CampaignLeagueRecord {

    private final String divisionId;
    private int seasonsPlayed;
    private int totalWins;
    private int totalLosses;
    private int bestWins;
    private int perfectSeasons;
    private String lastResult;
    private int titles;
    private boolean titleCountLowerBound;

    public CampaignLeagueRecord(String divisionId) {
        this(divisionId, 0, 0, 0, 0, 0, "No seasons played");
    }

    public CampaignLeagueRecord(
            String divisionId, int seasonsPlayed, int totalWins, int totalLosses,
            int bestWins, int perfectSeasons, String lastResult
    ) {
        this.divisionId = CampaignLeagueDivision.cleanId(divisionId);
        this.seasonsPlayed = Math.max(0, seasonsPlayed);
        this.totalWins = Math.max(0, totalWins);
        this.totalLosses = Math.max(0, totalLosses);
        this.bestWins = Math.max(0, bestWins);
        this.perfectSeasons = Math.max(0, perfectSeasons);
        this.lastResult = cleanLastResult(lastResult);
        recoverLegacyTitles();
    }

    public String getDivisionId() {
        return divisionId;
    }

    public int getSeasonsPlayed() {
        return seasonsPlayed;
    }

    public int getTotalWins() {
        return totalWins;
    }

    public int getTotalLosses() {
        return totalLosses;
    }

    public int getBestWins() {
        return bestWins;
    }

    public int getPerfectSeasons() {
        return perfectSeasons;
    }

    public int getTitles() {
        return titles;
    }

    public boolean isTitleCountLowerBound() {
        return titleCountLowerBound;
    }

    public String getLastResult() {
        return lastResult;
    }

    public String getTotalRecordText() {
        return totalWins + "-" + totalLosses;
    }

    public double getWinPercentage() {
        int totalGames = totalWins + totalLosses;
        if (totalGames <= 0) {
            return 0.0;
        }
        return totalWins * 100.0 / totalGames;
    }

    public void recordCompletedSeason(CampaignLeagueSeason season) {
        if (season == null || !divisionId.equalsIgnoreCase(season.getDivisionId())) {
            return;
        }

        seasonsPlayed++;
        totalWins += season.getWins();
        totalLosses += season.getLosses();
        bestWins = Math.max(bestWins, season.getWins());
        if (season.getWins() >= CampaignLeagueDivision.THIRD_REWARD_WIN_THRESHOLD) {
            titles++;
        }
        if (season.getWins() >= season.getSeasonLength()) {
            perfectSeasons++;
        }
        lastResult = season.getWins() + "-" + season.getLosses();
    }

    public String toSaveString() {
        return divisionId + "|" + seasonsPlayed + "|" + totalWins + "|" + totalLosses
                + "|" + bestWins + "|" + perfectSeasons + "|" + sanitizeSaveText(lastResult)
                + "|" + titles + "|" + titleCountLowerBound;
    }

    public static CampaignLeagueRecord fromSaveString(String saveString) {
        if (saveString == null || saveString.trim().isEmpty()) {
            return null;
        }
        String[] parts = saveString.split("\\|", -1);
        if (parts.length < 1) {
            return null;
        }

        String divisionId = CampaignLeagueDivision.cleanId(parts[0]);
        if (divisionId.isEmpty()) {
            return null;
        }

        int seasonsPlayed = parts.length > 1 ? parseNonNegativeInt(parts[1], 0) : 0;
        int totalWins = parts.length > 2 ? parseNonNegativeInt(parts[2], 0) : 0;
        int totalLosses = parts.length > 3 ? parseNonNegativeInt(parts[3], 0) : 0;
        int bestWins = parts.length > 4 ? parseNonNegativeInt(parts[4], 0) : 0;
        int perfectSeasons = parts.length > 5 ? parseNonNegativeInt(parts[5], 0) : 0;
        String lastResult = parts.length > 6 ? parts[6] : "No seasons played";

        CampaignLeagueRecord record = new CampaignLeagueRecord(
                divisionId, seasonsPlayed, totalWins, totalLosses,
                bestWins, perfectSeasons, lastResult
        );
        if (parts.length >= 9) {
            int savedTitles = parseNonNegativeInt(parts[7], -1);
            if (savedTitles >= 0 && ("true".equals(parts[8]) || "false".equals(parts[8]))) {
                record.titles = savedTitles;
                record.titleCountLowerBound = Boolean.parseBoolean(parts[8]);
            }
        }
        return record;
    }

    /** Old ten-game records stored total wins, perfect seasons, the best season and the last score.
     *  A 9-1 and a 10-0 both win a trophy. Some older histories admit multiple title totals. */
    private void recoverLegacyTitles() {
        final int seasonLength = 10;
        final int titleThreshold = 9;
        titles = Math.max(perfectSeasons, bestWins >= titleThreshold ? 1 : 0);
        if (bestWins < titleThreshold && perfectSeasons == 0) return;
        titleCountLowerBound = seasonsPlayed > titles;
        if ((long) seasonsPlayed * seasonLength != (long) totalWins + totalLosses
                || bestWins > seasonLength || perfectSeasons > seasonsPlayed
                || (bestWins == seasonLength) != (perfectSeasons > 0)) return;

        // Remove every 10-0 and, when available, the last non-perfect season with its known score.
        long remaining = seasonsPlayed - perfectSeasons;
        long wins = totalWins - (long) perfectSeasons * seasonLength;
        int known = perfectSeasons;
        String[] last = lastResult.split("-", -1);
        int lastWins = last.length == 2 ? parseNonNegativeInt(last[0], -1) : -1;
        int lastLosses = last.length == 2 ? parseNonNegativeInt(last[1], -1) : -1;
        boolean knowLast = lastWins >= 0 && lastLosses >= 0 && (long) lastWins + lastLosses == seasonLength;
        if (knowLast && lastWins < seasonLength) {
            remaining--;
            wins -= lastWins;
            if (lastWins == titleThreshold) known++;
        }
        if (remaining < 0 || wins < 0 || wins > remaining * titleThreshold) return;

        // A non-title season supplies at most eight wins; a 9-1 supplies one additional win.
        long minimum = Math.max(0L, wins - remaining * (titleThreshold - 1));
        long maximum = Math.min(remaining, wins / titleThreshold);
        if (bestWins == titleThreshold && !(knowLast && lastWins == titleThreshold)) {
            minimum = Math.max(1L, minimum);
        }
        if (minimum <= maximum && known + minimum >= titles) {
            titles = (int) (known + minimum);
            titleCountLowerBound = minimum != maximum;
        }
    }



    private static String cleanLastResult(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "No seasons played";
        }
        return text.trim();
    }

    private static int parseNonNegativeInt(String text, int defaultValue) {
        if (text == null || text.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            int value = Integer.parseInt(text.trim());
            return value < 0 ? defaultValue : value;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static String sanitizeSaveText(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("|", " ").replace(";", " ").replace("\n", " ").replace("\r", " ").trim();
    }
}
