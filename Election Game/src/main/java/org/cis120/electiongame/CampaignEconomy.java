package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Central source of truth for Campaign Mode economy constants and value helpers.
 *
 * v14.4 keeps this as the central economy source of truth and finalizes the
 * tournament reward structure around scoped souvenir depth, first-title Champion
 * spikes, and League as the primary repeat high-card prize mode.
 */
public final class CampaignEconomy {

    private CampaignEconomy() {
        // Utility/config class.
    }

    /*** v14.0 ACCOUNT VALUE PHILOSOPHY ***/

    /**
     * Current target philosophy: roughly 60% competitive value / 40% collection
     * breadth.  The user currently adds this directly into President.getValue(),
     * so these helpers treat getValue() as the full inherent campaign value.
     */
    public static final int UNIQUE_CARD_ECONOMIC_CREDIT = 10000;

    /** Baseline pack-EV assumption: 25% run-rate duplicates. */
    public static final double PACK_EV_DUPLICATE_RATE = 0.25;

    /** Baseline pack-EV assumption: duplicates retain 60% value in simulator/future Sets modeling. */
    public static final double PACK_EV_DUPLICATE_VALUE_RATE = 0.60;

    /*** STARTING STATE ***/

    public static final int STARTING_POLITICAL_CAPITAL = 25000;

    /*** QUICK PLAY REWARDS / DIFFICULTY ***/

    public static final int EASY_WIN_REWARD_PC = 15000;
    public static final int EASY_LOSS_REWARD_PC = 5000;

    public static final int MEDIUM_WIN_REWARD_PC = 25000;
    public static final int MEDIUM_LOSS_REWARD_PC = 10000;

    public static final int HARD_WIN_REWARD_PC = 35000;
    public static final int HARD_LOSS_REWARD_PC = 15000;

    // The simulated human/player side should play competently but not perfectly.
    public static final double PLAYER_SIM_AI_DIFFICULTY = 0.60;

    public static final double EASY_CPU_AI_DIFFICULTY = 0.50;
    public static final double MEDIUM_CPU_AI_DIFFICULTY = 0.65;
    public static final double HARD_CPU_AI_DIFFICULTY = 0.80;

    public static final double EASY_CPU_MIN_RATING = 0.0;
    public static final double MEDIUM_CPU_MIN_RATING = 3.0;
    public static final double HARD_CPU_MIN_RATING = 5.0;

    /*** DUPLICATE RULES ***/

    public static final double STORE_DUPLICATE_SALE_PERCENT = 0.25;

    /** Historical v14 estimate, retained for older standalone study callers. */
    @Deprecated
    public static final double SIMULATOR_DUPLICATE_SALE_PERCENT = 0.60;

    public static final double TOURNAMENT_DUPLICATE_SALE_PERCENT = 1.0;
    public static final double LEAGUE_DUPLICATE_SALE_PERCENT = 1.0;
    public static final double SET_DUPLICATE_SALE_PERCENT = 1.0;

    /*** STORE PACKS ***/

    public enum PackType {
        STARTER_ELITE,
        STARTER_MID,
        STARTER_BASE,
        CAMPAIGN_TRAIL,
        FILLER,
        STAR,
        STANDARD,
        ELITE,
        ERA_PROSPECT,
        TAG_PROSPECT,
        STATE_CAMPAIGN_TRAIL,
        IDEOLOGY_STAR
    }

    public static final PackDefinition STARTER_ELITE_PACK = new PackDefinition(
            PackType.STARTER_ELITE, "Starter Elite Pack", 1, 0, 5.0, 10.0
    );
    public static final PackDefinition STARTER_MID_PACK = new PackDefinition(
            PackType.STARTER_MID, "Starter Mid Pack", 3, 0, 2.5, 4.0
    );
    public static final PackDefinition STARTER_BASE_PACK = new PackDefinition(
            PackType.STARTER_BASE, "Starter Pack", 6, 0, 0.0, 2.5
    );

    public static final PackDefinition CAMPAIGN_TRAIL_PACK = new PackDefinition(
            PackType.CAMPAIGN_TRAIL, "Campaign Trail Pack", 1, 20000, 0.0, 10.0
    );
    public static final PackDefinition FILLER_PACK = new PackDefinition(
            PackType.FILLER, "Filler Pack", 5, 60000, 0.0, 3.0
    );
    public static final PackDefinition STAR_PACK = new PackDefinition(
            PackType.STAR, "Star Pack", 1, 45000, 3.5, 10.0
    );
    public static final PackDefinition STANDARD_PACK = new PackDefinition(
            PackType.STANDARD, "Standard Pack", 5, 100000, 2.0, 10.0
    );
    public static final PackDefinition ELITE_PACK = new PackDefinition(
            PackType.ELITE, "Elite Pack", 3, 150000, 4.0, 10.0
    );

    public static final PackDefinition ERA_PROSPECT_PACK = new PackDefinition(
            PackType.ERA_PROSPECT, "Era Prospect Pack", 5, 75000, 0.0, 3.99
    );
    public static final PackDefinition TAG_PROSPECT_PACK = new PackDefinition(
            PackType.TAG_PROSPECT, "Tag Prospect Pack", 5, 75000, 0.0, 3.99
    );
    public static final PackDefinition STATE_CAMPAIGN_TRAIL_PACK = new PackDefinition(
            PackType.STATE_CAMPAIGN_TRAIL, "State Campaign Trail Pack", 1, 25000, 0.0, 10.0
    );
    public static final PackDefinition IDEOLOGY_STAR_PACK = new PackDefinition(
            PackType.IDEOLOGY_STAR, "Ideology Star Pack", 1, 55000, 3.5, 10.0
    );

    /*** TOURNAMENTS ***/

    public static final int REQUIRED_TOURNAMENT_CARDS = 10;
    public static final int REQUIRED_ERA_CARDS = REQUIRED_TOURNAMENT_CARDS;
    public static final int REQUIRED_TAG_CARDS = REQUIRED_TOURNAMENT_CARDS;

    public static final int ACTIVE_TOURNAMENT_ERA_COUNT = 3;
    public static final int ACTIVE_TOURNAMENT_TAG_COUNT = 3;
    public static final long TOURNAMENT_ROTATION_MILLIS = 3L * 60L * 60L * 1000L;
    public static final long TOURNAMENT_ROTATION_WARNING_MILLIS = 15L * 60L * 1000L;

    public static final int TOURNAMENT_ROUND_1_WIN_PC = 0;
    public static final int TOURNAMENT_ROUND_2_WIN_PC = 5000;
    public static final int TOURNAMENT_ROUND_3_WIN_PC = 20000;
    public static final int FIRST_TOURNAMENT_TITLE_BONUS_PC = 60000;
    private static final int EMPTY_CHAMPION_POOL_BONUS_PC = 35000;

    public static final int TOURNAMENT_ROUND_1_SOUVENIR_CARDS = 1;
    public static final int TOURNAMENT_ROUND_2_SOUVENIR_CARDS = 1;
    public static final int TOURNAMENT_ROUND_3_SOUVENIR_CARDS = 2;
    public static final int FIRST_TOURNAMENT_TITLE_CHAMPION_CARDS = 1;

    public static final double TOURNAMENT_SOUVENIR_MIN_RATING = 0.0;
    public static final double TOURNAMENT_SOUVENIR_MAX_RATING = 3.99;

    public static final double TOURNAMENT_CHAMPION_MIN_RATING = 4.0;
    public static final double TOURNAMENT_CHAMPION_MAX_RATING = 10.0;

    public static final String TOURNAMENT_ROUND_1_DIFFICULTY = "Easy";
    public static final String TOURNAMENT_ROUND_2_DIFFICULTY = "Medium";
    public static final String TOURNAMENT_ROUND_3_DIFFICULTY = "Hard";

    public static final double TOURNAMENT_ROUND_1_CPU_MIN_RATING = 1.0;
    public static final double TOURNAMENT_ROUND_2_CPU_MIN_RATING = 2.0;
    public static final double TOURNAMENT_ROUND_3_CPU_MIN_RATING = 3.0;

    /*** LEAGUE MODE ***/

    public static final int LEAGUE_DEFAULT_SEASON_LENGTH = 10;
    public static final double LEAGUE_DEFAULT_CPU_MIN_RATING = 1.0;
    public static final int LEAGUE_FIRST_REWARD_WIN_THRESHOLD = 3;
    public static final int LEAGUE_SECOND_REWARD_WIN_THRESHOLD = 6;
    public static final int LEAGUE_THIRD_REWARD_WIN_THRESHOLD = 9;

    public static final int LEAGUE_REWARD_PACK_CARD_COUNT = 3;
    public static final double LEAGUE_REWARD_PACK_MAX_RATING = 10.0;

    public static final String LEAGUE_D5_ID = "DIVISION_5_LOCAL";
    public static final int LEAGUE_D5_NUMBER = 5;
    public static final String LEAGUE_D5_NAME = "Local League";
    public static final int LEAGUE_D5_MIN_COLLECTION_SIZE = 25;
    public static final String LEAGUE_D5_DIFFICULTY = "Easy";
    public static final double LEAGUE_D5_CPU_AI_DIFFICULTY = 0.50;
    public static final int LEAGUE_D5_WIN_REWARD_PC = 6000;
    public static final int LEAGUE_D5_LOSS_REWARD_PC = 3000;
    public static final double LEAGUE_D5_REWARD_MIN_3_WINS = 2.0;
    public static final double LEAGUE_D5_REWARD_MIN_6_WINS = 2.5;
    public static final double LEAGUE_D5_REWARD_MIN_9_WINS = 3.0;

    public static final String LEAGUE_D4_ID = "DIVISION_4_STATE";
    public static final int LEAGUE_D4_NUMBER = 4;
    public static final String LEAGUE_D4_NAME = "State League";
    public static final int LEAGUE_D4_MIN_COLLECTION_SIZE = 75;
    public static final String LEAGUE_D4_DIFFICULTY = "Easy";
    public static final double LEAGUE_D4_CPU_AI_DIFFICULTY = 0.55;
    public static final int LEAGUE_D4_WIN_REWARD_PC = 10000;
    public static final int LEAGUE_D4_LOSS_REWARD_PC = 4000;
    public static final double LEAGUE_D4_REWARD_MIN_3_WINS = 3.0;
    public static final double LEAGUE_D4_REWARD_MIN_6_WINS = 3.5;
    public static final double LEAGUE_D4_REWARD_MIN_9_WINS = 4.0;

    public static final String LEAGUE_D3_ID = "DIVISION_3_CONGRESSIONAL";
    public static final int LEAGUE_D3_NUMBER = 3;
    public static final String LEAGUE_D3_NAME = "Congressional League";
    public static final int LEAGUE_D3_MIN_COLLECTION_SIZE = 150;
    public static final String LEAGUE_D3_DIFFICULTY = "Medium";
    public static final double LEAGUE_D3_CPU_AI_DIFFICULTY = 0.60;
    public static final int LEAGUE_D3_WIN_REWARD_PC = 12000;
    public static final int LEAGUE_D3_LOSS_REWARD_PC = 5000;
    public static final double LEAGUE_D3_REWARD_MIN_3_WINS = 4.0;
    public static final double LEAGUE_D3_REWARD_MIN_6_WINS = 4.5;
    public static final double LEAGUE_D3_REWARD_MIN_9_WINS = 5.0;

    public static final String LEAGUE_D2_ID = "DIVISION_2_NATIONAL";
    public static final int LEAGUE_D2_NUMBER = 2;
    public static final String LEAGUE_D2_NAME = "National League";
    public static final int LEAGUE_D2_MIN_COLLECTION_SIZE = 300;
    public static final String LEAGUE_D2_DIFFICULTY = "Medium";
    public static final double LEAGUE_D2_CPU_AI_DIFFICULTY = 0.70;
    public static final int LEAGUE_D2_WIN_REWARD_PC = 14000;
    public static final int LEAGUE_D2_LOSS_REWARD_PC = 6000;
    public static final double LEAGUE_D2_REWARD_MIN_3_WINS = 5.0;
    public static final double LEAGUE_D2_REWARD_MIN_6_WINS = 5.5;
    public static final double LEAGUE_D2_REWARD_MIN_9_WINS = 6.0;

    public static final String LEAGUE_D1_ID = "DIVISION_1_PRESIDENTIAL";
    public static final int LEAGUE_D1_NUMBER = 1;
    public static final String LEAGUE_D1_NAME = "Presidential League";
    public static final int LEAGUE_D1_MIN_COLLECTION_SIZE = 500;
    public static final String LEAGUE_D1_DIFFICULTY = "Hard";
    public static final double LEAGUE_D1_CPU_AI_DIFFICULTY = 0.80;
    public static final int LEAGUE_D1_WIN_REWARD_PC = 16000;
    public static final int LEAGUE_D1_LOSS_REWARD_PC = 7000;
    public static final double LEAGUE_D1_REWARD_MIN_3_WINS = 6.0;
    public static final double LEAGUE_D1_REWARD_MIN_6_WINS = 6.5;
    public static final double LEAGUE_D1_REWARD_MIN_9_WINS = 7.0;

    /*** VALUE HELPERS ***/

    public static double getCardCampaignValue(President president) {
        return president == null ? 0.0 : Math.max(0.0, president.getValue());
    }

    public static double getExpectedPulledCardValue(
            President president, double duplicateRate, double duplicateValueRate
    ) {
        double cardValue = getCardCampaignValue(president);
        double cleanDuplicateRate = clamp(duplicateRate, 0.0, 1.0);
        double cleanDuplicateValueRate = Math.max(0.0, duplicateValueRate);
        return ((1.0 - cleanDuplicateRate) * cardValue)
                + (cleanDuplicateRate * cleanDuplicateValueRate * cardValue);
    }

    public static double getBasePackEvValue(President president) {
        return getExpectedPulledCardValue(
                president, PACK_EV_DUPLICATE_RATE, PACK_EV_DUPLICATE_VALUE_RATE
        );
    }

    /** The President tournament can run, but its tag is excluded from paid Prospect packs. */
    public static boolean isProspectPackScopeAvailable(CampaignTournament tournament) {
        return tournament != null && !(tournament.isTagTournament()
                && "President".equalsIgnoreCase(tournament.getPrimaryScopeTag()));
    }

    public static int getTagProspectPackCost(CampaignTournament tournament) {
        String tag = tournament == null ? "" : tournament.getPrimaryScopeTag();
        if ("Vice President".equalsIgnoreCase(tag)) return 120000;
        if ("Failed Nominee".equalsIgnoreCase(tag)) return 115000;
        return TAG_PROSPECT_PACK.getCostPC();
    }

    public static int getStoreDuplicateSaleValue(President president) {
        return getDuplicateSaleValue(president, STORE_DUPLICATE_SALE_PERCENT);
    }

    @Deprecated
    public static int getSimulatorDuplicateSaleValue(President president) {
        return getDuplicateSaleValue(president, SIMULATOR_DUPLICATE_SALE_PERCENT);
    }

    public static int getTournamentDuplicateSaleValue(President president) {
        return getDuplicateSaleValue(president, TOURNAMENT_DUPLICATE_SALE_PERCENT);
    }

    public static int getLeagueDuplicateSaleValue(President president) {
        return getDuplicateSaleValue(president, LEAGUE_DUPLICATE_SALE_PERCENT);
    }

    public static int getDuplicateSaleValue(President president, double duplicateSalePercent) {
        if (president == null) {
            return 0;
        }

        double cleanSalePercent = Math.max(0.0, duplicateSalePercent);
        int rawValue = (int) Math.max(0, president.getValue() * cleanSalePercent);
        if (rawValue == 0) {
            return 0;
        }

        // Keep tiny duplicate refunds from displaying as 0 PC after rounding.
        return Math.max(1000, roundToNearest(rawValue, 1000));
    }

    public static int roundToNearest(int value, int nearest) {
        if (nearest <= 0) {
            return value;
        }
        return (int) Math.round(value / (double) nearest) * nearest;
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /*** QUICK PLAY HELPERS ***/

    public static String normalizeMatchDifficulty(String matchDifficulty) {
        if (matchDifficulty == null) {
            return "Medium";
        }
        String difficulty = matchDifficulty.trim();
        if (difficulty.equalsIgnoreCase("Easy")) {
            return "Easy";
        }
        if (difficulty.equalsIgnoreCase("Hard")) {
            return "Hard";
        }
        return "Medium";
    }

    public static int getMatchWinRewardPC(String matchDifficulty) {
        String difficulty = normalizeMatchDifficulty(matchDifficulty);
        if ("Easy".equals(difficulty)) {
            return EASY_WIN_REWARD_PC;
        }
        if ("Hard".equals(difficulty)) {
            return HARD_WIN_REWARD_PC;
        }
        return MEDIUM_WIN_REWARD_PC;
    }

    public static int getMatchLossRewardPC(String matchDifficulty) {
        String difficulty = normalizeMatchDifficulty(matchDifficulty);
        if ("Easy".equals(difficulty)) {
            return EASY_LOSS_REWARD_PC;
        }
        if ("Hard".equals(difficulty)) {
            return HARD_LOSS_REWARD_PC;
        }
        return MEDIUM_LOSS_REWARD_PC;
    }

    public static double getCpuAiDifficulty(String matchDifficulty) {
        String difficulty = normalizeMatchDifficulty(matchDifficulty);
        if ("Easy".equals(difficulty)) {
            return EASY_CPU_AI_DIFFICULTY;
        }
        if ("Hard".equals(difficulty)) {
            return HARD_CPU_AI_DIFFICULTY;
        }
        return MEDIUM_CPU_AI_DIFFICULTY;
    }

    public static double getCpuMinimumRating(String matchDifficulty) {
        String difficulty = normalizeMatchDifficulty(matchDifficulty);
        if ("Easy".equals(difficulty)) {
            return EASY_CPU_MIN_RATING;
        }
        if ("Hard".equals(difficulty)) {
            return HARD_CPU_MIN_RATING;
        }
        return MEDIUM_CPU_MIN_RATING;
    }

    /*** PACK HELPERS ***/

    public static List<PackDefinition> getCoreStorePackDefinitions() {
        ArrayList<PackDefinition> packs = new ArrayList<PackDefinition>();
        packs.add(CAMPAIGN_TRAIL_PACK);
        packs.add(FILLER_PACK);
        packs.add(STAR_PACK);
        packs.add(STANDARD_PACK);
        packs.add(ELITE_PACK);
        return Collections.unmodifiableList(packs);
    }

    public static PackDefinition getPackDefinition(PackType packType) {
        if (packType == null) {
            return null;
        }
        switch (packType) {
            case STARTER_ELITE:
                return STARTER_ELITE_PACK;
            case STARTER_MID:
                return STARTER_MID_PACK;
            case STARTER_BASE:
                return STARTER_BASE_PACK;
            case CAMPAIGN_TRAIL:
                return CAMPAIGN_TRAIL_PACK;
            case FILLER:
                return FILLER_PACK;
            case STAR:
                return STAR_PACK;
            case STANDARD:
                return STANDARD_PACK;
            case ELITE:
                return ELITE_PACK;
            case ERA_PROSPECT:
                return ERA_PROSPECT_PACK;
            case TAG_PROSPECT:
                return TAG_PROSPECT_PACK;
            case STATE_CAMPAIGN_TRAIL:
                return STATE_CAMPAIGN_TRAIL_PACK;
            case IDEOLOGY_STAR:
                return IDEOLOGY_STAR_PACK;
            default:
                return null;
        }
    }

    /*** TOURNAMENT HELPERS ***/

    public static String getTournamentRoundDifficulty(int roundNumber) {
        if (roundNumber == 1) {
            return TOURNAMENT_ROUND_1_DIFFICULTY;
        }
        if (roundNumber == 2) {
            return TOURNAMENT_ROUND_2_DIFFICULTY;
        }
        if (roundNumber == 3) {
            return TOURNAMENT_ROUND_3_DIFFICULTY;
        }
        throw new IllegalArgumentException("Tournament round must be 1, 2, or 3.");
    }

    public static int getTournamentRoundWinPC(int roundNumber) {
        if (roundNumber == 1) {
            return TOURNAMENT_ROUND_1_WIN_PC;
        }
        if (roundNumber == 2) {
            return TOURNAMENT_ROUND_2_WIN_PC;
        }
        if (roundNumber == 3) {
            return TOURNAMENT_ROUND_3_WIN_PC;
        }
        throw new IllegalArgumentException("Tournament round must be 1, 2, or 3.");
    }

    /** One-time first-title cash, including compensation if the cup has no Champion card. */
    public static int getFirstTournamentTitleBonusPC(int availableChampionCards) {
        return FIRST_TOURNAMENT_TITLE_BONUS_PC + (availableChampionCards == 0 ? EMPTY_CHAMPION_POOL_BONUS_PC : 0);
    }

    public static int getTournamentRoundSouvenirCardCount(int roundNumber) {
        if (roundNumber == 1) {
            return TOURNAMENT_ROUND_1_SOUVENIR_CARDS;
        }
        if (roundNumber == 2) {
            return TOURNAMENT_ROUND_2_SOUVENIR_CARDS;
        }
        if (roundNumber == 3) {
            return TOURNAMENT_ROUND_3_SOUVENIR_CARDS;
        }
        throw new IllegalArgumentException("Tournament round must be 1, 2, or 3.");
    }

    public static double getTournamentRoundCpuMinimumRating(int roundNumber) {
        if (roundNumber == 1) {
            return TOURNAMENT_ROUND_1_CPU_MIN_RATING;
        }
        if (roundNumber == 2) {
            return TOURNAMENT_ROUND_2_CPU_MIN_RATING;
        }
        if (roundNumber == 3) {
            return TOURNAMENT_ROUND_3_CPU_MIN_RATING;
        }
        throw new IllegalArgumentException("Tournament round must be 1, 2, or 3.");
    }

    /*** LEAGUE HELPERS ***/

    public static List<CampaignLeagueDivision> buildDefaultLeagueDivisions() {
        ArrayList<CampaignLeagueDivision> divisions = new ArrayList<CampaignLeagueDivision>();

        divisions.add(new CampaignLeagueDivision(
                LEAGUE_D5_ID, LEAGUE_D5_NUMBER, LEAGUE_D5_NAME, LEAGUE_D5_MIN_COLLECTION_SIZE,
                LEAGUE_D5_DIFFICULTY, LEAGUE_DEFAULT_CPU_MIN_RATING, LEAGUE_D5_CPU_AI_DIFFICULTY,
                LEAGUE_D5_WIN_REWARD_PC, LEAGUE_D5_LOSS_REWARD_PC,
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_FIRST_REWARD_WIN_THRESHOLD, LEAGUE_D5_REWARD_MIN_3_WINS
                ),
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_SECOND_REWARD_WIN_THRESHOLD, LEAGUE_D5_REWARD_MIN_6_WINS
                ),
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_THIRD_REWARD_WIN_THRESHOLD, LEAGUE_D5_REWARD_MIN_9_WINS
                )
        ));
        divisions.add(new CampaignLeagueDivision(
                LEAGUE_D4_ID, LEAGUE_D4_NUMBER, LEAGUE_D4_NAME, LEAGUE_D4_MIN_COLLECTION_SIZE,
                LEAGUE_D4_DIFFICULTY, LEAGUE_DEFAULT_CPU_MIN_RATING, LEAGUE_D4_CPU_AI_DIFFICULTY,
                LEAGUE_D4_WIN_REWARD_PC, LEAGUE_D4_LOSS_REWARD_PC,
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_FIRST_REWARD_WIN_THRESHOLD, LEAGUE_D4_REWARD_MIN_3_WINS
                ),
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_SECOND_REWARD_WIN_THRESHOLD, LEAGUE_D4_REWARD_MIN_6_WINS
                ),
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_THIRD_REWARD_WIN_THRESHOLD, LEAGUE_D4_REWARD_MIN_9_WINS
                )
        ));
        divisions.add(new CampaignLeagueDivision(
                LEAGUE_D3_ID, LEAGUE_D3_NUMBER, LEAGUE_D3_NAME, LEAGUE_D3_MIN_COLLECTION_SIZE,
                LEAGUE_D3_DIFFICULTY, LEAGUE_DEFAULT_CPU_MIN_RATING, LEAGUE_D3_CPU_AI_DIFFICULTY,
                LEAGUE_D3_WIN_REWARD_PC, LEAGUE_D3_LOSS_REWARD_PC,
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_FIRST_REWARD_WIN_THRESHOLD, LEAGUE_D3_REWARD_MIN_3_WINS
                ),
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_SECOND_REWARD_WIN_THRESHOLD, LEAGUE_D3_REWARD_MIN_6_WINS
                ),
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_THIRD_REWARD_WIN_THRESHOLD, LEAGUE_D3_REWARD_MIN_9_WINS
                )
        ));
        divisions.add(new CampaignLeagueDivision(
                LEAGUE_D2_ID, LEAGUE_D2_NUMBER, LEAGUE_D2_NAME, LEAGUE_D2_MIN_COLLECTION_SIZE,
                LEAGUE_D2_DIFFICULTY, LEAGUE_DEFAULT_CPU_MIN_RATING, LEAGUE_D2_CPU_AI_DIFFICULTY,
                LEAGUE_D2_WIN_REWARD_PC, LEAGUE_D2_LOSS_REWARD_PC,
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_FIRST_REWARD_WIN_THRESHOLD, LEAGUE_D2_REWARD_MIN_3_WINS
                ),
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_SECOND_REWARD_WIN_THRESHOLD, LEAGUE_D2_REWARD_MIN_6_WINS
                ),
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_THIRD_REWARD_WIN_THRESHOLD, LEAGUE_D2_REWARD_MIN_9_WINS
                )
        ));
        divisions.add(new CampaignLeagueDivision(
                LEAGUE_D1_ID, LEAGUE_D1_NUMBER, LEAGUE_D1_NAME, LEAGUE_D1_MIN_COLLECTION_SIZE,
                LEAGUE_D1_DIFFICULTY, LEAGUE_DEFAULT_CPU_MIN_RATING, LEAGUE_D1_CPU_AI_DIFFICULTY,
                LEAGUE_D1_WIN_REWARD_PC, LEAGUE_D1_LOSS_REWARD_PC,
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_FIRST_REWARD_WIN_THRESHOLD, LEAGUE_D1_REWARD_MIN_3_WINS
                ),
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_SECOND_REWARD_WIN_THRESHOLD, LEAGUE_D1_REWARD_MIN_6_WINS
                ),
                new CampaignLeagueDivision.RewardTier(
                        LEAGUE_THIRD_REWARD_WIN_THRESHOLD, LEAGUE_D1_REWARD_MIN_9_WINS
                )
        ));

        return Collections.unmodifiableList(divisions);
    }

    public static class PackDefinition {
        private final PackType type;
        private final String displayName;
        private final int cardCount;
        private final int costPC;
        private final double minRating;
        private final double maxRating;

        public PackDefinition(
                PackType type, String displayName, int cardCount, int costPC,
                double minRating, double maxRating
        ) {
            this.type = type;
            this.displayName = displayName == null || displayName.trim().isEmpty()
                    ? "Campaign Pack"
                    : displayName.trim();
            this.cardCount = Math.max(0, cardCount);
            this.costPC = Math.max(0, costPC);
            this.minRating = Math.max(0.0, minRating);
            this.maxRating = Math.max(this.minRating, maxRating);
        }

        public PackType getType() {
            return type;
        }

        public String getDisplayName() {
            return displayName;
        }

        public int getCardCount() {
            return cardCount;
        }

        public int getCostPC() {
            return costPC;
        }

        public double getMinRating() {
            return minRating;
        }

        public double getMaxRating() {
            return maxRating;
        }

        public CampaignPack buildPack(List<President> presidents) {
            return buildPack(presidents, null);
        }

        public CampaignPack buildPack(List<President> presidents, List<String> tags) {
            return new CampaignPack(cardCount, costPC, minRating, maxRating, presidents, tags);
        }
    }
}
