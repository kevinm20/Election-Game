package org.cis120.electiongame;

import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Persistent Campaign-specific history for one candidate card.
 *
 * President remains the universal gameplay/card-definition class. This record
 * belongs to one Campaign save and is linked to a President through the
 * candidate's canonical name.
 *
 * v15.5 adds permanent playable-match usage statistics. Match-level usage and
 * mode counts are retained, while the headline record is intentionally based on
 * actual card appearances: times played, round wins, round losses, and play win
 * percentage.
 */
public final class CampaignCardRecord {

    public static final long UNKNOWN_TIME = -1L;
    private static final String SAVE_ROW_VERSION = "2";
    private static final String LEGACY_SAVE_ROW_VERSION = "1";

    /**
     * Stable categories for the first time a card entered this Campaign save.
     * Enum names are persisted, so existing names should not be changed later.
     */
    public enum Source {
        STARTER_DECK("Starter Deck"),
        CAMPAIGN_TRAIL_PACK("Campaign Trail Pack"),
        FILLER_PACK("Filler Pack"),
        STAR_PACK("Star Pack"),
        STANDARD_PACK("Standard Pack"),
        ELITE_PACK("Elite Pack"),
        ERA_PROSPECT_PACK("Era Prospect Pack"),
        TAG_PROSPECT_PACK("Tag Prospect Pack"),
        STATE_CAMPAIGN_TRAIL_PACK("State Campaign Trail Pack"),
        IDEOLOGY_STAR_PACK("Ideology Star Pack"),
        LEAGUE_REWARD("League Reward"),
        TOURNAMENT_SOUVENIR("Tournament Souvenir"),
        TOURNAMENT_CHAMPION("Tournament Champion"),
        SET_REWARD("Set Reward"),
        LEGACY_SAVE("Legacy Save"),
        DEBUG_OR_TEST_GRANT("Debug/Test Grant"),
        UNKNOWN("Unknown");

        private final String displayName;

        Source(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getSaveToken() {
            return name();
        }

        public static Source fromSaveToken(String token) {
            if (token == null || token.trim().isEmpty()) {
                return UNKNOWN;
            }
            try {
                return Source.valueOf(token.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return UNKNOWN;
            }
        }
    }

    private final String cardName;
    private Source firstAcquiredSource;
    private long firstAcquiredCampaignMillis;
    private long firstAcquiredEpochMillis;
    private boolean favorite;

    // Match-level usage. There is deliberately no stored "games lost when used"
    // field; it was removed from the v15.5 design.
    private int gamesUsed;
    private int gamesWonWhenUsed;
    private int quickPlayGamesUsed;
    private int leagueGamesUsed;
    private int tournamentGamesUsed;

    // Actual per-card-play record: the central v15.5 stat line.
    private int timesPlayed;
    private int timesWon;
    private int timesLost;
    private int marqueePlays;
    private long totalScore;
    private int highestScore;

    private long lastUsedCampaignMillis;
    private long lastUsedEpochMillis;
    private int tournamentTitlesWhenUsed;
    private int leagueSeasonsUsed;
    private String lastCountedLeagueSeasonKey;

    private Map<Integer, Integer> electionYearWins;
    private Map<String, Integer> policyPlayCounts;

    public CampaignCardRecord(
            String cardName,
            Source firstAcquiredSource,
            long firstAcquiredCampaignMillis,
            long firstAcquiredEpochMillis
    ) {
        this(
                cardName,
                firstAcquiredSource,
                firstAcquiredCampaignMillis,
                firstAcquiredEpochMillis,
                false,
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0L, 0,
                UNKNOWN_TIME, UNKNOWN_TIME, 0, 0, "",
                null, null
        );
    }

    private CampaignCardRecord(
            String cardName,
            Source firstAcquiredSource,
            long firstAcquiredCampaignMillis,
            long firstAcquiredEpochMillis,
            boolean favorite,
            int gamesUsed,
            int gamesWonWhenUsed,
            int quickPlayGamesUsed,
            int leagueGamesUsed,
            int tournamentGamesUsed,
            int timesPlayed,
            int timesWon,
            int timesLost,
            int marqueePlays,
            long totalScore,
            int highestScore,
            long lastUsedCampaignMillis,
            long lastUsedEpochMillis,
            int tournamentTitlesWhenUsed,
            int leagueSeasonsUsed,
            String lastCountedLeagueSeasonKey,
            Map<Integer, Integer> electionYearWins,
            Map<String, Integer> policyPlayCounts
    ) {
        this.cardName = cleanCardName(cardName);
        this.firstAcquiredSource = firstAcquiredSource == null
                ? Source.UNKNOWN
                : firstAcquiredSource;
        this.firstAcquiredCampaignMillis = cleanOptionalTime(firstAcquiredCampaignMillis);
        this.firstAcquiredEpochMillis = cleanOptionalTime(firstAcquiredEpochMillis);
        this.favorite = favorite;

        this.gamesUsed = cleanCount(gamesUsed);
        this.gamesWonWhenUsed = Math.min(this.gamesUsed, cleanCount(gamesWonWhenUsed));
        this.quickPlayGamesUsed = cleanCount(quickPlayGamesUsed);
        this.leagueGamesUsed = cleanCount(leagueGamesUsed);
        this.tournamentGamesUsed = cleanCount(tournamentGamesUsed);

        this.timesPlayed = cleanCount(timesPlayed);
        this.timesWon = cleanCount(timesWon);
        this.timesLost = cleanCount(timesLost);
        int resolvedPlays = this.timesWon + this.timesLost;
        if (resolvedPlays > this.timesPlayed) {
            this.timesPlayed = resolvedPlays;
        }
        this.marqueePlays = Math.min(this.timesPlayed, cleanCount(marqueePlays));
        this.totalScore = Math.max(0L, totalScore);
        this.highestScore = cleanCount(highestScore);

        this.lastUsedCampaignMillis = cleanOptionalTime(lastUsedCampaignMillis);
        this.lastUsedEpochMillis = cleanOptionalTime(lastUsedEpochMillis);
        this.tournamentTitlesWhenUsed = cleanCount(tournamentTitlesWhenUsed);
        this.leagueSeasonsUsed = cleanCount(leagueSeasonsUsed);
        this.lastCountedLeagueSeasonKey = cleanLabel(lastCountedLeagueSeasonKey);

        this.electionYearWins = cleanElectionYearMap(electionYearWins);
        this.policyPlayCounts = cleanPolicyMap(policyPlayCounts);
    }

    public static CampaignCardRecord legacy(String cardName) {
        return new CampaignCardRecord(
                cardName,
                Source.LEGACY_SAVE,
                UNKNOWN_TIME,
                UNKNOWN_TIME
        );
    }

    public static CampaignCardRecord unknown(String cardName) {
        return new CampaignCardRecord(
                cardName,
                Source.UNKNOWN,
                UNKNOWN_TIME,
                UNKNOWN_TIME
        );
    }

    public CampaignCardRecord copy() {
        return new CampaignCardRecord(
                cardName,
                firstAcquiredSource,
                firstAcquiredCampaignMillis,
                firstAcquiredEpochMillis,
                favorite,
                gamesUsed,
                gamesWonWhenUsed,
                quickPlayGamesUsed,
                leagueGamesUsed,
                tournamentGamesUsed,
                timesPlayed,
                timesWon,
                timesLost,
                marqueePlays,
                totalScore,
                highestScore,
                lastUsedCampaignMillis,
                lastUsedEpochMillis,
                tournamentTitlesWhenUsed,
                leagueSeasonsUsed,
                lastCountedLeagueSeasonKey,
                electionYearWins,
                policyPlayCounts
        );
    }

    public String getCardName() {
        return cardName;
    }

    public Source getFirstAcquiredSource() {
        return firstAcquiredSource;
    }

    public String getFirstAcquiredSourceDisplayName() {
        return firstAcquiredSource.getDisplayName();
    }

    public long getFirstAcquiredCampaignMillis() {
        return firstAcquiredCampaignMillis;
    }

    public long getFirstAcquiredEpochMillis() {
        return firstAcquiredEpochMillis;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public int getGamesUsed() {
        return gamesUsed;
    }

    public int getGamesWonWhenUsed() {
        return gamesWonWhenUsed;
    }

    public int getQuickPlayGamesUsed() {
        return quickPlayGamesUsed;
    }

    public int getLeagueGamesUsed() {
        return leagueGamesUsed;
    }

    public int getTournamentGamesUsed() {
        return tournamentGamesUsed;
    }

    public int getTimesPlayed() {
        return timesPlayed;
    }

    public int getTimesWon() {
        return timesWon;
    }

    public int getTimesLost() {
        return timesLost;
    }

    /**
     * Headline win percentage for v15.6: round wins divided by actual card plays.
     */
    public double getPlayWinPercentage() {
        if (timesPlayed <= 0) {
            return 0.0;
        }
        return timesWon * 100.0 / timesPlayed;
    }

    public String getPlayRecordText() {
        return timesWon + "-" + timesLost;
    }

    public int getMarqueePlays() {
        return marqueePlays;
    }

    public double getMarqueePlayPercentage() {
        if (timesPlayed <= 0) {
            return 0.0;
        }
        return marqueePlays * 100.0 / timesPlayed;
    }

    public long getTotalScore() {
        return totalScore;
    }

    public double getAverageScore() {
        if (timesPlayed <= 0) {
            return 0.0;
        }
        return totalScore * 1.0 / timesPlayed;
    }

    public int getHighestScore() {
        return highestScore;
    }

    public long getLastUsedCampaignMillis() {
        return lastUsedCampaignMillis;
    }

    public long getLastUsedEpochMillis() {
        return lastUsedEpochMillis;
    }

    public int getTournamentTitlesWhenUsed() {
        return tournamentTitlesWhenUsed;
    }

    public int getLeagueSeasonsUsed() {
        return leagueSeasonsUsed;
    }

    public Map<Integer, Integer> getElectionYearWins() {
        return Collections.unmodifiableMap(new TreeMap<Integer, Integer>(electionYearWins));
    }

    public Map<String, Integer> getPolicyPlayCounts() {
        return Collections.unmodifiableMap(new TreeMap<String, Integer>(policyPlayCounts));
    }

    public int getMostWonElectionYear() {
        int bestYear = -1;
        int bestWins = 0;
        for (Map.Entry<Integer, Integer> entry : electionYearWins.entrySet()) {
            int year = entry.getKey() == null ? -1 : entry.getKey();
            int wins = entry.getValue() == null ? 0 : entry.getValue();
            if (wins > bestWins || (wins == bestWins && wins > 0 && year < bestYear)) {
                bestYear = year;
                bestWins = wins;
            }
        }
        return bestYear;
    }

    public int getMostWonElectionYearWins() {
        int year = getMostWonElectionYear();
        return year < 0 ? 0 : getCount(electionYearWins, year);
    }

    /**
     * Sorted high-to-low by play count, then alphabetically for stable UI output.
     */
    public List<Map.Entry<String, Integer>> getTopPolicies(int limit) {
        ArrayList<Map.Entry<String, Integer>> entries =
                new ArrayList<Map.Entry<String, Integer>>();
        for (Map.Entry<String, Integer> entry : policyPlayCounts.entrySet()) {
            entries.add(new AbstractMap.SimpleImmutableEntry<String, Integer>(
                    entry.getKey(), entry.getValue()
            ));
        }
        Collections.sort(entries, new Comparator<Map.Entry<String, Integer>>() {
            @Override
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                int countA = a == null || a.getValue() == null ? 0 : a.getValue();
                int countB = b == null || b.getValue() == null ? 0 : b.getValue();
                if (countA != countB) {
                    return countB - countA;
                }
                String nameA = a == null || a.getKey() == null ? "" : a.getKey();
                String nameB = b == null || b.getKey() == null ? "" : b.getKey();
                return nameA.compareToIgnoreCase(nameB);
            }
        });

        int cleanLimit = Math.max(0, limit);
        if (entries.size() > cleanLimit) {
            return new ArrayList<Map.Entry<String, Integer>>(entries.subList(0, cleanLimit));
        }
        return entries;
    }

    /**
     * Records first acquisition only when this record has no prior acquisition.
     * This preserves lifetime history if a card is later removed and reacquired.
     */
    public void recordFirstAcquisition(
            Source source, long campaignMillis, long epochMillis
    ) {
        if (hasFirstAcquisition()) {
            return;
        }
        firstAcquiredSource = source == null ? Source.UNKNOWN : source;
        firstAcquiredCampaignMillis = cleanOptionalTime(campaignMillis);
        firstAcquiredEpochMillis = cleanOptionalTime(epochMillis);
    }

    public boolean hasFirstAcquisition() {
        return firstAcquiredSource != Source.UNKNOWN
                || firstAcquiredCampaignMillis >= 0L
                || firstAcquiredEpochMillis >= 0L;
    }

    /**
     * Applies one playable Campaign match's compact per-card usage summary.
     */
    public void recordPlayableMatchUsage(
            String matchType,
            boolean matchWon,
            int addedTimesPlayed,
            int addedTimesWon,
            int addedTimesLost,
            int addedMarqueePlays,
            long addedTotalScore,
            int addedHighestScore,
            Map<Integer, Integer> addedElectionYearWins,
            Map<String, Integer> addedPolicyPlayCounts,
            long usedAtCampaignMillis,
            long usedAtEpochMillis,
            boolean tournamentTitleWon,
            String leagueSeasonKey
    ) {
        int cleanPlays = cleanCount(addedTimesPlayed);
        int cleanWins = cleanCount(addedTimesWon);
        int cleanLosses = cleanCount(addedTimesLost);
        int resolvedPlays = cleanWins + cleanLosses;
        if (cleanPlays < resolvedPlays) {
            cleanPlays = resolvedPlays;
        }
        if (cleanPlays <= 0) {
            return;
        }

        gamesUsed++;
        if (matchWon) {
            gamesWonWhenUsed++;
        }

        if (CampaignMatchConfig.MATCH_TYPE_LEAGUE.equals(matchType)) {
            leagueGamesUsed++;
            String cleanSeasonKey = cleanLabel(leagueSeasonKey);
            if (!cleanSeasonKey.isEmpty()
                    && !cleanSeasonKey.equals(lastCountedLeagueSeasonKey)) {
                leagueSeasonsUsed++;
                lastCountedLeagueSeasonKey = cleanSeasonKey;
            }
        } else if (CampaignMatchConfig.MATCH_TYPE_TOURNAMENT.equals(matchType)) {
            tournamentGamesUsed++;
        } else {
            quickPlayGamesUsed++;
        }

        timesPlayed += cleanPlays;
        timesWon += cleanWins;
        timesLost += cleanLosses;
        marqueePlays += Math.min(cleanPlays, cleanCount(addedMarqueePlays));
        totalScore += Math.max(0L, addedTotalScore);
        highestScore = Math.max(highestScore, cleanCount(addedHighestScore));

        mergeCounts(electionYearWins, addedElectionYearWins);
        mergeCounts(policyPlayCounts, addedPolicyPlayCounts);

        lastUsedCampaignMillis = cleanOptionalTime(usedAtCampaignMillis);
        lastUsedEpochMillis = cleanOptionalTime(usedAtEpochMillis);
        if (tournamentTitleWon) {
            tournamentTitlesWhenUsed++;
        }
    }

    /**
     * Fixed historical wording, such as "2 hrs, 8 min into campaign".
     */
    public String getFirstAcquiredCampaignText() {
        if (firstAcquiredCampaignMillis < 0L) {
            return "Unknown";
        }
        if (firstAcquiredCampaignMillis < 60000L) {
            return "At campaign start";
        }
        return formatDuration(firstAcquiredCampaignMillis) + " into campaign";
    }

    public String getLastUsedCampaignText(long currentCampaignMillis) {
        if (lastUsedCampaignMillis < 0L) {
            return "Never used";
        }
        long elapsed = Math.max(0L, currentCampaignMillis - lastUsedCampaignMillis);
        if (elapsed < 60000L) {
            return "Just now";
        }
        return formatDuration(elapsed) + " ago";
    }

    /**
     * Compact, delimiter-safe row. v2 appends usage statistics while v1 rows
     * remain fully readable.
     */
    public String toSaveString() {
        return SAVE_ROW_VERSION
                + "|" + encodeText(cardName)
                + "|" + firstAcquiredSource.getSaveToken()
                + "|" + firstAcquiredCampaignMillis
                + "|" + firstAcquiredEpochMillis
                + "|" + favorite
                + "|" + gamesUsed
                + "|" + gamesWonWhenUsed
                + "|" + quickPlayGamesUsed
                + "|" + leagueGamesUsed
                + "|" + tournamentGamesUsed
                + "|" + timesPlayed
                + "|" + timesWon
                + "|" + timesLost
                + "|" + marqueePlays
                + "|" + totalScore
                + "|" + highestScore
                + "|" + lastUsedCampaignMillis
                + "|" + lastUsedEpochMillis
                + "|" + tournamentTitlesWhenUsed
                + "|" + leagueSeasonsUsed
                + "|" + encodeText(lastCountedLeagueSeasonKey)
                + "|" + encodeText(serializeIntegerCounts(electionYearWins))
                + "|" + encodeText(serializeStringCounts(policyPlayCounts));
    }

    public static CampaignCardRecord fromSaveString(String row) {
        if (row == null || row.trim().isEmpty()) {
            return null;
        }

        String[] parts = row.split("\\|", -1);
        if (parts.length < 6) {
            return null;
        }

        try {
            if (LEGACY_SAVE_ROW_VERSION.equals(parts[0])) {
                return parseLegacyV1(parts);
            }
            if (!SAVE_ROW_VERSION.equals(parts[0]) || parts.length < 24) {
                return null;
            }

            String cardName = decodeText(parts[1]);
            if (cardName.trim().isEmpty()) {
                return null;
            }

            return new CampaignCardRecord(
                    cardName,
                    Source.fromSaveToken(parts[2]),
                    parseTime(parts[3]),
                    parseTime(parts[4]),
                    Boolean.parseBoolean(parts[5]),
                    parseCount(parts[6]),
                    parseCount(parts[7]),
                    parseCount(parts[8]),
                    parseCount(parts[9]),
                    parseCount(parts[10]),
                    parseCount(parts[11]),
                    parseCount(parts[12]),
                    parseCount(parts[13]),
                    parseCount(parts[14]),
                    parseNonNegativeLong(parts[15]),
                    parseCount(parts[16]),
                    parseTime(parts[17]),
                    parseTime(parts[18]),
                    parseCount(parts[19]),
                    parseCount(parts[20]),
                    decodeText(parts[21]),
                    parseIntegerCounts(decodeText(parts[22])),
                    parseStringCounts(decodeText(parts[23]))
            );
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static CampaignCardRecord parseLegacyV1(String[] parts) {
        if (parts == null || parts.length < 6) {
            return null;
        }
        String cardName = decodeText(parts[1]);
        if (cardName.trim().isEmpty()) {
            return null;
        }
        CampaignCardRecord record = new CampaignCardRecord(
                cardName,
                Source.fromSaveToken(parts[2]),
                parseTime(parts[3]),
                parseTime(parts[4])
        );
        record.setFavorite(Boolean.parseBoolean(parts[5]));
        return record;
    }

    public static String normalizeCardName(String cardName) {
        return cleanCardName(cardName).toLowerCase(Locale.ROOT);
    }

    static String encodeText(String text) {
        String safe = text == null ? "" : text;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                safe.getBytes(StandardCharsets.UTF_8)
        );
    }

    static String decodeText(String encoded) {
        byte[] bytes = Base64.getUrlDecoder().decode(encoded == null ? "" : encoded.trim());
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static String serializeIntegerCounts(Map<Integer, Integer> counts) {
        StringBuilder builder = new StringBuilder();
        TreeMap<Integer, Integer> sorted = new TreeMap<Integer, Integer>();
        if (counts != null) {
            sorted.putAll(counts);
        }
        for (Map.Entry<Integer, Integer> entry : sorted.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null || entry.getValue() <= 0) {
                continue;
            }
            builder.append(entry.getKey()).append('\t').append(entry.getValue()).append('\n');
        }
        return builder.toString();
    }

    private static String serializeStringCounts(Map<String, Integer> counts) {
        StringBuilder builder = new StringBuilder();
        TreeMap<String, Integer> sorted = new TreeMap<String, Integer>(String.CASE_INSENSITIVE_ORDER);
        if (counts != null) {
            sorted.putAll(counts);
        }
        for (Map.Entry<String, Integer> entry : sorted.entrySet()) {
            String key = cleanLabel(entry.getKey());
            int value = entry.getValue() == null ? 0 : entry.getValue();
            if (key.isEmpty() || value <= 0) {
                continue;
            }
            builder.append(encodeText(key)).append('\t').append(value).append('\n');
        }
        return builder.toString();
    }

    private static Map<Integer, Integer> parseIntegerCounts(String text) {
        LinkedHashMap<Integer, Integer> result = new LinkedHashMap<Integer, Integer>();
        if (text == null || text.isEmpty()) {
            return result;
        }
        String[] lines = text.split("\\n");
        for (String line : lines) {
            String[] fields = line.split("\\t", -1);
            if (fields.length != 2) {
                continue;
            }
            try {
                int key = Integer.parseInt(fields[0].trim());
                int value = parseCount(fields[1]);
                if (value > 0) {
                    result.put(key, value);
                }
            } catch (NumberFormatException ignored) {
                // Skip one malformed aggregate without losing the whole record.
            }
        }
        return result;
    }

    private static Map<String, Integer> parseStringCounts(String text) {
        LinkedHashMap<String, Integer> result = new LinkedHashMap<String, Integer>();
        if (text == null || text.isEmpty()) {
            return result;
        }
        String[] lines = text.split("\\n");
        for (String line : lines) {
            String[] fields = line.split("\\t", -1);
            if (fields.length != 2) {
                continue;
            }
            try {
                String key = cleanLabel(decodeText(fields[0]));
                int value = parseCount(fields[1]);
                if (!key.isEmpty() && value > 0) {
                    result.put(key, value);
                }
            } catch (RuntimeException ignored) {
                // Skip one malformed aggregate without losing the whole record.
            }
        }
        return result;
    }

    private static Map<Integer, Integer> cleanElectionYearMap(Map<Integer, Integer> raw) {
        TreeMap<Integer, Integer> result = new TreeMap<Integer, Integer>();
        if (raw == null) {
            return result;
        }
        for (Map.Entry<Integer, Integer> entry : raw.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            int count = cleanCount(entry.getValue());
            if (count > 0) {
                result.put(entry.getKey(), count);
            }
        }
        return result;
    }

    private static Map<String, Integer> cleanPolicyMap(Map<String, Integer> raw) {
        TreeMap<String, Integer> result = new TreeMap<String, Integer>(String.CASE_INSENSITIVE_ORDER);
        if (raw == null) {
            return result;
        }
        for (Map.Entry<String, Integer> entry : raw.entrySet()) {
            String key = cleanLabel(entry.getKey());
            int count = entry.getValue() == null ? 0 : cleanCount(entry.getValue());
            if (!key.isEmpty() && count > 0) {
                result.put(key, count);
            }
        }
        return result;
    }

    private static <K> void mergeCounts(Map<K, Integer> target, Map<K, Integer> added) {
        if (target == null || added == null) {
            return;
        }
        for (Map.Entry<K, Integer> entry : added.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null || entry.getValue() <= 0) {
                continue;
            }
            int prior = getCount(target, entry.getKey());
            target.put(entry.getKey(), prior + entry.getValue());
        }
    }

    private static <K> int getCount(Map<K, Integer> map, K key) {
        if (map == null || key == null) {
            return 0;
        }
        Integer value = map.get(key);
        return value == null ? 0 : Math.max(0, value);
    }

    private static long parseTime(String text) {
        try {
            return cleanOptionalTime(Long.parseLong(text == null ? "-1" : text.trim()));
        } catch (NumberFormatException e) {
            return UNKNOWN_TIME;
        }
    }

    private static long parseNonNegativeLong(String text) {
        try {
            return Math.max(0L, Long.parseLong(text == null ? "0" : text.trim()));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static int parseCount(String text) {
        try {
            return cleanCount(Integer.parseInt(text == null ? "0" : text.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int cleanCount(int count) {
        return Math.max(0, count);
    }

    private static long cleanOptionalTime(long time) {
        return time < 0L ? UNKNOWN_TIME : time;
    }

    private static String cleanCardName(String cardName) {
        return cardName == null ? "" : cardName.trim();
    }

    private static String cleanLabel(String label) {
        return label == null ? "" : label.trim();
    }

    private static String formatDuration(long millis) {
        long totalMinutes = Math.max(0L, millis) / 60000L;
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;

        if (hours <= 0L) {
            return totalMinutes + " min";
        }
        String hourText = hours == 1L ? "1 hr" : hours + " hrs";
        if (minutes <= 0L) {
            return hourText;
        }
        return hourText + ", " + minutes + " min";
    }
}
