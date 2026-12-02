package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Static definition for one Campaign Mode league division.
 *
 * League Mode is intentionally different from Quick Play and tournaments:
 * it is a full-collection grind. The player does not build a special 10-card
 * league deck. Instead, the division they are assigned to depends on total
 * collection size, and each season uses the player's whole owned collection.
 *
 * This class stores the stable rules for a division: collection gate, season
 * length, rough CPU difficulty label, exact CPU AI strength, per-game PC payouts,
 * and the final reward-pack
 * tiers earned at 3+, 6+, and 9+ wins.
 */
public class CampaignLeagueDivision {

    public static final int DEFAULT_SEASON_LENGTH = CampaignEconomy.LEAGUE_DEFAULT_SEASON_LENGTH;
    public static final double DEFAULT_CPU_MIN_RATING = CampaignEconomy.LEAGUE_DEFAULT_CPU_MIN_RATING;
    public static final int FIRST_REWARD_WIN_THRESHOLD = CampaignEconomy.LEAGUE_FIRST_REWARD_WIN_THRESHOLD;
    public static final int SECOND_REWARD_WIN_THRESHOLD = CampaignEconomy.LEAGUE_SECOND_REWARD_WIN_THRESHOLD;
    public static final int THIRD_REWARD_WIN_THRESHOLD = CampaignEconomy.LEAGUE_THIRD_REWARD_WIN_THRESHOLD;

    private final String id;
    private final int divisionNumber;
    private final String name;
    private final int minimumCollectionSize;
    private final int seasonLength;
    private final String difficulty;
    private final double cpuMinimumRating;
    private final double cpuAiDifficulty;
    private final int winRewardPC;
    private final int lossRewardPC;
    private final List<RewardTier> rewardTiers;

    public CampaignLeagueDivision(
            String id, int divisionNumber, String name, int minimumCollectionSize,
            String difficulty, int winRewardPC, int lossRewardPC,
            RewardTier... rewardTiers
    ) {
        this(
                id, divisionNumber, name, minimumCollectionSize, DEFAULT_SEASON_LENGTH,
                difficulty, DEFAULT_CPU_MIN_RATING, CampaignEconomy.getCpuAiDifficulty(difficulty),
                winRewardPC, lossRewardPC, rewardTiers
        );
    }

    public CampaignLeagueDivision(
            String id, int divisionNumber, String name, int minimumCollectionSize,
            int seasonLength, String difficulty, double cpuMinimumRating,
            int winRewardPC, int lossRewardPC, RewardTier... rewardTiers
    ) {
        this(
                id, divisionNumber, name, minimumCollectionSize, seasonLength,
                difficulty, cpuMinimumRating, CampaignEconomy.getCpuAiDifficulty(difficulty),
                winRewardPC, lossRewardPC, rewardTiers
        );
    }

    public CampaignLeagueDivision(
            String id, int divisionNumber, String name, int minimumCollectionSize,
            String difficulty, double cpuMinimumRating, double cpuAiDifficulty,
            int winRewardPC, int lossRewardPC, RewardTier... rewardTiers
    ) {
        this(
                id, divisionNumber, name, minimumCollectionSize, DEFAULT_SEASON_LENGTH,
                difficulty, cpuMinimumRating, cpuAiDifficulty,
                winRewardPC, lossRewardPC, rewardTiers
        );
    }

    public CampaignLeagueDivision(
            String id, int divisionNumber, String name, int minimumCollectionSize,
            int seasonLength, String difficulty, double cpuMinimumRating, double cpuAiDifficulty,
            int winRewardPC, int lossRewardPC, RewardTier... rewardTiers
    ) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("League division id cannot be blank.");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("League division name cannot be blank.");
        }

        this.id = cleanId(id);
        this.divisionNumber = divisionNumber;
        this.name = name.trim();
        this.minimumCollectionSize = Math.max(0, minimumCollectionSize);
        this.seasonLength = Math.max(1, seasonLength);
        this.difficulty = normalizeDifficulty(difficulty);
        this.cpuMinimumRating = Math.max(0.0, cpuMinimumRating);
        this.cpuAiDifficulty = clampCpuAiDifficulty(cpuAiDifficulty);
        this.winRewardPC = Math.max(0, winRewardPC);
        this.lossRewardPC = Math.max(0, lossRewardPC);

        ArrayList<RewardTier> tiers = new ArrayList<RewardTier>();
        if (rewardTiers != null) {
            for (RewardTier tier : rewardTiers) {
                if (tier != null) {
                    tiers.add(tier);
                }
            }
        }
        Collections.sort(tiers);
        this.rewardTiers = Collections.unmodifiableList(tiers);
    }

    public String getId() {
        return id;
    }

    public int getDivisionNumber() {
        return divisionNumber;
    }

    public String getName() {
        return name;
    }

    public int getMinimumCollectionSize() {
        return minimumCollectionSize;
    }

    public int getSeasonLength() {
        return seasonLength;
    }

    public String getDifficulty() {
        return difficulty;
    }

    /**
     * v13.0 design choice: every league CPU uses a broad 1.0+ card pool.
     * Division difficulty is mainly controlled by AI difficulty, not by making
     * higher divisions pull from dramatically stronger card pools.
     */
    public double getCpuMinimumRating() {
        return cpuMinimumRating;
    }

    public double getCpuAiDifficulty() {
        return cpuAiDifficulty;
    }

    public int getWinRewardPC() {
        return winRewardPC;
    }

    public int getLossRewardPC() {
        return lossRewardPC;
    }

    public List<RewardTier> getRewardTiers() {
        return new ArrayList<RewardTier>(rewardTiers);
    }

    public boolean isUnlockedByCollectionSize(int collectionSize) {
        return collectionSize >= minimumCollectionSize;
    }

    public RewardTier getRewardTierForWins(int wins) {
        RewardTier result = null;
        for (RewardTier tier : rewardTiers) {
            if (tier != null && wins >= tier.getWinsRequired()) {
                result = tier;
            }
        }
        return result;
    }

    public RewardTier getNextRewardTierForWins(int wins) {
        for (RewardTier tier : rewardTiers) {
            if (tier != null && wins < tier.getWinsRequired()) {
                return tier;
            }
        }
        return null;
    }

    public RewardTier getTopRewardTier() {
        if (rewardTiers.isEmpty()) {
            return null;
        }
        return rewardTiers.get(rewardTiers.size() - 1);
    }

    public String getDisplayName() {
        return "Division " + divisionNumber + " - " + name;
    }

    public String getRewardSummaryText() {
        if (rewardTiers.isEmpty()) {
            return "No final pack reward";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < rewardTiers.size(); i++) {
            if (i > 0) {
                builder.append(" | ");
            }
            RewardTier tier = rewardTiers.get(i);
            builder.append(tier.getWinsRequired()).append("+ wins: ")
                    .append(String.format("%.1f+", tier.getMinimumRating()))
                    .append(" x").append(CampaignEconomy.LEAGUE_REWARD_PACK_CARD_COUNT)
                    .append(" cards");
        }
        return builder.toString();
    }

    @Override
    public String toString() {
        return getDisplayName();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof CampaignLeagueDivision)) {
            return false;
        }
        CampaignLeagueDivision that = (CampaignLeagueDivision) other;
        return id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    public static List<CampaignLeagueDivision> buildDefaultDivisions() {
        return CampaignEconomy.buildDefaultLeagueDivisions();
    }

    public static String cleanId(String text) {
        return text == null ? "" : text.trim().toUpperCase();
    }

    private static String normalizeDifficulty(String difficulty) {
        if (difficulty == null) {
            return "Medium";
        }
        String clean = difficulty.trim();
        if (clean.equalsIgnoreCase("Easy")) {
            return "Easy";
        }
        if (clean.equalsIgnoreCase("Hard")) {
            return "Hard";
        }
        return "Medium";
    }

    private static double clampCpuAiDifficulty(double cpuAiDifficulty) {
        if (Double.isNaN(cpuAiDifficulty) || Double.isInfinite(cpuAiDifficulty)) {
            return CampaignEconomy.MEDIUM_CPU_AI_DIFFICULTY;
        }
        return Math.max(0.0, Math.min(1.0, cpuAiDifficulty));
    }

    /**
     * One end-of-season reward tier. The pack uses the league reward card count
     * from CampaignEconomy; wins only raise the minimum card rating.
     */
    public static class RewardTier implements Comparable<RewardTier> {
        private final int winsRequired;
        private final double minimumRating;

        public RewardTier(int winsRequired, double minimumRating) {
            this.winsRequired = Math.max(0, winsRequired);
            this.minimumRating = Math.max(0.0, minimumRating);
        }

        public int getWinsRequired() {
            return winsRequired;
        }

        public double getMinimumRating() {
            return minimumRating;
        }

        public String getPackName(CampaignLeagueDivision division) {
            String divisionName = division == null ? "League" : division.getName();
            return divisionName + " Reward Pack (" + String.format("%.1f+", minimumRating) + ")";
        }

        @Override
        public int compareTo(RewardTier other) {
            if (other == null) {
                return 1;
            }
            return Integer.compare(this.winsRequired, other.winsRequired);
        }
    }
}
