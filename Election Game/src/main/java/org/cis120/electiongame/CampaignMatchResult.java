package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Outcome object for a playable Campaign Mode match.
 *
 * v15.5 also carries a compact aggregate of each player card actually played.
 * The objective evidence holds at most one battle's rounds. Saving persists only progress.
 */
public class CampaignMatchResult {

    public static final String RESULT_COMPLETED = "Completed";
    public static final String RESULT_RESIGNED = "Resigned";
    public static final String RESULT_CANCELLED = "Cancelled";
    public static final String RESULT_ERROR = "Error";

    private final CampaignMatchConfig config;
    private final String resultType;
    private final boolean playerWon;
    private final boolean resigned;
    private final boolean cancelled;

    private final int playerRoundsWon;
    private final int cpuRoundsWon;

    private final String finalScoreText;
    private final String matchLog;
    private final String message;
    private final long completedAtMillis;
    private final List<CardUsageSummary> cardUsageSummaries;
    private final ObjectiveMatch objectiveMatch;

    private CampaignMatchResult(Builder builder) {
        this.config = builder.config;
        this.resultType = cleanOrDefault(builder.resultType, RESULT_COMPLETED);
        this.playerWon = builder.playerWon;
        this.resigned = builder.resigned;
        this.cancelled = builder.cancelled;
        this.playerRoundsWon = Math.max(0, builder.playerRoundsWon);
        this.cpuRoundsWon = Math.max(0, builder.cpuRoundsWon);
        this.finalScoreText = cleanOrDefault(builder.finalScoreText, "");
        this.matchLog = cleanOrDefault(builder.matchLog, "");
        this.message = cleanOrDefault(builder.message, "");
        this.completedAtMillis = builder.completedAtMillis <= 0
                ? System.currentTimeMillis()
                : builder.completedAtMillis;
        this.cardUsageSummaries = immutableUsageCopy(builder.cardUsageSummaries);
        this.objectiveMatch = builder.objectiveMatch;
    }

    public static Builder builder(CampaignMatchConfig config) {
        return new Builder(config);
    }

    public static CampaignMatchResult completed(
            CampaignMatchConfig config, boolean playerWon,
            int playerRoundsWon, int cpuRoundsWon, String finalScoreText
    ) {
        return completed(
                config, playerWon, playerRoundsWon, cpuRoundsWon,
                finalScoreText, Collections.<CardUsageSummary>emptyList()
        );
    }

    public static CampaignMatchResult completed(
            CampaignMatchConfig config, boolean playerWon,
            int playerRoundsWon, int cpuRoundsWon, String finalScoreText,
            List<CardUsageSummary> cardUsageSummaries
    ) {
        return CampaignMatchResult.builder(config)
                .resultType(RESULT_COMPLETED)
                .playerWon(playerWon)
                .playerRoundsWon(playerRoundsWon)
                .cpuRoundsWon(cpuRoundsWon)
                .finalScoreText(finalScoreText)
                .message(playerWon ? "Campaign match won." : "Campaign match lost.")
                .cardUsageSummaries(cardUsageSummaries)
                .build();
    }

    public static CampaignMatchResult resigned(
            CampaignMatchConfig config, int playerRoundsWon,
            int cpuRoundsWon, String finalScoreText
    ) {
        return resigned(
                config, playerRoundsWon, cpuRoundsWon,
                finalScoreText, Collections.<CardUsageSummary>emptyList()
        );
    }

    public static CampaignMatchResult resigned(
            CampaignMatchConfig config, int playerRoundsWon,
            int cpuRoundsWon, String finalScoreText,
            List<CardUsageSummary> cardUsageSummaries
    ) {
        return CampaignMatchResult.builder(config)
                .resultType(RESULT_RESIGNED)
                .playerWon(false)
                .resigned(true)
                .playerRoundsWon(playerRoundsWon)
                .cpuRoundsWon(cpuRoundsWon)
                .finalScoreText(finalScoreText)
                .message("Campaign match resigned.")
                .cardUsageSummaries(cardUsageSummaries)
                .build();
    }

    public static CampaignMatchResult cancelled(CampaignMatchConfig config, String message) {
        return CampaignMatchResult.builder(config)
                .resultType(RESULT_CANCELLED)
                .cancelled(true)
                .message(message)
                .build();
    }

    public static CampaignMatchResult error(CampaignMatchConfig config, String message) {
        return CampaignMatchResult.builder(config)
                .resultType(RESULT_ERROR)
                .cancelled(true)
                .message(message)
                .build();
    }

    public CampaignMatchConfig getConfig() {
        return config;
    }

    public String getResultType() {
        return resultType;
    }

    public boolean didPlayerWin() {
        return playerWon;
    }

    public boolean didPlayerLose() {
        return shouldApplyCampaignResult() && !playerWon;
    }

    public boolean wasResigned() {
        return resigned;
    }

    public boolean wasCancelled() {
        return cancelled;
    }

    public boolean wasError() {
        return RESULT_ERROR.equals(resultType);
    }

    public int getPlayerRoundsWon() {
        return playerRoundsWon;
    }

    public int getCpuRoundsWon() {
        return cpuRoundsWon;
    }

    public String getFinalScoreText() {
        return finalScoreText;
    }

    public String getMatchLog() {
        return matchLog;
    }

    public String getMessage() {
        return message;
    }

    public long getCompletedAtMillis() {
        return completedAtMillis;
    }

    public List<CardUsageSummary> getCardUsageSummaries() {
        return new ArrayList<CardUsageSummary>(cardUsageSummaries);
    }

    public boolean hasCardUsageSummaries() {
        return !cardUsageSummaries.isEmpty();
    }

    ObjectiveMatch getObjectiveMatch() {
        return objectiveMatch;
    }

    /**
     * Campaign rewards should apply for completed matches and resignations.
     * They should not apply if a bridge fails or the launch is cancelled.
     */
    public boolean shouldApplyCampaignResult() {
        return RESULT_COMPLETED.equals(resultType) || RESULT_RESIGNED.equals(resultType);
    }

    public String getSummaryLine() {
        String title = config == null ? "Campaign Match" : config.getMatchTitle();
        String outcome;
        if (wasCancelled()) {
            outcome = resultType;
        } else if (playerWon) {
            outcome = "Win";
        } else {
            outcome = resigned ? "Loss by resignation" : "Loss";
        }
        return title + " - " + outcome + " (" + playerRoundsWon + "-" + cpuRoundsWon + ")";
    }

    @Override
    public String toString() {
        return getSummaryLine();
    }

    private static List<CardUsageSummary> immutableUsageCopy(List<CardUsageSummary> summaries) {
        ArrayList<CardUsageSummary> copy = new ArrayList<CardUsageSummary>();
        if (summaries != null) {
            for (CardUsageSummary summary : summaries) {
                if (summary != null && !summary.getCardName().isEmpty()
                        && summary.getTimesPlayed() > 0) {
                    copy.add(summary);
                }
            }
        }
        return Collections.unmodifiableList(copy);
    }

    private static String cleanOrDefault(String text, String defaultValue) {
        if (text == null || text.trim().isEmpty()) {
            return defaultValue;
        }
        return text.trim();
    }

    /**
     * Immutable per-card aggregate for one match.
     */
    public static final class CardUsageSummary {
        private final String cardName;
        private final int timesPlayed;
        private final int timesWon;
        private final int timesLost;
        private final int marqueePlays;
        private final long totalScore;
        private final int highestScore;
        private final Map<Integer, Integer> electionYearWins;
        private final Map<String, Integer> policyPlayCounts;

        private CardUsageSummary(CardUsageBuilder builder) {
            this.cardName = cleanOrDefault(builder.cardName, "");
            this.timesPlayed = Math.max(0, builder.timesPlayed);
            this.timesWon = Math.max(0, builder.timesWon);
            this.timesLost = Math.max(0, builder.timesLost);
            this.marqueePlays = Math.max(0, Math.min(timesPlayed, builder.marqueePlays));
            this.totalScore = Math.max(0L, builder.totalScore);
            this.highestScore = Math.max(0, builder.highestScore);
            this.electionYearWins = immutableIntegerMap(builder.electionYearWins);
            this.policyPlayCounts = immutableStringMap(builder.policyPlayCounts);
        }

        public static CardUsageBuilder builder(String cardName) {
            return new CardUsageBuilder(cardName);
        }

        public String getCardName() {
            return cardName;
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

        public double getPlayWinPercentage() {
            if (timesPlayed <= 0) {
                return 0.0;
            }
            return timesWon * 100.0 / timesPlayed;
        }

        public int getMarqueePlays() {
            return marqueePlays;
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

        public Map<Integer, Integer> getElectionYearWins() {
            return electionYearWins;
        }

        public Map<String, Integer> getPolicyPlayCounts() {
            return policyPlayCounts;
        }

        private static Map<Integer, Integer> immutableIntegerMap(Map<Integer, Integer> source) {
            TreeMap<Integer, Integer> copy = new TreeMap<Integer, Integer>();
            if (source != null) {
                for (Map.Entry<Integer, Integer> entry : source.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null
                            && entry.getValue() > 0) {
                        copy.put(entry.getKey(), entry.getValue());
                    }
                }
            }
            return Collections.unmodifiableMap(copy);
        }

        private static Map<String, Integer> immutableStringMap(Map<String, Integer> source) {
            TreeMap<String, Integer> copy = new TreeMap<String, Integer>(String.CASE_INSENSITIVE_ORDER);
            if (source != null) {
                for (Map.Entry<String, Integer> entry : source.entrySet()) {
                    String key = entry.getKey() == null ? "" : entry.getKey().trim();
                    if (!key.isEmpty() && entry.getValue() != null && entry.getValue() > 0) {
                        copy.put(key, entry.getValue());
                    }
                }
            }
            return Collections.unmodifiableMap(copy);
        }
    }

    /**
     * Mutable only while ElectionGame aggregates one match.
     */
    public static final class CardUsageBuilder {
        private final String cardName;
        private int timesPlayed;
        private int timesWon;
        private int timesLost;
        private int marqueePlays;
        private long totalScore;
        private int highestScore;
        private final Map<Integer, Integer> electionYearWins =
                new LinkedHashMap<Integer, Integer>();
        private final Map<String, Integer> policyPlayCounts =
                new LinkedHashMap<String, Integer>();

        private CardUsageBuilder(String cardName) {
            this.cardName = cleanOrDefault(cardName, "");
        }

        public CardUsageBuilder recordPlay(
                boolean won,
                boolean marqueePlayed,
                int score,
                int electionYear,
                String firstPolicy,
                String secondPolicy
        ) {
            timesPlayed++;
            if (won) {
                timesWon++;
                increment(electionYearWins, electionYear);
            } else {
                timesLost++;
            }
            if (marqueePlayed) {
                marqueePlays++;
            }
            int cleanScore = Math.max(0, score);
            totalScore += cleanScore;
            highestScore = Math.max(highestScore, cleanScore);
            incrementPolicy(firstPolicy);
            incrementPolicy(secondPolicy);
            return this;
        }

        public CardUsageSummary build() {
            return new CardUsageSummary(this);
        }

        private void incrementPolicy(String policyName) {
            String clean = policyName == null ? "" : policyName.trim();
            if (!clean.isEmpty()) {
                increment(policyPlayCounts, clean);
            }
        }

        private static <K> void increment(Map<K, Integer> map, K key) {
            if (map == null || key == null) {
                return;
            }
            Integer current = map.get(key);
            map.put(key, current == null ? 1 : current + 1);
        }
    }

    public static class Builder {
        private final CampaignMatchConfig config;
        private String resultType = RESULT_COMPLETED;
        private boolean playerWon;
        private boolean resigned;
        private boolean cancelled;
        private int playerRoundsWon;
        private int cpuRoundsWon;
        private String finalScoreText;
        private String matchLog;
        private String message;
        private long completedAtMillis;
        private List<CardUsageSummary> cardUsageSummaries =
                new ArrayList<CardUsageSummary>();
        private ObjectiveMatch objectiveMatch;

        private Builder(CampaignMatchConfig config) {
            this.config = config;
        }

        public Builder resultType(String resultType) {
            this.resultType = resultType;
            return this;
        }

        Builder objectiveMatch(ObjectiveMatch objectiveMatch) {
            this.objectiveMatch = objectiveMatch;
            return this;
        }

        public Builder playerWon(boolean playerWon) {
            this.playerWon = playerWon;
            return this;
        }

        public Builder resigned(boolean resigned) {
            this.resigned = resigned;
            return this;
        }

        public Builder cancelled(boolean cancelled) {
            this.cancelled = cancelled;
            return this;
        }

        public Builder playerRoundsWon(int playerRoundsWon) {
            this.playerRoundsWon = playerRoundsWon;
            return this;
        }

        public Builder cpuRoundsWon(int cpuRoundsWon) {
            this.cpuRoundsWon = cpuRoundsWon;
            return this;
        }

        public Builder finalScoreText(String finalScoreText) {
            this.finalScoreText = finalScoreText;
            return this;
        }

        public Builder matchLog(String matchLog) {
            this.matchLog = matchLog;
            return this;
        }

        public Builder message(String message) {
            this.message = message;
            return this;
        }

        public Builder completedAtMillis(long completedAtMillis) {
            this.completedAtMillis = completedAtMillis;
            return this;
        }

        public Builder cardUsageSummaries(List<CardUsageSummary> cardUsageSummaries) {
            this.cardUsageSummaries = cardUsageSummaries == null
                    ? new ArrayList<CardUsageSummary>()
                    : new ArrayList<CardUsageSummary>(cardUsageSummaries);
            return this;
        }

        public Builder addCardUsageSummary(CardUsageSummary cardUsageSummary) {
            if (cardUsageSummary != null) {
                this.cardUsageSummaries.add(cardUsageSummary);
            }
            return this;
        }

        public CampaignMatchResult build() {
            return new CampaignMatchResult(this);
        }
    }
}
