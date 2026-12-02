package org.cis120.electiongame;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Scanner;
import java.util.TreeMap;
import java.util.WeakHashMap;

/**
 * Campaign Mode engine / console testbed.
 *
 * This file is intentionally UI-free for now. The goal is to make the campaign
 * loop work in the console first, then eventually build a RunCampaignMode Swing
 * interface on top of the same logic.
 */
public class CampaignMode implements Runnable {
    // One-shot handoff from settlement to the Campaign results screen, including simulated matches.
    private CampaignMatchResult settledMatch;
    private MatchEdition settledEdition;

    MatchEdition takeSettledEdition() {
        MatchEdition edition = settledEdition;
        settledEdition = null;
        return edition;
    }
    CampaignMatchResult takeSettledMatch() {
        CampaignMatchResult match = settledMatch;
        settledMatch = null;
        return match;
    }


    private static final int STARTING_POLITICAL_CAPITAL = CampaignEconomy.STARTING_POLITICAL_CAPITAL;

    private static final int ERA_PROSPECT_PACK_CARD_COUNT = CampaignEconomy.ERA_PROSPECT_PACK.getCardCount();
    private static final int ERA_PROSPECT_PACK_COST = CampaignEconomy.ERA_PROSPECT_PACK.getCostPC();
    private static final double ERA_PROSPECT_PACK_MIN_RATING = CampaignEconomy.ERA_PROSPECT_PACK.getMinRating();
    private static final double ERA_PROSPECT_PACK_MAX_RATING = CampaignEconomy.ERA_PROSPECT_PACK.getMaxRating();

    private static final int TAG_PROSPECT_PACK_CARD_COUNT = CampaignEconomy.TAG_PROSPECT_PACK.getCardCount();
    private static final int TAG_PROSPECT_PACK_COST = CampaignEconomy.TAG_PROSPECT_PACK.getCostPC();
    private static final double TAG_PROSPECT_PACK_MIN_RATING = CampaignEconomy.TAG_PROSPECT_PACK.getMinRating();
    private static final double TAG_PROSPECT_PACK_MAX_RATING = CampaignEconomy.TAG_PROSPECT_PACK.getMaxRating();

    private static final int STATE_TRAIL_PACK_CARD_COUNT = CampaignEconomy.STATE_CAMPAIGN_TRAIL_PACK.getCardCount();
    private static final int STATE_TRAIL_PACK_COST = CampaignEconomy.STATE_CAMPAIGN_TRAIL_PACK.getCostPC();
    private static final double STATE_TRAIL_PACK_MIN_RATING = CampaignEconomy.STATE_CAMPAIGN_TRAIL_PACK.getMinRating();
    private static final double STATE_TRAIL_PACK_MAX_RATING = CampaignEconomy.STATE_CAMPAIGN_TRAIL_PACK.getMaxRating();

    private static final int IDEOLOGY_STAR_PACK_CARD_COUNT = CampaignEconomy.IDEOLOGY_STAR_PACK.getCardCount();
    private static final int IDEOLOGY_STAR_PACK_COST = CampaignEconomy.IDEOLOGY_STAR_PACK.getCostPC();
    private static final double IDEOLOGY_STAR_PACK_MIN_RATING = CampaignEconomy.IDEOLOGY_STAR_PACK.getMinRating();
    private static final double IDEOLOGY_STAR_PACK_MAX_RATING = CampaignEconomy.IDEOLOGY_STAR_PACK.getMaxRating();

    private static final int EASY_WIN_REWARD_PC = CampaignEconomy.EASY_WIN_REWARD_PC;
    private static final int EASY_LOSS_REWARD_PC = CampaignEconomy.EASY_LOSS_REWARD_PC;

    private static final int MEDIUM_WIN_REWARD_PC = CampaignEconomy.MEDIUM_WIN_REWARD_PC;
    private static final int MEDIUM_LOSS_REWARD_PC = CampaignEconomy.MEDIUM_LOSS_REWARD_PC;

    private static final int HARD_WIN_REWARD_PC = CampaignEconomy.HARD_WIN_REWARD_PC;
    private static final int HARD_LOSS_REWARD_PC = CampaignEconomy.HARD_LOSS_REWARD_PC;

    // The simulated human/player side should play competently but not perfectly.
    private static final double PLAYER_SIM_AI_DIFFICULTY = CampaignEconomy.PLAYER_SIM_AI_DIFFICULTY;

    private static final double EASY_CPU_AI_DIFFICULTY = CampaignEconomy.EASY_CPU_AI_DIFFICULTY;
    private static final double MEDIUM_CPU_AI_DIFFICULTY = CampaignEconomy.MEDIUM_CPU_AI_DIFFICULTY;
    private static final double HARD_CPU_AI_DIFFICULTY = CampaignEconomy.HARD_CPU_AI_DIFFICULTY;

    private static final double EASY_CPU_MIN_RATING = CampaignEconomy.EASY_CPU_MIN_RATING;
    private static final double MEDIUM_CPU_MIN_RATING = CampaignEconomy.MEDIUM_CPU_MIN_RATING;
    private static final double HARD_CPU_MIN_RATING = CampaignEconomy.HARD_CPU_MIN_RATING;

    private static final double DUPLICATE_SALE_PERCENT = CampaignEconomy.STORE_DUPLICATE_SALE_PERCENT;

    private static final String SAVE_VERSION = "CAMPAIGN_CLASH_SAVE_V7";
    private static final String SAVE_VERSION_V6 = "CAMPAIGN_CLASH_SAVE_V6";
    private static final String SAVE_VERSION_V5 = "CAMPAIGN_CLASH_SAVE_V5";
    private static final String SAVE_VERSION_V4 = "CAMPAIGN_CLASH_SAVE_V4";
    private static final String SAVE_VERSION_V3 = "CAMPAIGN_CLASH_SAVE_V3";
    private static final String SAVE_VERSION_V2 = "CAMPAIGN_CLASH_SAVE_V2";
    private static final String SAVE_VERSION_V1 = "CAMPAIGN_CLASH_SAVE_V1";

    // v8.0: Campaign Mode now supports up to three save slots.
    // v8.2: Quick-match Active Deck can be Auto-Best or manually customized.
    // v9.0: Era tournaments rotate every 3 real-world hours, three eras active at once.
    // v9.1: Rotation is aligned to local clock windows: 12/3/6/9, not UTC epoch windows.
    private static final int MAX_SAVE_SLOTS = 3;

    private static final int ACTIVE_TOURNAMENT_ERA_COUNT = CampaignEconomy.ACTIVE_TOURNAMENT_ERA_COUNT;
    private static final int ACTIVE_TOURNAMENT_TAG_COUNT = CampaignEconomy.ACTIVE_TOURNAMENT_TAG_COUNT;
    private static final long TOURNAMENT_ROTATION_MILLIS = CampaignEconomy.TOURNAMENT_ROTATION_MILLIS;
    private static final long TOURNAMENT_ROTATION_WARNING_MILLIS = CampaignEconomy.TOURNAMENT_ROTATION_WARNING_MILLIS;
    private static final int FIRST_TOURNAMENT_TITLE_BONUS_PC = CampaignEconomy.FIRST_TOURNAMENT_TITLE_BONUS_PC;
    private static final int FIRST_TOURNAMENT_TITLE_CHAMPION_CARDS =
            CampaignEconomy.FIRST_TOURNAMENT_TITLE_CHAMPION_CARDS;

    private static final int LEAGUE_REWARD_PACK_CARD_COUNT = CampaignEconomy.LEAGUE_REWARD_PACK_CARD_COUNT;
    private static final double LEAGUE_REWARD_PACK_MAX_RATING = CampaignEconomy.LEAGUE_REWARD_PACK_MAX_RATING;
    private static final double LEAGUE_DUPLICATE_SALE_PERCENT = CampaignEconomy.LEAGUE_DUPLICATE_SALE_PERCENT;

    private static final String SAVE_DIRECTORY_PATH = "files/campaign_saves";
    private static final String SAVE_FILE_PREFIX = "campaign_slot_";
    private static final String SAVE_FILE_SUFFIX = ".TXT";
    private static final String ACTIVE_SLOT_FILE_PATH = "files/campaign_saves/active_slot.TXT";

    // v15.2: each slot keeps one rolling automatic rollback copy. Manual exports
    // are timestamped and retained separately in the same backup directory.
    private static final String SAVE_BACKUP_DIRECTORY_PATH =
            SAVE_DIRECTORY_PATH + File.separator + "backups";
    private static final String AUTO_BACKUP_FILE_SUFFIX = "_automatic_backup.TXT";

    // Legacy single-save path used before v8.0. If it exists and slot 1 is empty,
    // CampaignMode can migrate it into slot 1 so old progress is not lost.
    private static final String LEGACY_SAVE_FILE_PATH = "files/campaignsave.TXT";
    private static final File LEGACY_IMPORT_MARKER = new File(SAVE_DIRECTORY_PATH, "legacy_import_complete");

    private CampaignPlayer player;
    private List<President> allPresidents;
    private final Map<String, List<President>> statePackPools = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String, List<President>> ideologyPackPools = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private List<CampaignTournament> eraTournaments;
    private List<CampaignTournament> tagTournaments;
    private List<CampaignLeagueDivision> leagueDivisions;
    private int activeSaveSlot = 1;
    private long playTimeSessionAnchorMillis = System.currentTimeMillis();

    private CampaignMatchConfig pendingPlayableMatchConfig;
    private long pendingPlayableMatchStartedAtMillis;

    /** One slot owns one bracket and one ordered set of card editions until it ends. */
    private static final class TournamentRun {
        private final CampaignTournament tournament;
        private final List<President> deck;
        private final int round;

        private final boolean sweepStillPossible;

        private TournamentRun(CampaignTournament tournament, List<President> deck, int round, boolean sweepStillPossible) {
            this.tournament = tournament;
            this.deck = Collections.unmodifiableList(new ArrayList<President>(deck));
            this.round = round;
            this.sweepStillPossible = sweepStillPossible;
        }
    }

    private TournamentRun tournamentRun;
    private CampaignTournamentFinish tournamentReview;

    synchronized CampaignTournamentFinish getPendingTournamentFinish() {
        return tournamentReview != null && tournamentReview.isFinished() ? tournamentReview : null;
    }

    synchronized boolean prepareTournamentFinishReveal(CampaignTournamentFinish expected) {
        if (expected == null || expected != getPendingTournamentFinish() || expected.getFinalPacks().isEmpty()) {
            return false;
        }
        if (!openedPacks.equals(expected.getFinalPacks())) {
            // Restoring the actual pulls never reopens an expired quicksell offer.
            beginPackReveal();
            openedPacks.addAll(expected.getFinalPacks());
        }
        return true;
    }

    synchronized boolean dismissTournamentFinish(CampaignTournamentFinish expected) {
        if (expected == null || expected != getPendingTournamentFinish()) return false;
        tournamentReview = null;
        if (autosaveCampaign()) return true;
        tournamentReview = expected;
        return false;
    }
    // Match IDs repeat across attempts. Bind issued configs to this exact bracket round.
    private final Map<CampaignMatchConfig, TournamentRun> tournamentMatchRounds = new WeakHashMap<>();

    public CampaignTournament getActiveTournament() {
        return tournamentRun == null ? null : tournamentRun.tournament;
    }

    public int getNextTournamentRound() {
        return tournamentRun == null ? 1 : tournamentRun.round;
    }

    public List<President> getLockedTournamentDeck() {
        return tournamentRun == null ? new ArrayList<President>() : new ArrayList<President>(tournamentRun.deck);
    }

    private boolean canStartTournamentRound(CampaignTournament tournament, int round) {
        if (tournament == null || hasPendingPlayableMatch() || hasUnsettledResult()) {
            System.out.println("A tournament round cannot start while a match result is outstanding.");
            return false;
        }
        if (tournamentRun != null) {
            if (tournamentRun.tournament.equals(tournament) && tournamentRun.round == round) {
                return true;
            }
            System.out.println("Continue Round " + tournamentRun.round + " of "
                    + tournamentRun.tournament.getTournamentName() + " first.");
            return false;
        }
        if (round != 1 || !isTournamentActive(tournament)) {
            System.out.println("New runs must start in Round 1 of a tournament in the current rotation.");
            return false;
        }
        if (!canEnterTournament(tournament)) {
            System.out.println(getTournamentEligibilityText(tournament));
            return false;
        }
        return true;
    }

    private void lockTournamentRun(CampaignTournament event, List<President> deck) {
        tournamentRun = new TournamentRun(event, deck, 1, true);
        tournamentReview = CampaignTournamentFinish.start(event, 1);
        player.recordTournamentAttemptStarted(event.getId());
    }

    public synchronized boolean beginTournamentRun(CampaignTournament tournament) {
        if (!canStartTournamentRound(tournament, getNextTournamentRound())) {
            return false;
        }
        if (tournamentRun != null) {
            return true;
        }
        RewardCheckpoint before = new RewardCheckpoint();
        lockTournamentRun(tournament, getTournamentActiveDeck(tournament));
        if (autosaveCampaign()) {
            return true;
        }
        before.restore();
        return false;
    }

    private boolean sameTournamentDeck(List<President> expected, List<President> actual) {
        if (actual == null || expected.size() != actual.size()) {
            return false;
        }
        for (int i = 0; i < expected.size(); i++) {
            President card = actual.get(i);
            if (card == null || !expected.get(i).getName().equals(card.getName())) {
                return false;
            }
        }
        return true;
    }

    private CampaignPack starterElitePack;
    private CampaignPack starterMidPack;
    private CampaignPack starterPack;

    private CampaignPack campaignTrailPack;
    private CampaignPack fillerPack;
    private CampaignPack starPack;
    private CampaignPack standardPack;
    private CampaignPack elitePack;
    private final List<CampaignSet> sets;
    private final List<QuicksellOffer> quicksellOffers = new ArrayList<QuicksellOffer>();
    private StarterIntroduction starterIntroduction;
    private CampaignPlayer observedPlayer;
    private java.util.Set<CampaignObjective> announced;
    private java.util.function.Consumer<java.util.Set<CampaignObjective>> achievementListener;

    synchronized void observeAchievements(java.util.function.Consumer<java.util.Set<CampaignObjective>> listener) {
        observedPlayer = player;
        achievementListener = listener;
        announced = player.getObjectiveProgress().completed();
    }

    private void announceSavedAchievements() {
        if (player != observedPlayer || achievementListener == null) return;
        java.util.Set<CampaignObjective> completed = player.getObjectiveProgress().completed();
        completed.removeAll(announced);
        if (!completed.isEmpty()) {
            announced.addAll(completed);
            achievementListener.accept(completed);
        }
    }

    private java.util.Set<CampaignObjective> objectivesAtKickoff = Collections.emptySet();

    synchronized void recordLiveRound(ObjectiveMatch match) {
        if (!hasPendingPlayableMatch() || match == null) return;
        player.getObjectiveProgress().finishRoundObjectives(match, this::autosaveCampaign);
    }

    StarterIntroduction getStarterIntroduction() { return starterIntroduction; }

    synchronized boolean advanceStarter(StarterIntroduction expected) {
        if (expected == null || expected != starterIntroduction) return false;
        starterIntroduction = expected.next();
        if (autosaveCampaign()) return true;
        starterIntroduction = expected;
        return false;
    }

    private final List<OpenedPack> openedPacks = new ArrayList<>();
    private long packRevealId;
    private int nextOfferId;

    /**
     * Creates a campaign with a default player name.
     */
    public CampaignMode() {
        this("Player");
    }

    /**
     * Creates a campaign for the given player.
     */
    public CampaignMode(String playerName) {
        player = new CampaignPlayer(playerName, 0);
        allPresidents = CardData.getPresidents("full", null, 0.0);
        sets = Collections.unmodifiableList(CampaignSets.build(allPresidents));
        eraTournaments = CampaignTournament.buildDefaultEraTournaments();
        tagTournaments = CampaignTournament.buildDefaultTagTournaments(allPresidents);
        leagueDivisions = CampaignLeagueDivision.buildDefaultDivisions();
        for (President card : allPresidents) {
            if (card != null) {
                indexPackCard(statePackPools, card.getState(), card);
                indexPackCard(ideologyPackPools, card.getIdeology(), card);
            }
        }
        buildPackPresets();
        restartPlayTimeSessionClock();
    }

    /**
     * Runnable hook, mostly for consistency with the old CampaignMode shape.
     */
    @Override
    public void run() {
        runConsoleGame();
    }

    /**
     * Builds live CampaignPack objects from the centralized v14 economy
     * definitions. CampaignEconomy owns costs/ranges; CampaignMode owns the
     * actual card pool and pack-opening flow.
     */
    private void buildPackPresets() {
        starterElitePack = CampaignEconomy.STARTER_ELITE_PACK.buildPack(allPresidents);
        starterMidPack = CampaignEconomy.STARTER_MID_PACK.buildPack(allPresidents);
        starterPack = CampaignEconomy.STARTER_BASE_PACK.buildPack(allPresidents);

        campaignTrailPack = CampaignEconomy.CAMPAIGN_TRAIL_PACK.buildPack(allPresidents);
        fillerPack = CampaignEconomy.FILLER_PACK.buildPack(allPresidents);
        starPack = CampaignEconomy.STAR_PACK.buildPack(allPresidents);
        standardPack = CampaignEconomy.STANDARD_PACK.buildPack(allPresidents);
        elitePack = CampaignEconomy.ELITE_PACK.buildPack(allPresidents);
    }

    /**
     * Public accessors for the Swing campaign UI.
     *
     * CampaignMode owns live pack instances so RunCampaignMode does not need
     * to know about card pools or pack construction. Economy numbers come from
     * CampaignEconomy.
     */
    public CampaignPack getStarterElitePack() {
        return starterElitePack;
    }

    public CampaignPack getStarterMidPack() {
        return starterMidPack;
    }

    public CampaignPack getStarterPack() {
        return starterPack;
    }

    public CampaignPack getCampaignTrailPack() {
        return campaignTrailPack;
    }

    public CampaignPack getFillerPack() {
        return fillerPack;
    }

    public CampaignPack getStarPack() {
        return starPack;
    }

    public CampaignPack getStandardPack() {
        return standardPack;
    }

    public CampaignPack getElitePack() {
        return elitePack;
    }

    public List<President> getAllPresidents() {
        return new ArrayList<President>(allPresidents);
    }

    public int getTotalPresidentCount() {
        return allPresidents == null ? 0 : allPresidents.size();
    }

    /**
     * Backward-compatible reward getters. The old one-match setup is now treated
     * as the Medium match.
     */
    public int getWinRewardPC() {
        return getMediumWinRewardPC();
    }

    public int getLossRewardPC() {
        return getMediumLossRewardPC();
    }

    public int getEasyWinRewardPC() {
        return EASY_WIN_REWARD_PC;
    }

    public int getEasyLossRewardPC() {
        return EASY_LOSS_REWARD_PC;
    }

    public int getMediumWinRewardPC() {
        return MEDIUM_WIN_REWARD_PC;
    }

    public int getMediumLossRewardPC() {
        return MEDIUM_LOSS_REWARD_PC;
    }

    public int getHardWinRewardPC() {
        return HARD_WIN_REWARD_PC;
    }

    public int getHardLossRewardPC() {
        return HARD_LOSS_REWARD_PC;
    }

    public String[] getMatchDifficultyNames() {
        return new String[] { "Easy", "Medium", "Hard" };
    }

    public int getMatchWinRewardPC(String matchDifficulty) {
        String difficulty = normalizeMatchDifficulty(matchDifficulty);
        if ("Easy".equals(difficulty)) {
            return EASY_WIN_REWARD_PC;
        } else if ("Hard".equals(difficulty)) {
            return HARD_WIN_REWARD_PC;
        } else {
            return MEDIUM_WIN_REWARD_PC;
        }
    }

    public int getMatchLossRewardPC(String matchDifficulty) {
        String difficulty = normalizeMatchDifficulty(matchDifficulty);
        if ("Easy".equals(difficulty)) {
            return EASY_LOSS_REWARD_PC;
        } else if ("Hard".equals(difficulty)) {
            return HARD_LOSS_REWARD_PC;
        } else {
            return MEDIUM_LOSS_REWARD_PC;
        }
    }

    public String getMatchDescription(String matchDifficulty) {
        String difficulty = normalizeMatchDifficulty(matchDifficulty);
        return difficulty + " Match: CPU " + difficulty + " AI, "
                + getCpuDeckDescription(difficulty)
                + ", win " + formatPC(getMatchWinRewardPC(difficulty))
                + ", loss " + formatPC(getMatchLossRewardPC(difficulty));
    }

    /*** V06 CAMPAIGN MATCH BRIDGE METHODS ***/

    /*** V06.8 PENDING PLAYABLE MATCH / ANTI-CHEESE METHODS ***/

    /**
     * Locks in a playable campaign match before the playable board opens.
     *
     * If the app is closed, killed, or crashes before the match result is
     * returned, the next campaign load will see this pending match and count it
     * as a forfeit loss with no reward. This prevents re-rolling tournament
     * rounds by quitting mid-match.
     */
    public synchronized boolean beginPendingPlayableMatch(CampaignMatchConfig config) {
        if (config == null) {
            System.out.println("Could not start playable match: missing match config.");
            return false;
        }

        String validationError = config.getValidationError();
        if (validationError != null && !validationError.isEmpty()) {
            System.out.println("Could not start playable match: " + validationError);
            return false;
        }

        if (!config.isPlayableExecutionMode()) {
            System.out.println("Could not start playable match: config was not marked playable.");
            return false;
        }

        if (hasPendingPlayableMatch() || hasUnsettledResult()) {
            System.out.println("Finish the outstanding match before launching another.");
            return false;
        }
        RewardCheckpoint before = null;
        if (config.isTournamentMatch()) {
            CampaignTournament tournament = getTournamentById(config.getTournamentId());
            if (!canStartTournamentRound(tournament, config.getTournamentRound())) {
                return false;
            }
            if (tournamentMatchRounds.containsKey(config) && tournamentMatchRounds.get(config) != tournamentRun) {
                System.out.println("This match was prepared for an earlier tournament run.");
                return false;
            }
            List<President> lockedDeck = tournamentRun == null ? getTournamentActiveDeck(tournament) : tournamentRun.deck;
            if (!sameTournamentDeck(lockedDeck, config.getPlayerPresidentDeck())) {
                System.out.println("This match does not use the tournament's locked deck.");
                return false;
            }
            if (tournamentRun == null) {
                before = new RewardCheckpoint();
                lockTournamentRun(tournament, lockedDeck);
            }
        }
        pendingPlayableMatchConfig = config;
        objectivesAtKickoff = player.getObjectiveProgress().completed();
        pendingPlayableMatchStartedAtMillis = System.currentTimeMillis();

        boolean saved = autosaveCampaign();
        if (saved) {
            if (config.isTournamentMatch()) {
                tournamentMatchRounds.put(config, tournamentRun);
            }
            System.out.println("Playable match locked in: " + config.getMatchTitle() + ".");
            System.out.println("If the app closes before this match finishes, it will count as a forfeit loss.");
        } else {
            clearPendingPlayableMatchInMemory();
            if (before != null) {
                before.restore();
            }
            System.out.println("Could not save the pending playable match. Match launch cancelled.");
        }
        return saved;
    }

    /**
     * Clears an unlaunched pending match, mostly for launch failures before the
     * playable board actually appears. Normal completed playable matches are
     * cleared automatically when their result is applied.
     */
    public synchronized boolean clearPendingPlayableMatch() {
        if (!hasPendingPlayableMatch()) {
            return true;
        }
        if (hasUnsettledResult() && unsettledResult.result.shouldApplyCampaignResult()) {
            System.out.println("Retry the completed result before clearing its match.");
            return false;
        }
        CampaignMatchConfig previous = pendingPlayableMatchConfig;
        long started = pendingPlayableMatchStartedAtMillis;
        clearPendingPlayableMatchInMemory();
        boolean saved = autosaveCampaign();
        if (saved) {
            if (hasUnsettledTournamentRound() && unsettledResult.result.getConfig() == previous) {
                unsettledResult = null;
            }
            System.out.println("Pending playable match cleared.");
        } else {
            pendingPlayableMatchConfig = previous;
            pendingPlayableMatchStartedAtMillis = started;
            if (previous.isTournamentMatch() && tournamentRun != null && !hasUnsettledTournamentRound()) {
                CampaignMatchResult cancelled = CampaignMatchResult.cancelled(previous, "The tournament round did not launch.");
                unsettledResult = new MatchSettlement(tournamentRun.tournament, tournamentRun.round, cancelled);
            }
        }
        return saved;
    }

    public boolean hasPendingPlayableMatch() {
        return pendingPlayableMatchConfig != null;
    }

    public String getPendingPlayableMatchSummary() {
        if (pendingPlayableMatchConfig == null) {
            return "No pending playable match.";
        }
        return pendingPlayableMatchConfig.getMatchTitle();
    }

    private void clearPendingPlayableMatchInMemory() {
        pendingPlayableMatchConfig = null;
        pendingPlayableMatchStartedAtMillis = 0L;
    }

    /**
     * Builds the standard CampaignMatchConfig for a quick-play campaign match.
     *
     * This is the key bridge object for v06. Sim mode and playable mode should
     * both start from the same config, which keeps deck construction, CPU pools,
     * names, and difficulty rules from drifting apart.
     */
    public CampaignMatchConfig buildQuickMatchConfig(String matchDifficulty, boolean playable) {
        String difficulty = normalizeMatchDifficulty(matchDifficulty);
        String playerName = player == null ? "Player" : player.getName();
        List<President> playerDeck = player == null
                ? new ArrayList<President>()
                : player.getActiveDeck();
        List<President> cpuDeck = getCpuPresidentsForQuickMatch(difficulty);

        CampaignMatchConfig config = CampaignMatchConfig.quickPlay(
                playerName,
                difficulty,
                playerDeck,
                cpuDeck,
                isCustomActiveDeckMode()
        );
        return config.withExecutionMode(playable
                ? CampaignMatchConfig.EXECUTION_MODE_PLAYABLE
                : CampaignMatchConfig.EXECUTION_MODE_SIMULATED);
    }

    /**
     * Builds the CampaignMatchConfig for one specific tournament round.
     *
     * RunCampaignMode should pass the locked tournament-entry deck here. If the
     * deck is null, CampaignMode falls back to the current best 10 era cards.
     */
    public synchronized CampaignMatchConfig buildTournamentRoundConfig(
            CampaignTournament tournament, int roundNumber,
            List<President> lockedTournamentDeck, boolean playable
    ) {
        if (tournament == null) {
            throw new IllegalArgumentException("Tournament cannot be null.");
        }

        List<President> playerDeck = lockedTournamentDeck;
        if (tournamentRun != null && tournamentRun.tournament.equals(tournament)) {
            playerDeck = tournamentRun.deck;
        } else if (playerDeck == null) {
            playerDeck = getTournamentActiveDeck(tournament);
        }
        List<President> cpuDeck = getCpuPresidentsForTournamentRound(tournament, roundNumber);
        String playerName = player == null ? "Player" : player.getName();

        CampaignMatchConfig config = CampaignMatchConfig.tournamentRound(
                playerName,
                tournament,
                roundNumber,
                playerDeck,
                cpuDeck
        );
        config = config.withExecutionMode(playable
                ? CampaignMatchConfig.EXECUTION_MODE_PLAYABLE
                : CampaignMatchConfig.EXECUTION_MODE_SIMULATED);
        if (tournamentRun != null && tournamentRun.tournament.equals(tournament) && tournamentRun.round == roundNumber) {
            tournamentMatchRounds.put(config, tournamentRun);
        }
        return config;
    }

    public List<President> getCpuPresidentsForQuickMatch(String matchDifficulty) {
        String difficulty = normalizeMatchDifficulty(matchDifficulty);
        List<President> cpuPresidents = CardData.getPresidents("full", null, getCpuMinRating(difficulty));
        Collections.sort(cpuPresidents, presidentAverageComparator());
        return cpuPresidents;
    }

    public String getCpuNameForDifficulty(String matchDifficulty) {
        return normalizeMatchDifficulty(matchDifficulty) + " CPU";
    }

    /*** V8.2 QUICK-MATCH ACTIVE DECK METHODS ***/

    public List<President> getActiveDeck() {
        return player == null ? new ArrayList<President>() : player.getActiveDeck();
    }

    public int getActiveDeckSize() {
        return player == null ? 0 : player.getActiveDeckSize();
    }

    public int getActiveDeckMaxSize() {
        return player == null ? 10 : player.getActiveDeckMaxSize();
    }

    public double getActiveDeckStrength() {
        return player == null ? 0.0 : player.getActiveDeckStrength();
    }

    public String getActiveDeckModeLabel() {
        return player == null ? "Auto-Best" : player.getActiveDeckModeLabel();
    }

    /*** V8.4 PLAY TIME METHODS ***/

    public void restartPlayTimeSessionClock() {
        playTimeSessionAnchorMillis = System.currentTimeMillis();
    }

    public void flushPlayTimeToPlayer() {
        if (player == null) {
            restartPlayTimeSessionClock();
            return;
        }

        long now = System.currentTimeMillis();
        if (playTimeSessionAnchorMillis <= 0L) {
            playTimeSessionAnchorMillis = now;
            return;
        }

        long elapsed = now - playTimeSessionAnchorMillis;
        if (elapsed > 0L) {
            player.addPlayTimeMillis(elapsed);
        }
        playTimeSessionAnchorMillis = now;
    }

    public long getTotalPlayTimeMillis() {
        if (player == null) {
            return 0L;
        }

        long total = player.getTotalPlayTimeMillis();
        long now = System.currentTimeMillis();
        if (playTimeSessionAnchorMillis > 0L && now > playTimeSessionAnchorMillis) {
            total += now - playTimeSessionAnchorMillis;
        }
        return Math.max(0L, total);
    }

    public long getTotalPlayTimeMinutes() {
        return getTotalPlayTimeMillis() / 60000L;
    }

    public String getFormattedPlayTime() {
        return CampaignPlayer.formatPlayTime(getTotalPlayTimeMillis());
    }

    public boolean isCustomActiveDeckMode() {
        return player != null && player.isCustomActiveDeckMode();
    }

    public boolean setActiveDeckAutoMode() {
        if (player == null) {
            return false;
        }
        player.setActiveDeckAutoMode();
        return autosaveCampaign();
    }

    public boolean setCustomActiveDeck(List<President> customDeck) {
        if (player == null) {
            return false;
        }
        boolean updated = player.setCustomActiveDeck(customDeck);
        if (!updated) {
            return false;
        }
        return autosaveCampaign();
    }

    public List<President> getBestOwnedPresidents(int count) {
        return player == null ? new ArrayList<President>() : player.getBestPresidents(count);
    }

    /*** V13.0 LEAGUE MODE BACKEND METHODS ***/

    /** Collection size determines normal placement. Earlier divisions can be replayed for a missing title. */
    public List<CampaignLeagueDivision> getLeagueDivisions() {
        return new ArrayList<CampaignLeagueDivision>(leagueDivisions);
    }

    public CampaignLeagueDivision getCurrentLeagueDivision() {
        int collectionSize = player == null ? 0 : player.getCollectionSize();
        CampaignLeagueDivision current = null;
        if (leagueDivisions == null) {
            return null;
        }
        for (CampaignLeagueDivision division : leagueDivisions) {
            if (division != null && division.isUnlockedByCollectionSize(collectionSize)) {
                if (current == null || division.getMinimumCollectionSize() > current.getMinimumCollectionSize()) {
                    current = division;
                }
            }
        }
        return current;
    }

    public CampaignLeagueDivision getNextLeagueDivision() {
        int collectionSize = player == null ? 0 : player.getCollectionSize();
        CampaignLeagueDivision next = null;
        if (leagueDivisions == null) {
            return null;
        }
        for (CampaignLeagueDivision division : leagueDivisions) {
            if (division != null && collectionSize < division.getMinimumCollectionSize()) {
                if (next == null || division.getMinimumCollectionSize() < next.getMinimumCollectionSize()) {
                    next = division;
                }
            }
        }
        return next;
    }

    public CampaignLeagueDivision getLeagueDivisionById(String divisionId) {
        String cleanId = CampaignLeagueDivision.cleanId(divisionId);
        if (cleanId.isEmpty() || leagueDivisions == null) {
            return null;
        }
        for (CampaignLeagueDivision division : leagueDivisions) {
            if (division != null && cleanId.equalsIgnoreCase(division.getId())) {
                return division;
            }
        }
        return null;
    }

    public CampaignLeagueSeason getActiveLeagueSeason() {
        return player == null ? null : player.getActiveLeagueSeason();
    }

    public boolean hasActiveLeagueSeason() {
        CampaignLeagueSeason season = getActiveLeagueSeason();
        return season != null && !season.isRewardClaimed();
    }

    public CampaignLeagueDivision getActiveLeagueSeasonDivision() {
        CampaignLeagueSeason season = getActiveLeagueSeason();
        return season == null ? null : getLeagueDivisionById(season.getDivisionId());
    }

    public boolean canStartLeagueSeason() {
        return getCurrentLeagueDivision() != null && !hasActiveLeagueSeason()
                && !hasPendingPlayableMatch() && !hasUnsettledResult();
    }

    public boolean canStartLeagueTrophyRun(CampaignLeagueDivision division) {
        return eligibleLeagueTrophyDivision(division) != null;
    }

    private CampaignLeagueDivision eligibleLeagueTrophyDivision(CampaignLeagueDivision requested) {
        if (requested == null || !canStartLeagueSeason()) {
            return null;
        }
        CampaignLeagueDivision division = getLeagueDivisionById(requested.getId());
        CampaignLeagueDivision current = getCurrentLeagueDivision();
        if (division == null || division.getMinimumCollectionSize() >= current.getMinimumCollectionSize()
                || getLeagueRecord(division).getTitles() > 0) {
            return null;
        }
        return division;
    }

    public synchronized boolean startLeagueTrophyRun(CampaignLeagueDivision requested) {
        CampaignLeagueDivision division = eligibleLeagueTrophyDivision(requested);
        if (division == null) {
            System.out.println("A trophy run is only available for an earlier division with a missing title, between seasons.");
            return false;
        }
        return beginLeagueSeason(division, true);
    }

    public synchronized boolean startLeagueSeason() {
        if (player == null) {
            System.out.println("No campaign player loaded.");
            return false;
        }
        CampaignLeagueDivision division = getCurrentLeagueDivision();
        if (division == null) {
            System.out.println("League Mode unlocks at 25 owned candidates.");
            return false;
        }

        if (!canStartLeagueSeason()) {
            System.out.println("Finish your current match or claim your League season before starting another.");
            return false;
        }
        return beginLeagueSeason(division, false);
    }

    private boolean beginLeagueSeason(CampaignLeagueDivision division, boolean trophyRun) {
        CampaignLeagueSeason previous = getActiveLeagueSeason();
        player.setActiveLeagueSeason(new CampaignLeagueSeason(division.getId(), division.getSeasonLength(), trophyRun));
        if (!autosaveCampaign()) {
            player.setActiveLeagueSeason(previous);
            System.out.println("Could not save the new League season.");
            return false;
        }
        System.out.println("Started " + division.getDisplayName() + ".");
        return true;
    }

    public CampaignMatchConfig buildLeagueMatchConfig(boolean playable) {
        CampaignLeagueSeason season = getActiveLeagueSeason();
        if (season == null) {
            throw new IllegalStateException("No active League season exists.");
        }
        if (season.isCompleted()) {
            throw new IllegalStateException("The active League season is already complete.");
        }

        CampaignLeagueDivision division = getLeagueDivisionById(season.getDivisionId());
        if (division == null) {
            throw new IllegalStateException("Active League division was not found.");
        }

        String playerName = player == null ? "Player" : player.getName();
        List<President> playerDeck = player == null
                ? new ArrayList<President>()
                : player.getPresidentCollection();
        List<President> cpuDeck = getCpuPresidentsForLeague(division);

        CampaignMatchConfig config = CampaignMatchConfig.leagueGame(
                playerName,
                division,
                season.getNextGameNumber(),
                playerDeck,
                cpuDeck
        );
        return config.withExecutionMode(playable
                ? CampaignMatchConfig.EXECUTION_MODE_PLAYABLE
                : CampaignMatchConfig.EXECUTION_MODE_SIMULATED);
    }

    public List<President> getCpuPresidentsForLeague(CampaignLeagueDivision division) {
        double minimumRating = division == null
                ? CampaignLeagueDivision.DEFAULT_CPU_MIN_RATING
                : division.getCpuMinimumRating();
        List<President> cpuPresidents = CardData.getPresidents("full", null, minimumRating);
        Collections.sort(cpuPresidents, presidentAverageComparator());
        return cpuPresidents;
    }

    public String getLeagueCpuDeckDescription(CampaignLeagueDivision division) {
        if (division == null) {
            return "1.0+ full CPU card pool";
        }
        return String.format(
                "%.1f+ full CPU card pool, CPU skill %.2f",
                division.getCpuMinimumRating(),
                division.getCpuAiDifficulty()
        );
    }

    public boolean playLeagueGame(boolean playable) {
        CampaignMatchConfig config = buildLeagueMatchConfig(playable);
        if (playable) {
            return beginPendingPlayableMatch(config);
        }
        CampaignMatchResult result = simulateCampaignMatchConfig(config);
        return applyLeagueMatchResult(result);
    }

    public synchronized boolean applyLeagueMatchResult(CampaignMatchResult result) {
        if (hasUnsettledResult() && result != unsettledResult.result) return false;
        if (result == null) {
            System.out.println("No League match result was returned.");
            return false;
        }
        CampaignLeagueSeason season = getActiveLeagueSeason();
        CampaignMatchConfig config = result.getConfig();
        if (season == null || season.isCompleted() || config == null || !config.isLeagueMatch()
                || !season.getDivisionId().equals(config.getLeagueDivisionId())
                || season.getNextGameNumber() != config.getLeagueGameNumber()
                || (config.isPlayableExecutionMode() ? config != pendingPlayableMatchConfig : hasPendingPlayableMatch())) {
            System.out.println("This result does not belong to the current League game.");
            return false;
        }
        if (!result.shouldApplyCampaignResult()) {
            System.out.println("League match did not finish: " + result.getMessage());
            clearPendingPlayableMatchInMemory();
            autosaveCampaign();
            return false;
        }

        CampaignLeagueDivision division = getLeagueDivisionById(season.getDivisionId());
        if (division == null) {
            System.out.println("Active League division was not found.");
            clearPendingPlayableMatchInMemory();
            autosaveCampaign();
            return false;
        }

        RewardCheckpoint before = new RewardCheckpoint();
        boolean forfeitLikeResult = isForfeitLikeResult(result);
        int pcReward = forfeitLikeResult
                ? 0
                : (result.didPlayerWin() ? division.getWinRewardPC() : division.getLossRewardPC());

        player.recordMatch(result.didPlayerWin());
        recordMatchProgress(result, false);
        String historySeason = getLeagueSeasonUsageKey(result);
        season.recordGame(result, forfeitLikeResult, pcReward);
        player.addPC(pcReward);
        finalizeLeagueSeasonHistoryIfNeeded(season);

        System.out.println();
        if (result.didPlayerWin()) {
            System.out.println("You won " + division.getName() + " Game " + season.getGamesPlayed() + "!");
        } else if (forfeitLikeResult) {
            System.out.println("You forfeited " + division.getName() + " Game " + season.getGamesPlayed() + ".");
        } else {
            System.out.println("You lost " + division.getName() + " Game " + season.getGamesPlayed() + ".");
        }
        printResultFinalScore(result, division.getDifficulty());
        if (pcReward > 0) {
            System.out.println("League game reward: " + formatPC(pcReward) + ".");
        } else if (forfeitLikeResult) {
            System.out.println("No Political Capital earned for a forfeit.");
        }

        System.out.println("League season: " + season.getRecordText() + " ("
                + season.getProgressText() + ").");
        if (season.isCompleted()) {
            System.out.println("League season complete. Final reward: "
                    + getLeagueSeasonRewardText(season, division));
        } else {
            System.out.println("Current final reward: "
                    + getLeagueSeasonRewardText(season, division));
        }

        before.archive(result, pcReward, 0, historySeason, Collections.emptyList());
        clearPendingPlayableMatchInMemory();
        return saveMatchResult(before, result, null);
    }

    public CampaignLeagueDivision.RewardTier getLeagueSeasonRewardTier(
            CampaignLeagueSeason season, CampaignLeagueDivision division
    ) {
        if (season == null || division == null) {
            return null;
        }
        return division.getRewardTierForWins(season.getWins());
    }

    public String getLeagueSeasonRewardText(CampaignLeagueSeason season, CampaignLeagueDivision division) {
        if (season == null || division == null) {
            return "No active League season";
        }
        CampaignLeagueDivision.RewardTier currentTier = getLeagueSeasonRewardTier(season, division);
        CampaignLeagueDivision.RewardTier nextTier = division.getNextRewardTierForWins(season.getWins());

        String currentText = currentTier == null
                ? "No final pack yet"
                : currentTier.getPackName(division);
        if (nextTier == null) {
            return currentText + " | Top tier reached";
        }
        return currentText + " | Next: " + nextTier.getWinsRequired() + "+ wins for "
                + nextTier.getPackName(division);
    }

    public CampaignPack getLeagueSeasonRewardPack() {
        CampaignLeagueSeason season = getActiveLeagueSeason();
        CampaignLeagueDivision division = getActiveLeagueSeasonDivision();
        CampaignLeagueDivision.RewardTier tier = getLeagueSeasonRewardTier(season, division);
        if (season == null || division == null || !season.isCompleted() || tier == null) {
            return null;
        }
        return new CampaignPack(
                LEAGUE_REWARD_PACK_CARD_COUNT,
                0,
                tier.getMinimumRating(),
                LEAGUE_REWARD_PACK_MAX_RATING,
                allPresidents,
                null
        );
    }

    public String getLeagueSeasonRewardPackName() {
        CampaignLeagueSeason season = getActiveLeagueSeason();
        CampaignLeagueDivision division = getActiveLeagueSeasonDivision();
        CampaignLeagueDivision.RewardTier tier = getLeagueSeasonRewardTier(season, division);
        if (division == null || tier == null) {
            return "League Reward Pack";
        }
        return tier.getPackName(division);
    }

    public synchronized boolean claimLeagueSeasonReward() {
        beginPackReveal();
        CampaignLeagueSeason season = getActiveLeagueSeason();
        CampaignLeagueDivision division = getActiveLeagueSeasonDivision();
        if (season == null || division == null) {
            System.out.println("No League season reward is available.");
            return false;
        }
        if (!season.isCompleted()) {
            System.out.println("Finish the League season before claiming a reward.");
            return false;
        }

        RewardCheckpoint before = new RewardCheckpoint();
        finalizeLeagueSeasonHistoryIfNeeded(season);
        CampaignPack rewardPack = getLeagueSeasonRewardPack();
        if (rewardPack == null) {
            System.out.println("League season complete: " + season.getRecordText()
                    + ". No final pack earned below 3 wins.");
        } else {
            boolean opened = openPackInternal(
                    getLeagueSeasonRewardPackName(),
                    rewardPack,
                    false,
                    LEAGUE_DUPLICATE_SALE_PERCENT,
                    false,
                    false,
                    CampaignCardRecord.Source.LEAGUE_REWARD
            );
            if (!opened) {
                before.restore();
                discardPackReveal();
                return false;
            }
        }

        season.setRewardClaimed(true);
        player.clearActiveLeagueSeason();
        if (!autosaveCampaign()) {
            before.restore();
            discardPackReveal();
            System.out.println("League reward could not be saved. Your season is available to claim again.");
            return false;
        }
        return true;
    }

    public CampaignLeagueRecord getLeagueRecord(CampaignLeagueDivision division) {
        if (player == null || division == null) {
            return new CampaignLeagueRecord(division == null ? "" : division.getId());
        }
        return player.getLeagueRecord(division.getId());
    }

    public List<CampaignLeagueRecord> getLeagueRecords() {
        return player == null ? new ArrayList<CampaignLeagueRecord>() : player.getLeagueRecords();
    }

    public String getLeagueStatusText() {
        CampaignLeagueDivision current = getCurrentLeagueDivision();
        CampaignLeagueDivision next = getNextLeagueDivision();
        int collectionSize = player == null ? 0 : player.getCollectionSize();

        if (current == null) {
            int needed = next == null ? 25 : next.getMinimumCollectionSize();
            return "League Mode locked: " + collectionSize + "/" + needed + " cards owned.";
        }

        String text = "Current League: " + current.getDisplayName()
                + " | Collection: " + collectionSize + " cards";
        if (next != null) {
            text += " | Next: " + next.getName() + " at "
                    + next.getMinimumCollectionSize() + " cards";
        } else {
            text += " | Top division unlocked";
        }
        return text;
    }

    private void finalizeLeagueSeasonHistoryIfNeeded(CampaignLeagueSeason season) {
        if (player == null || season == null || !season.isCompleted() || season.isHistoryRecorded()) {
            return;
        }
        player.recordCompletedLeagueSeason(season);
    }

    /**
     * Runs an AI-vs-AI simulation from the same CampaignMatchConfig that a
     * playable match would use.
     *
     * This keeps v06 safe: the GUI can offer both Sim and Play, but both paths
     * use the same player deck, CPU deck, difficulty, and match metadata.
     */
    public CampaignMatchResult simulateCampaignMatchConfig(CampaignMatchConfig config) {
        if (config == null) {
            return CampaignMatchResult.error(null, "Campaign match config was missing.");
        }

        String validationError = config.getValidationError();
        if (validationError != null && !validationError.isEmpty()) {
            System.out.println(validationError);
            return CampaignMatchResult.error(config, validationError);
        }

        CampaignMatchConfig simulatedConfig = config.isPlayableExecutionMode()
                ? config.withExecutionMode(CampaignMatchConfig.EXECUTION_MODE_SIMULATED) : config;

        MatchResult result = simulateAIMatch(
                simulatedConfig,
                getPlayerDeckDescriptionForConfig(simulatedConfig),
                getCpuDeckDescriptionForConfig(simulatedConfig),
                calculateDeckStrength(simulatedConfig.getPlayerPresidentDeck())
        );

        String finalScoreText = "Final score: " + simulatedConfig.getPlayerName() + " "
                + result.playerRoundsWon + " - " + simulatedConfig.getCpuName() + " "
                + result.cpuRoundsWon;

        return CampaignMatchResult.builder(simulatedConfig)
                .resultType(CampaignMatchResult.RESULT_COMPLETED)
                .objectiveMatch(result.objectives)
                .playerWon(result.playerWon)
                .playerRoundsWon(result.playerRoundsWon)
                .cpuRoundsWon(result.cpuRoundsWon)
                .finalScoreText(finalScoreText)
                .message(result.playerWon ? "Campaign match won." : "Campaign match lost.")
                .build();
    }

    /**
     * Applies quick-play rewards from either a simulated result or a future
     * playable result returned by RunElectionGameCombined.
     */
    public synchronized boolean applyQuickMatchResult(String matchDifficulty, CampaignMatchResult result) {
        if (hasUnsettledResult() && result != unsettledResult.result) return false;
        if (result == null) {
            System.out.println("No campaign match result was returned.");
            return false;
        }
        if (!result.shouldApplyCampaignResult()) {
            System.out.println("Campaign match did not finish: " + result.getMessage());
            clearPendingPlayableMatchInMemory();
            autosaveCampaign();
            return false;
        }

        if (result.getConfig() != null && result.getConfig().isPlayableExecutionMode()) {
            if (result == settledMatch) return result.didPlayerWin();
            if (result.getConfig() != pendingPlayableMatchConfig) return false;
        }
        String difficulty = normalizeMatchDifficulty(matchDifficulty);
        if (result.getConfig() != null) {
            difficulty = normalizeMatchDifficulty(result.getConfig().getDifficulty());
        }

        RewardCheckpoint before = new RewardCheckpoint();
        boolean forfeitLikeResult = isForfeitLikeResult(result);

        int reward;
        if (forfeitLikeResult) {
            // Forfeits / resignations / interrupted playable quick matches count
            // as losses, but must never pay the normal quick-match consolation
            // reward. Otherwise the player can farm PC by repeatedly forfeiting.
            reward = 0;
        } else {
            reward = result.didPlayerWin()
                    ? getMatchWinRewardPC(difficulty)
                    : getMatchLossRewardPC(difficulty);
        }

        player.recordMatch(result.didPlayerWin());
        recordMatchProgress(result, false);
        if (wonWithBudgetDeck(result)) {
            player.getObjectiveProgress().advance(CampaignObjective.NO_BIG_DONORS);
        }
        player.addPC(reward);

        System.out.println();
        if (result.didPlayerWin()) {
            System.out.println("You won the " + difficulty + " campaign match!");
        } else if (forfeitLikeResult) {
            System.out.println("You forfeited the " + difficulty + " campaign match.");
        } else {
            System.out.println("You lost the " + difficulty + " campaign match.");
        }

        String finalScoreText = result.getFinalScoreText();
        if (finalScoreText == null || finalScoreText.trim().isEmpty()) {
            System.out.println("Final score: " + player.getName() + " "
                    + result.getPlayerRoundsWon() + " - " + getCpuNameForDifficulty(difficulty)
                    + " " + result.getCpuRoundsWon());
        } else {
            System.out.println(finalScoreText);
        }
        if (reward > 0) {
            System.out.println("You earned " + formatPC(reward) + ".");
        } else if (forfeitLikeResult) {
            System.out.println("No Political Capital earned for a forfeit.");
        } else {
            System.out.println("You earned " + formatPC(0) + ".");
        }
        System.out.println("Campaign record: " + player.getRecordSummary());
        printStatus();
        before.archive(result, reward, 0, null, Collections.emptyList());
        clearPendingPlayableMatchInMemory();
        return saveMatchResult(before, result, difficulty);
    }

    private static boolean wonWithBudgetDeck(CampaignMatchResult result) {
        CampaignMatchConfig config = result.getConfig();
        if (config == null || !config.isQuickPlayMatch() || !config.usedCustomPlayerDeck()
                || !"Hard".equals(config.getDifficulty()) || !result.didPlayerWin()
                || !CampaignMatchResult.RESULT_COMPLETED.equals(result.getResultType())
                || result.wasCancelled() || result.wasResigned() || result.getPlayerRoundsWon() != 3 || result.getCpuRoundsWon() >= 3) {
            return false;
        }
        List<President> lineup = config.getPlayerPresidentDeck();
        return lineup.size() == 10 && lineup.stream().allMatch(card -> Math.round(100 * card.getAv()) < 400);
    }

    /** Both execution modes advance objectives. Personal card history uses the playable-mode guard. */
    private void recordMatchProgress(
            CampaignMatchResult result, boolean tournamentTitleWon
    ) {
        if (player == null || result == null) {
            return;
        }
        CampaignObjectiveSession.apply(player.getObjectiveProgress(), result.getObjectiveMatch());
        player.applyPlayableCardUsage(
                result,
                getTotalPlayTimeMillis(),
                result.getCompletedAtMillis(),
                tournamentTitleWon,
                getLeagueSeasonUsageKey(result)
        );
    }

    private String getLeagueSeasonUsageKey(CampaignMatchResult result) {
        if (result == null || result.getConfig() == null
                || !result.getConfig().isLeagueMatch() || player == null) {
            return "";
        }

        String divisionId = result.getConfig().getLeagueDivisionId();
        CampaignLeagueRecord record = player.getLeagueRecord(divisionId);
        int seasonNumber = record == null ? 1 : record.getSeasonsPlayed() + 1;
        return CampaignLeagueDivision.cleanId(divisionId) + "#" + seasonNumber;
    }

    private boolean saveMatchResult(RewardCheckpoint before, CampaignMatchResult result, String quickDifficulty) {
        if (!autosaveCampaign()) {
            before.restore();
            unsettledResult = new MatchSettlement(result, quickDifficulty);
            return false;
        }
        settledMatch = result;
        settledEdition = before.edition;
        unsettledResult = null;
        return result.didPlayerWin();
    }

    private boolean isForfeitLikeResult(CampaignMatchResult result) {
        if (result == null) {
            return false;
        }
        return result.wasResigned()
                || CampaignMatchResult.RESULT_RESIGNED.equals(result.getResultType());
    }

    /** Rewards can alter card history, records, and a pending match before the slot write. */
    private final class RewardCheckpoint {
        private final int historySize = player.matchHistory.size();
        private final int leagueWins = getActiveLeagueSeason() == null ? 0 : getActiveLeagueSeason().getWins();
        private MatchEdition edition;

        private void archive(CampaignMatchResult result, int pc, int bonus, String season, List<OpenedPack> packs) {
            CampaignMatchConfig config = result.getConfig();
            if (config == null || !config.isPlayableExecutionMode()) return;
            java.util.Set<CampaignObjective> earned = new CampaignMilestones(player, sets).forSave().completed();
            java.util.Set<CampaignObjective> prior = config == pendingMatch ? objectivesAtKickoff : objectives.completed();
            earned.removeAll(prior);
            // Publish once inside the same save transaction as the result and its payout.
            edition = new MatchEdition(CampaignMode.this,
                    new MatchEdition.Before(player.getPC() - pc, leagueWins, prior), result);
            player.matchHistory.record(result, config == pendingMatch ? pendingStarted : 0, season,
                    getCpuAIDifficulty(config, config.getDifficulty()), pc, bonus, packs, earned, edition);
        }

        private final CampaignPlayer.InventorySnapshot inventory = player.snapshotInventory();
        private final CampaignObjectiveProgress objectives = player.getObjectiveProgress().copy();
        private final int wins = player.getWins();
        private final int losses = player.getLosses();
        private final long playTime = player.getTotalPlayTimeMillis();
        private final long timeAnchor = playTimeSessionAnchorMillis;
        private final String tournaments = player.getTournamentRecordsSaveString();
        private final String leagues = player.getLeagueRecordsSaveString();
        private final String leagueSeason = player.getActiveLeagueSeasonSaveString();
        private final CampaignMatchConfig pendingMatch = pendingPlayableMatchConfig;
        private final long pendingStarted = pendingPlayableMatchStartedAtMillis;
        private final TournamentRun previousRun = tournamentRun;
        private final CampaignTournamentFinish previousReview = tournamentReview;

        private void restore() {
            player.matchHistory.restoreSize(historySize);
            player.restoreInventory(inventory);
            player.getObjectiveProgress().restore(objectives);
            player.setRecord(wins, losses);
            player.setTotalPlayTimeMillis(playTime);
            playTimeSessionAnchorMillis = timeAnchor;
            player.loadTournamentRecordsFromSaveString(tournaments);
            player.loadLeagueRecordsFromSaveString(leagues);
            player.loadActiveLeagueSeasonFromSaveString(leagueSeason);
            pendingPlayableMatchConfig = pendingMatch;
            pendingPlayableMatchStartedAtMillis = pendingStarted;
            tournamentRun = previousRun;
            tournamentReview = previousReview;
        }
    }

    /** Retains the actual played result for a retry after a failed save, including simulated games. */
    private final class MatchSettlement {
        private final CampaignPlayer owner = player;
        private final int slot = activeSaveSlot;
        private final CampaignTournament tournament;
        private final int round;
        private final CampaignMatchResult result;

        private final String quickDifficulty;

        private MatchSettlement(CampaignMatchResult result, String quickDifficulty) {
            this(null, 0, result, quickDifficulty);
        }

        private MatchSettlement(CampaignTournament tournament, int round, CampaignMatchResult result) {
            this(tournament, round, result, null);
        }

        private MatchSettlement(CampaignTournament tournament, int round, CampaignMatchResult result, String quickDifficulty) {
            this.quickDifficulty = quickDifficulty;
            this.tournament = tournament;
            this.round = round;
            this.result = result;
        }
    }

    private MatchSettlement unsettledResult;

    public boolean hasUnsettledTournamentRound() {
        return hasUnsettledResult() && unsettledResult.tournament != null;
    }

    public boolean hasUnsettledResult() {
        if (unsettledResult != null && (unsettledResult.owner != player || unsettledResult.slot != activeSaveSlot)) {
            unsettledResult = null;
        }
        return unsettledResult != null;
    }

    public CampaignTournament getUnsettledTournament() {
        return hasUnsettledTournamentRound() ? unsettledResult.tournament : null;
    }

    public int getUnsettledTournamentRoundNumber() {
        return hasUnsettledTournamentRound() ? unsettledResult.round : 0;
    }

    public boolean retryUnsettledResult() {
        if (!hasUnsettledResult()) return false;
        if (hasUnsettledTournamentRound()) return retryUnsettledTournamentRound();
        CampaignMatchResult result = unsettledResult.result;
        return unsettledResult.quickDifficulty == null ? applyLeagueMatchResult(result)
                : applyQuickMatchResult(unsettledResult.quickDifficulty, result);
    }

    public boolean retryUnsettledTournamentRound() {
        if (!hasUnsettledTournamentRound()) {
            return false;
        }
        return applyTournamentRoundResult(unsettledResult.tournament, unsettledResult.round, unsettledResult.result);
    }

    private boolean deferMatchSettlement(RewardCheckpoint before, CampaignTournament tournament,
            int round, CampaignMatchResult result) {
        before.restore();
        discardPackReveal();
        unsettledResult = new MatchSettlement(tournament, round, result);
        System.out.println("Tournament result could not be saved. Retry this completed round to record its result and rewards.");
        return false;
    }

    /** Applies one tournament-round result from either sim mode or playable mode. */
    public synchronized boolean applyTournamentRoundResult(
            CampaignTournament tournament, int roundNumber, CampaignMatchResult result
    ) {
        if (hasUnsettledResult() && (result != unsettledResult.result
                || tournament != unsettledResult.tournament || roundNumber != unsettledResult.round)) {
            System.out.println("Retry the previous tournament result first.");
            return false;
        }
        if (tournament == null) {
            System.out.println("That tournament does not exist.");
            return false;
        }
        if (roundNumber < 1 || roundNumber > 3) {
            System.out.println("Tournament round must be 1, 2, or 3.");
            return false;
        }
        if (result == null) {
            System.out.println("No tournament match result was returned.");
            return false;
        }
        CampaignMatchConfig config = result.getConfig();
        if (tournamentRun == null || !tournamentRun.tournament.equals(tournament) || tournamentRun.round != roundNumber
                || config == null || !config.isTournamentMatch() || !tournament.getId().equals(config.getTournamentId())
                || roundNumber != config.getTournamentRound() || !sameTournamentDeck(tournamentRun.deck, config.getPlayerPresidentDeck())
                || (config.isPlayableExecutionMode() ? pendingPlayableMatchConfig != config
                        : hasPendingPlayableMatch() || tournamentMatchRounds.get(config) != tournamentRun)) {
            System.out.println("This result does not belong to the current tournament round.");
            return false;
        }
        if (!result.shouldApplyCampaignResult()) {
            System.out.println("Tournament match did not finish: " + result.getMessage());
            if (!clearPendingPlayableMatch()) {
                unsettledResult = new MatchSettlement(tournament, roundNumber, result);
            } else {
                unsettledResult = null;
            }
            return false;
        }

        beginPackReveal();
        RewardCheckpoint before = new RewardCheckpoint();
        int previousPC = player.getPC();
        String difficulty = tournament.getRoundDifficulty(roundNumber);
        boolean firstTournamentTitle = roundNumber == 3
                && result.didPlayerWin()
                && !player.hasTournamentTitle(tournament.getId());

        int championCards = firstTournamentTitle ? getAvailableChampionCardCount(tournament) : 0;
        int bonusPC = firstTournamentTitle ? CampaignEconomy.getFirstTournamentTitleBonusPC(championCards) : 0;

        player.recordMatch(result.didPlayerWin());
        recordMatchProgress(
                result, roundNumber == 3 && result.didPlayerWin()
        );

        System.out.println();
        if (result.didPlayerWin()) {
            player.recordTournamentRoundWin(tournament.getId(), roundNumber);
            int pcReward = tournament.getRoundWinPC(roundNumber);
            int souvenirCards = CampaignEconomy.getTournamentRoundSouvenirCardCount(roundNumber);
            if (pcReward > 0) {
                player.addPC(pcReward);
            }
            System.out.println("You won Round " + roundNumber + " of "
                    + tournament.getTournamentName() + "!");
            printResultFinalScore(result, difficulty);
            System.out.println("Round " + roundNumber + " reward: "
                    + formatTournamentReward(pcReward, souvenirCards, tournament.getSouvenirPackName())
                    + ".");

            if (!awardTournamentSouvenirPack(tournament, souvenirCards)) {
                return deferMatchSettlement(before, tournament, roundNumber, result);
            }

            if (roundNumber == 3) {
                if (firstTournamentTitle) {
                    player.addPC(bonusPC);
                    System.out.println("First championship bonus: " + formatPC(bonusPC)
                            + (championCards > 0 ? " + " + formatCardRewardCount(championCards, tournament.getChampionPackName()) : "")
                            + ".");
                    if (!awardTournamentChampionPack(tournament, championCards)) {
                        return deferMatchSettlement(before, tournament, roundNumber, result);
                    }
                }

                System.out.println("You cleared " + tournament.getTournamentName() + "!");
            }
        } else {
            player.recordTournamentRoundLoss(tournament.getId(), roundNumber, result.wasResigned());
            if (result.wasResigned()) {
                System.out.println("You resigned Round " + roundNumber + " of "
                        + tournament.getTournamentName() + ".");
            } else {
                System.out.println("You lost Round " + roundNumber + " of "
                        + tournament.getTournamentName() + ".");
            }
            printResultFinalScore(result, difficulty);
            System.out.println("Tournament ended. No reward earned for this round.");
        }

        System.out.println("Campaign record: " + player.getRecordSummary());
        printStatus();
        clearPendingPlayableMatchInMemory();
        boolean sweep = tournamentRun.sweepStillPossible && result.didPlayerWin()
                && CampaignMatchResult.RESULT_COMPLETED.equals(result.getResultType())
                && result.getPlayerRoundsWon() == 3 && result.getCpuRoundsWon() == 0;
        if (roundNumber == 3 && sweep) {
            player.getObjectiveProgress().advance(CampaignObjective.UNOPPOSED_APPARENTLY);
        }
        before.archive(result, player.getPC() - previousPC, bonusPC, null, openedPacks);
        String roundScore = result.getPlayerRoundsWon() + "–" + result.getCpuRoundsWon();
        tournamentReview = tournamentReview.record(roundScore, result.didPlayerWin(), isForfeitLikeResult(result),
                player.getPC() - previousPC - bonusPC, firstTournamentTitle, bonusPC, openedPacks);
        tournamentRun = result.didPlayerWin() && roundNumber < 3
                ? new TournamentRun(tournament, tournamentRun.deck, roundNumber + 1, sweep) : null;
        if (!autosaveCampaign()) {
            return deferMatchSettlement(before, tournament, roundNumber, result);
        }
        settledMatch = result;
        settledEdition = before.edition;
        unsettledResult = null;
        if (tournamentRun != null) {
            System.out.println("Round " + tournamentRun.round + " is ready. Your progress and tournament deck are saved.");
        }
        return result.didPlayerWin();
    }

    private void printResultFinalScore(CampaignMatchResult result, String difficulty) {
        String finalScoreText = result.getFinalScoreText();
        if (finalScoreText == null || finalScoreText.trim().isEmpty()) {
            System.out.println("Final score: " + player.getName() + " "
                    + result.getPlayerRoundsWon() + " - " + difficulty + " CPU "
                    + result.getCpuRoundsWon());
        } else {
            System.out.println(finalScoreText);
        }
    }

    private String getPlayerDeckDescriptionForConfig(CampaignMatchConfig config) {
        if (config != null && config.isTournamentMatch()) {
            String eraName = config.getTournamentEraName().isEmpty()
                    ? "era"
                    : config.getTournamentEraName();
            return "Player sim: Medium AI using tournament-entry " + eraName + " deck";
        }
        if (config != null && config.isLeagueMatch()) {
            return "Player sim: Medium AI using full owned collection";
        }
        return "Player sim: Medium AI using Active Deck";
    }

    private String getCpuDeckDescriptionForConfig(CampaignMatchConfig config) {
        if (config != null && config.isTournamentMatch()) {
            String eraName = config.getTournamentEraName().isEmpty()
                    ? "era"
                    : config.getTournamentEraName();
            return "CPU sim: " + config.getDifficulty() + " AI using full "
                    + eraName + " card pool";
        }
        if (config != null && config.isLeagueMatch()) {
            CampaignLeagueDivision division = getLeagueDivisionById(config.getLeagueDivisionId());
            return "CPU sim: " + config.getDifficulty() + " AI using "
                    + getLeagueCpuDeckDescription(division);
        }
        String difficulty = config == null ? "Medium" : normalizeMatchDifficulty(config.getDifficulty());
        return "CPU sim: " + difficulty + " AI using " + getCpuDeckDescription(difficulty);
    }

    public static int getMaxSaveSlots() {
        return MAX_SAVE_SLOTS;
    }

    /**
     * Backward-compatible helper for older UI code. New v8 code should prefer
     * instance methods like getActiveSaveFilePath() and slot-specific methods.
     */
    public static String getSaveFilePath() {
        return getSaveSlotPath(1);
    }

    public static String getLegacySaveFilePath() {
        return LEGACY_SAVE_FILE_PATH;
    }

    public static String getSaveDirectoryPath() {
        return SAVE_DIRECTORY_PATH;
    }

    public static String getSaveSlotPath(int slot) {
        return getSaveSlotFile(slot).getPath();
    }

    public int getActiveSaveSlot() {
        return activeSaveSlot;
    }

    public boolean setActiveSaveSlot(int slot) {
        if (!isValidSaveSlot(slot)) {
            return false;
        }
        if (slot != activeSaveSlot) {
            discardPackReveal();
        }
        activeSaveSlot = slot;
        writeActiveSaveSlot(slot);
        return true;
    }

    public String getActiveSaveFilePath() {
        return getSaveSlotPath(activeSaveSlot);
    }

    public static String getSaveBackupDirectoryPath() {
        return SAVE_BACKUP_DIRECTORY_PATH;
    }

    public static String getAutomaticBackupPath(int slot) {
        return getAutomaticBackupFile(slot).getPath();
    }

    public boolean hasAutomaticBackup(int slot) {
        return isValidSaveSlot(slot) && getAutomaticBackupFile(slot).exists();
    }

    public boolean hasActiveAutomaticBackup() {
        return hasAutomaticBackup(activeSaveSlot);
    }

    /**
     * Exports the current primary save as a timestamped backup that is never
     * overwritten by later autosaves.
     */
    public boolean exportActiveSaveBackup() {
        return exportSaveSlotBackup(activeSaveSlot);
    }

    public boolean exportSaveSlotBackup(int slot) {
        if (!isValidSaveSlot(slot)) {
            System.out.println("Invalid save slot: " + slot + ".");
            return false;
        }

        File saveFile = getSaveSlotFile(slot);
        if (!saveFile.exists()) {
            System.out.println("No campaign save found in Save Slot " + slot + ".");
            return false;
        }

        CampaignSaveManager.Result result = CampaignSaveManager.exportTimestampedBackup(
                saveFile,
                getSaveBackupDirectory(),
                SAVE_FILE_PREFIX + slot + "_manual_backup"
        );
        System.out.println(result.getMessage());
        return result.isSuccess();
    }

    /**
     * Restores the rolling automatic backup for a slot. The current primary is
     * archived first as a timestamped failed-primary file.
     */
    public boolean restoreAutomaticBackup(int slot) {
        if (!isValidSaveSlot(slot)) {
            System.out.println("Invalid save slot: " + slot + ".");
            return false;
        }

        File backupFile = getAutomaticBackupFile(slot);
        if (!backupFile.exists()) {
            System.out.println("No automatic backup found for Save Slot " + slot + ".");
            return false;
        }

        CampaignSaveManager.Result result = CampaignSaveManager.restoreBackup(
                backupFile,
                getSaveSlotFile(slot),
                getSaveBackupDirectory(),
                SAVE_FILE_PREFIX + slot + "_failed_primary"
        );
        System.out.println(result.getMessage());
        return result.isSuccess();
    }

    public boolean restoreActiveAutomaticBackup() {
        return restoreAutomaticBackup(activeSaveSlot);
    }

    public boolean hasAnySaveSlot() {
        migrateLegacySingleSaveIfNeeded();
        for (int slot = 1; slot <= MAX_SAVE_SLOTS; slot++) {
            if (saveSlotExists(slot)) {
                return true;
            }
        }
        return false;
    }

    public int getDefaultContinueSlot() {
        migrateLegacySingleSaveIfNeeded();
        return preferredExistingSlot();
    }

    private int preferredExistingSlot() {
        int rememberedSlot = readActiveSaveSlot();
        if (saveSlotExists(rememberedSlot)) {
            return rememberedSlot;
        }
        for (int slot = 1; slot <= MAX_SAVE_SLOTS; slot++) {
            if (saveSlotExists(slot)) {
                return slot;
            }
        }
        return 1;
    }

    public boolean saveSlotExists(int slot) {
        if (!isValidSaveSlot(slot)) {
            return false;
        }
        return getSaveSlotFile(slot).exists();
    }

    public synchronized boolean deleteSaveSlot(int slot) {
        if (!isValidSaveSlot(slot)) return false;
        // Existing installations may have imported the single save before we recorded migrations.
        if (slot == 1 && new File(LEGACY_SAVE_FILE_PATH).isFile() && !markLegacyImportComplete()) {
            return false;
        }
        if (!CampaignSaveManager.deleteIfExists(getAutomaticBackupFile(slot))
                || !CampaignSaveManager.deleteIfExists(getSaveSlotFile(slot))) {
            System.out.println("Could not fully delete Save Slot " + slot + ".");
            return false;
        }
        if (activeSaveSlot == slot) {
            // A late save from the closing dashboard must never write the deleted campaign.
            player = null;
            discardPackReveal();
        }
        if (readActiveSaveSlot() == slot) {
            writeActiveSaveSlot(preferredExistingSlot());
        }
        return true;
    }


    /**
     * Renames the player/campaign name stored in a save slot without requiring
     * the user to load the slot first. If the renamed slot is currently active,
     * the in-memory CampaignPlayer name is updated too.
     */
    public boolean renameSaveSlot(int slot, String newPlayerName) {
        if (!isValidSaveSlot(slot)) {
            System.out.println("Invalid save slot: " + slot + ".");
            return false;
        }

        String cleanName = sanitizeSaveSlotName(newPlayerName);
        if (cleanName.length() == 0) {
            System.out.println("Campaign manager cannot be blank.");
            return false;
        }

        File saveFile = getSaveSlotFile(slot);
        if (!saveFile.exists()) {
            System.out.println("No campaign save found in Save Slot " + slot + ".");
            return false;
        }

        ArrayList<String> lines = new ArrayList<String>();
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader(saveFile));
            String line = reader.readLine();
            while (line != null) {
                lines.add(line);
                line = reader.readLine();
            }
        } catch (IOException e) {
            System.out.println("Could not read Save Slot " + slot + " for rename.");
            return false;
        } finally {
            try {
                if (reader != null) {
                    reader.close();
                }
            } catch (IOException e) {
                System.out.println("Could not close save file cleanly.");
            }
        }

        if (lines.isEmpty()) {
            System.out.println("Save Slot " + slot + " is empty or corrupt.");
            return false;
        }

        if (SAVE_VERSION_V1.equals(lines.get(0))) {
            if (lines.size() < 2) {
                System.out.println("Legacy Save Slot " + slot + " is missing a name line.");
                return false;
            }
            lines.set(1, cleanName);
        } else {
            boolean replacedName = false;
            for (int i = 1; i < lines.size(); i++) {
                String line = lines.get(i);
                int equalsIndex = line.indexOf('=');
                if (equalsIndex > 0) {
                    String key = line.substring(0, equalsIndex).trim();
                    if ("NAME".equalsIgnoreCase(key)) {
                        lines.set(i, "NAME=" + cleanName);
                        replacedName = true;
                        break;
                    }
                }
            }
            if (!replacedName) {
                lines.add(1, "NAME=" + cleanName);
            }
        }

        CampaignSaveManager.Result result = CampaignSaveManager.writeAtomically(
                saveFile,
                getAutomaticBackupFile(slot),
                writer -> {
                    for (String saveLine : lines) {
                        writer.write(saveLine == null ? "" : saveLine);
                        writer.newLine();
                    }
                }
        );

        if (!result.isSuccess()) {
            System.out.println("Could not rename Save Slot " + slot + ": "
                    + result.getMessage());
            return false;
        }

        if (slot == activeSaveSlot && player != null) {
            player.setName(cleanName);
        }
        System.out.println("Renamed Save Slot " + slot + " to " + cleanName + ".");
        return true;
    }

    /**
     * Copies one save slot into another. The UI is responsible for asking the
     * user to confirm before overwriting an occupied destination slot.
     */
    public boolean duplicateSaveSlot(int sourceSlot, int destinationSlot) {
        if (!isValidSaveSlot(sourceSlot) || !isValidSaveSlot(destinationSlot)) {
            System.out.println("Invalid save slot.");
            return false;
        }
        if (sourceSlot == destinationSlot) {
            System.out.println("Source and destination save slots must be different.");
            return false;
        }

        File sourceFile = getSaveSlotFile(sourceSlot);
        File destinationFile = getSaveSlotFile(destinationSlot);
        if (!sourceFile.exists()) {
            System.out.println("No campaign save found in Save Slot " + sourceSlot + ".");
            return false;
        }

        CampaignSaveManager.Result result = CampaignSaveManager.copyAtomically(
                sourceFile,
                destinationFile,
                getAutomaticBackupFile(destinationSlot)
        );
        if (!result.isSuccess()) {
            System.out.println("Could not duplicate Save Slot " + sourceSlot
                    + " into Save Slot " + destinationSlot + ": " + result.getMessage());
            return false;
        }

        System.out.println("Duplicated Save Slot " + sourceSlot + " into Save Slot "
                + destinationSlot + ".");
        return true;
    }

    private String sanitizeSaveSlotName(String name) {
        if (name == null) {
            return "";
        }
        return name.replace('\r', ' ').replace('\n', ' ').trim();
    }


    public List<SaveSlotSummary> getSaveSlotSummaries() {
        migrateLegacySingleSaveIfNeeded();
        ArrayList<SaveSlotSummary> summaries = new ArrayList<SaveSlotSummary>();
        for (int slot = 1; slot <= MAX_SAVE_SLOTS; slot++) {
            summaries.add(getSaveSlotSummary(slot));
        }
        return summaries;
    }

    public SaveSlotSummary getDefaultSaveSlotSummary() {
        return getSaveSlotSummary(getDefaultContinueSlot());
    }

    public SaveSlotSummary getSaveSlotSummary(int slot) {
        if (!isValidSaveSlot(slot)) {
            return SaveSlotSummary.empty(slot, getTotalPresidentCount());
        }

        File saveFile = getSaveSlotFile(slot);
        if (!saveFile.exists()) {
            return SaveSlotSummary.empty(slot, getTotalPresidentCount());
        }

        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader(saveFile));
            String version = reader.readLine();

            if (SAVE_VERSION_V1.equals(version)) {
                String savedName = reader.readLine();
                String savedPCText = reader.readLine();
                String cardCsvRow = reader.readLine();
                readLegacyObjectives(reader);
                int savedPC = safeParseNonNegativeInt(savedPCText, 0);
                int cardsOwned = countCardsInCsvRow(cardCsvRow);
                return new SaveSlotSummary(slot, true, cleanSaveField(savedName, "Player"),
                        savedPC, 0, 0, cardsOwned, getTotalPresidentCount(), false, "");
            }

            if (!isKeyValueSaveVersion(version)) {
                return SaveSlotSummary.corrupt(slot, getTotalPresidentCount());
            }

            Map<String, String> fields = new HashMap<String, String>();
            String line = reader.readLine();
            while (line != null) {
                if (line.startsWith(CampaignMatchHistory.PREFIX)) {
                    line = reader.readLine();
                    continue;
                }
                int equalsIndex = line.indexOf('=');
                if (equalsIndex > 0) {
                    String key = line.substring(0, equalsIndex).trim().toUpperCase();
                    String value = line.substring(equalsIndex + 1);
                    fields.put(key, value);
                }
                line = reader.readLine();
            }

            if (SAVE_VERSION.equals(version)) {
                CampaignPlayer.decodeCounts(getRequiredSaveField(fields, "DUPLICATE_COUNTS"));
                CampaignPlayer.decodeCounts(getRequiredSaveField(fields, "SET_COMPLETIONS"));
            }
            CampaignObjectiveProgress.fromSaveString(fields.get(CampaignObjectiveProgress.SAVE_FIELD));
            String name = cleanSaveField(fields.get("NAME"), "Player");
            int pc = safeParseNonNegativeInt(fields.get("PC"), 0);
            int wins = safeParseNonNegativeInt(fields.get("WINS"), 0);
            int losses = safeParseNonNegativeInt(fields.get("LOSSES"), 0);
            int cardsOwned = countCardsInCsvRow(fields.get("CARDS"));
            boolean pending = parseSaveBoolean(fields.get("PENDING_PLAYABLE_MATCH"));
            String pendingTitle = pending
                    ? cleanSaveField(fields.get("PENDING_MATCH_TITLE"), "Playable Campaign Match")
                    : "";

            return new SaveSlotSummary(slot, true, name, pc, wins, losses, cardsOwned,
                    getTotalPresidentCount(), pending, pendingTitle);
        } catch (Exception e) {
            return SaveSlotSummary.corrupt(slot, getTotalPresidentCount());
        } finally {
            try {
                if (reader != null) {
                    reader.close();
                }
            } catch (IOException e) {
                // Ignore summary preview close failures.
            }
        }
    }

    private int countCardsInCsvRow(String cardCsvRow) {
        if (cardCsvRow == null || cardCsvRow.trim().isEmpty()) {
            return 0;
        }
        int count = 0;
        String[] parts = cardCsvRow.split(",");
        for (String part : parts) {
            if (part != null && !part.trim().isEmpty()) {
                count++;
            }
        }
        return count;
    }

    private static boolean isKeyValueSaveVersion(String version) {
        return SAVE_VERSION.equals(version) || SAVE_VERSION_V6.equals(version)
                || SAVE_VERSION_V5.equals(version) || SAVE_VERSION_V4.equals(version)
                || SAVE_VERSION_V3.equals(version) || SAVE_VERSION_V2.equals(version);
    }

    static boolean acceptsObjectiveSaveVersion(String version) {
        return SAVE_VERSION_V1.equals(version) || isKeyValueSaveVersion(version);
    }

    static CampaignObjectiveSession openClassicObjectives() {
        int preferred = readActiveSaveSlot(1);
        if (getSaveSlotFile(preferred).isFile()) {
            return new CampaignObjectiveSession(getSaveSlotFile(preferred), getAutomaticBackupFile(preferred));
        }
        for (int slot = 1; slot <= MAX_SAVE_SLOTS; slot++) {
            if (getSaveSlotFile(slot).isFile()) {
                return new CampaignObjectiveSession(getSaveSlotFile(slot), getAutomaticBackupFile(slot));
            }
        }
        File legacy = new File(LEGACY_SAVE_FILE_PATH);
        if (!LEGACY_IMPORT_MARKER.exists() && legacy.isFile()) return new CampaignObjectiveSession(legacy, getAutomaticBackupFile(1));
        return new CampaignObjectiveSession(null, null);
    }

    private int safeParseNonNegativeInt(String text, int defaultValue) {
        if (text == null) {
            return defaultValue;
        }
        try {
            int value = Integer.parseInt(text.trim());
            return value < 0 ? defaultValue : value;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static boolean isValidSaveSlot(int slot) {
        return slot >= 1 && slot <= MAX_SAVE_SLOTS;
    }

    private static File getSaveSlotFile(int slot) {
        int cleanSlot = isValidSaveSlot(slot) ? slot : 1;
        return new File(SAVE_DIRECTORY_PATH + File.separator + SAVE_FILE_PREFIX
                + cleanSlot + SAVE_FILE_SUFFIX);
    }

    private static File getSaveDirectory() {
        return new File(SAVE_DIRECTORY_PATH);
    }

    private static File getSaveBackupDirectory() {
        return new File(SAVE_BACKUP_DIRECTORY_PATH);
    }

    private static File getAutomaticBackupFile(int slot) {
        int cleanSlot = isValidSaveSlot(slot) ? slot : 1;
        return new File(
                getSaveBackupDirectory(),
                SAVE_FILE_PREFIX + cleanSlot + AUTO_BACKUP_FILE_SUFFIX
        );
    }

    private void ensureSaveDirectoryExists() {
        File saveDirectory = getSaveDirectory();
        if (!saveDirectory.exists()) {
            saveDirectory.mkdirs();
        }
    }

    private int readActiveSaveSlot() {
        return readActiveSaveSlot(activeSaveSlot);
    }

    private static int readActiveSaveSlot(int fallback) {
        File activeSlotFile = new File(ACTIVE_SLOT_FILE_PATH);
        if (!activeSlotFile.exists()) {
            return fallback;
        }

        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader(activeSlotFile));
            String line = reader.readLine();
            int slot = Integer.parseInt(line == null ? "1" : line.trim());
            return isValidSaveSlot(slot) ? slot : fallback;
        } catch (Exception e) {
            return fallback;
        } finally {
            try {
                if (reader != null) {
                    reader.close();
                }
            } catch (IOException e) {
                // Ignore active-slot preview close failures.
            }
        }
    }

    private void writeActiveSaveSlot(int slot) {
        if (!isValidSaveSlot(slot)) {
            return;
        }

        ensureSaveDirectoryExists();
        CampaignSaveManager.Result result = CampaignSaveManager.writeAtomically(
                new File(ACTIVE_SLOT_FILE_PATH),
                null,
                writer -> {
                    writer.write(String.valueOf(slot));
                    writer.newLine();
                }
        );
        if (!result.isSuccess()) {
            System.out.println("Could not remember active save slot: " + result.getMessage());
        }
    }

    private boolean markLegacyImportComplete() {
        if (LEGACY_IMPORT_MARKER.isFile()) return true;
        ensureSaveDirectoryExists();
        try {
            return LEGACY_IMPORT_MARKER.createNewFile() || LEGACY_IMPORT_MARKER.isFile();
        } catch (IOException e) {
            System.out.println("Could not record the legacy campaign migration: " + e.getMessage());
            return false;
        }
    }

    /**
     * One-time v8.0 convenience migration: if the pre-v8 single save exists and
     * slot 1 is empty, copy it into slot 1. The old file is left in place as a
     * backup instead of being deleted.
     */
    public boolean migrateLegacySingleSaveIfNeeded() {
        File legacySave = new File(LEGACY_SAVE_FILE_PATH);
        File slotOne = getSaveSlotFile(1);
        if (!legacySave.isFile() || slotOne.exists() || LEGACY_IMPORT_MARKER.exists()) {
            return false;
        }

        ensureSaveDirectoryExists();
        CampaignSaveManager.Result result = CampaignSaveManager.copyAtomically(
                legacySave,
                slotOne,
                null
        );
        if (!result.isSuccess()) {
            System.out.println("Could not migrate legacy campaign save into Save Slot 1: "
                    + result.getMessage());
            return false;
        }

        markLegacyImportComplete();
        activeSaveSlot = 1;
        writeActiveSaveSlot(1);
        System.out.println("Migrated legacy campaign save into Save Slot 1.");
        return true;
    }

    public static class SaveSlotSummary {
        private int slotNumber;
        private boolean exists;
        private boolean corrupt;
        private String playerName;
        private int pc;
        private int wins;
        private int losses;
        private int cardsOwned;
        private int totalCards;
        private boolean pendingPlayableMatch;
        private String pendingMatchTitle;

        private SaveSlotSummary(
                int slotNumber, boolean exists, String playerName, int pc,
                int wins, int losses, int cardsOwned, int totalCards,
                boolean pendingPlayableMatch, String pendingMatchTitle
        ) {
            this.slotNumber = slotNumber;
            this.exists = exists;
            this.corrupt = false;
            this.playerName = playerName == null || playerName.trim().isEmpty()
                    ? "Player"
                    : playerName.trim();
            this.pc = Math.max(0, pc);
            this.wins = Math.max(0, wins);
            this.losses = Math.max(0, losses);
            this.cardsOwned = Math.max(0, cardsOwned);
            this.totalCards = Math.max(0, totalCards);
            this.pendingPlayableMatch = pendingPlayableMatch;
            this.pendingMatchTitle = pendingMatchTitle == null ? "" : pendingMatchTitle.trim();
        }

        private static SaveSlotSummary empty(int slotNumber, int totalCards) {
            return new SaveSlotSummary(slotNumber, false, "", 0, 0, 0, 0, totalCards, false, "");
        }

        private static SaveSlotSummary corrupt(int slotNumber, int totalCards) {
            SaveSlotSummary summary = new SaveSlotSummary(slotNumber, true, "Corrupt Save", 0, 0, 0, 0,
                    totalCards, false, "");
            summary.corrupt = true;
            return summary;
        }

        public int getSlotNumber() {
            return slotNumber;
        }

        public boolean exists() {
            return exists;
        }

        public boolean isCorrupt() {
            return corrupt;
        }

        public String getPlayerName() {
            return playerName;
        }

        public int getPC() {
            return pc;
        }

        public int getWins() {
            return wins;
        }

        public int getLosses() {
            return losses;
        }

        public int getCardsOwned() {
            return cardsOwned;
        }

        public int getTotalCards() {
            return totalCards;
        }

        public boolean hasPendingPlayableMatch() {
            return pendingPlayableMatch;
        }

        public String getPendingMatchTitle() {
            return pendingMatchTitle;
        }

        public String getRecordSummary() {
            int total = wins + losses;
            if (total <= 0) {
                return "0-0";
            }
            double pct = wins * 100.0 / total;
            return wins + "-" + losses + " (" + String.format("%.1f", pct) + "%)";
        }

        public String getCollectionSummary() {
            if (totalCards <= 0) {
                return cardsOwned + " cards";
            }
            double pct = cardsOwned * 100.0 / totalCards;
            return cardsOwned + "/" + totalCards + " (" + String.format("%.1f", pct) + "%)";
        }

        public String getOneLineSummary() {
            return getOneLineSummary(playerName, pendingMatchTitle, CampaignMode.formatPC(pc));
        }

        String getOneLineSummary(String manager, String pendingTitle, String balance) {
            if (!exists) {
                return "Slot " + slotNumber + ": Empty";
            }
            if (corrupt) {
                return "Slot " + slotNumber + ": Corrupt save";
            }
            String summary = "Slot " + slotNumber + ": " + manager
                    + " | " + getRecordSummary()
                    + " | " + getCollectionSummary()
                    + " | " + balance;
            if (pendingPlayableMatch) {
                summary += " | Pending: " + (pendingTitle.isEmpty()
                        ? "Playable Match"
                        : pendingTitle);
            }
            return summary;
        }

        public String getDetailedSummary() {
            return getDetailedSummary(playerName, pendingMatchTitle, CampaignMode.formatPC(pc));
        }

        String getDetailedSummary(String manager, String pendingTitle, String balance) {
            if (!exists) {
                return "Slot " + slotNumber + "\nEmpty Save Slot";
            }
            if (corrupt) {
                return "Slot " + slotNumber + "\nCorrupt save file";
            }
            return "Slot " + slotNumber
                    + "\nCampaign Manager: " + manager
                    + "\nRecord: " + getRecordSummary()
                    + "\nCollection: " + getCollectionSummary()
                    + "\nPolitical Capital: " + balance
                    + (pendingPlayableMatch
                            ? "\nPending match: " + (pendingTitle.isEmpty()
                                    ? "Playable Match"
                                    : pendingTitle)
                            : "");
        }
    }

    /**
     * Starts a brand-new campaign with the original starter-pack flow.
     */
    public boolean startNewCampaign() {
        return startNewCampaign(activeSaveSlot);
    }

    public boolean startNewCampaign(int targetSlot) {
        return startNewCampaign(targetSlot, false);
    }

    synchronized boolean startNewCampaign(int targetSlot, boolean guided) {
        if (!isValidSaveSlot(targetSlot)) {
            return false;
        }
        boolean firstCampaign = !hasAnySaveSlot();
        CampaignObjectiveProgress earlyProgress = null;
        if (firstCampaign) {
            try {
                earlyProgress = CampaignObjectiveSession.readFirstCampaignProgress();
            } catch (IOException | IllegalArgumentException e) {
                System.out.println("Could not read objectives earned before this campaign: " + e.getMessage());
                return false;
            }
        }
        beginPackReveal();
        CampaignPlayer originalPlayer = player;
        long originalAnchor = playTimeSessionAnchorMillis;
        CampaignMatchConfig originalPending = pendingPlayableMatchConfig;
        long originalPendingStarted = pendingPlayableMatchStartedAtMillis;
        TournamentRun originalRun = tournamentRun;
        CampaignTournamentFinish originalReview = tournamentReview;
        String playerName = player == null ? "Player" : player.getName();
        player = new CampaignPlayer(playerName, 0);
        if (earlyProgress != null) player.getObjectiveProgress().restore(earlyProgress);
        tournamentRun = null;
        tournamentReview = null;
        clearPendingPlayableMatchInMemory();
        restartPlayTimeSessionClock();
        StarterIntroduction previousIntro = starterIntroduction;
        boolean opened = openStarterPacks();
        starterIntroduction = opened && guided ? new StarterIntroduction(openedPacks, 0) : null;
        if (opened && earlyProgress != null) creditPlaceholderRewards();
        if (opened && saveCampaignToSlot(targetSlot, false)) {
            if (firstCampaign) CampaignObjectiveSession.finishFirstCampaignTransfer();
            unsettledResult = null;
            return true;
        }
        starterIntroduction = previousIntro;
        player = originalPlayer;
        playTimeSessionAnchorMillis = originalAnchor;
        pendingPlayableMatchConfig = originalPending;
        pendingPlayableMatchStartedAtMillis = originalPendingStarted;
        tournamentRun = originalRun;
        tournamentReview = originalReview;
        discardPackReveal();
        System.out.println("The new campaign could not be saved. The previous campaign is available.");
        return false;
    }

    private boolean openStarterPacks() {
        System.out.println("Welcome to Election Game Campaign Mode! It seems like you have not yet started with this account.");
        System.out.println("Let's setup your deck with the first opening packs and " + formatPC(STARTING_POLITICAL_CAPITAL) + "!");
        System.out.println();

        player.addPC(STARTING_POLITICAL_CAPITAL);
        System.out.println("You received " + formatPC(STARTING_POLITICAL_CAPITAL) + ".");
        printStatus();
        System.out.println();

        System.out.println("For your first pack, you'll get one 5.0+ rated card. Opening now!");
        if (!openStarterPack("Starter Elite Pack", starterElitePack)) {
            return false;
        }

        System.out.println("Hopefully that card can lead you to glory!");
        System.out.println("Next, let's get 3 mid-tier cards to round out your deck!");
        if (!openStarterPack("Starter Mid Pack", starterMidPack)) {
            return false;
        }

        System.out.println("You're beginning to build out a squad! Here's the last starter pack to fill out your deck:");
        if (!openStarterPack("Starter Pack", starterPack)) {
            return false;
        }

        System.out.println("Nice! Here's your full beginner deck:");
        player.printCollection();
        printStatus();
        return true;
    }

    private boolean openStarterPack(String name, CampaignPack pack) {
        return openPackInternal(name, pack, false, DUPLICATE_SALE_PERCENT, true, false,
                CampaignCardRecord.Source.STARTER_DECK);
    }

    public List<CampaignSet> getSets() {
        return sets;
    }

    /** Closing a reveal keeps the copies and expires their source-specific sale prices. */
    public synchronized void beginPackReveal() {
        quicksellOffers.clear();
        openedPacks.clear();
        packRevealId++;
        nextOfferId = 1;
    }

    public void discardPackReveal() {
        beginPackReveal();
    }

    public synchronized void discardPackReveal(long revealId) {
        if (revealId == packRevealId) {
            discardPackReveal();
        }
    }

    public synchronized long getPackRevealId() {
        return packRevealId;
    }

    /** One actual opening, in pull order, including any duplicate copies. */
    static final class OpenedPack {
        final String name;
        final CampaignCardRecord.Source source;
        final List<President> cards;

        final List<Boolean> duplicates;

        OpenedPack(String name, CampaignCardRecord.Source source, List<President> cards,
                List<Boolean> duplicates) {
            this.name = name;
            this.source = source;
            this.cards = Collections.unmodifiableList(new ArrayList<>(cards));
            this.duplicates = Collections.unmodifiableList(new ArrayList<>(duplicates));
        }
    }

    synchronized List<OpenedPack> getOpenedPacks() {
        return Collections.unmodifiableList(new ArrayList<>(openedPacks));
    }

    public static final class QuicksellOffer {
        private final int id;
        private final President president;
        private final int valuePC;
        private final String packName;

        private QuicksellOffer(int id, President president, int valuePC, String packName) {
            this.id = id;
            this.president = president;
            this.valuePC = valuePC;
            this.packName = packName;
        }

        public int getId() { return id; }
        public President getPresident() { return president; }
        public int getValuePC() { return valuePC; }
        public String getPackName() { return packName; }
    }

    public List<QuicksellOffer> getPendingQuicksellOffers() {
        return new ArrayList<QuicksellOffer>(quicksellOffers);
    }

    public int getPendingQuicksellCount() {
        return quicksellOffers.size();
    }

    public int getPendingQuicksellPC() {
        return getPendingQuicksellPC(packRevealId);
    }

    public int getPendingQuicksellPC(long revealId) {
        if (revealId != packRevealId) {
            return 0;
        }
        int total = 0;
        for (QuicksellOffer offer : quicksellOffers) {
            total += offer.getValuePC();
        }
        return total;
    }

    public boolean quicksellPendingDuplicates(long revealId) {
        List<Integer> all = new ArrayList<Integer>();
        for (QuicksellOffer offer : quicksellOffers) {
            all.add(offer.getId());
        }
        return quicksellPendingDuplicates(revealId, all);
    }

    /** Consume only the selected copies offered by this reveal. Expired or reused IDs fail. */
    public boolean quicksellPendingDuplicates(long revealId, List<Integer> selectedIds) {
        if (revealId != packRevealId || selectedIds == null || selectedIds.isEmpty()) {
            return false;
        }
        HashSet<Integer> ids = new HashSet<Integer>(selectedIds);
        if (ids.size() != selectedIds.size()) {
            return false;
        }
        List<QuicksellOffer> sold = new ArrayList<QuicksellOffer>();
        Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
        long total = 0L;
        for (QuicksellOffer offer : quicksellOffers) {
            if (ids.contains(offer.getId())) {
                String name = offer.getPresident().getName();
                counts.put(name, counts.getOrDefault(name, 0) + 1);
                total += offer.getValuePC();
                sold.add(offer);
            }
        }
        if (sold.size() != ids.size() || total + player.getPC() > Integer.MAX_VALUE) {
            return false;
        }
        CampaignPlayer.InventorySnapshot before = player.snapshotInventory();
        if (!player.removeDuplicates(counts)) {
            return false;
        }
        player.addPC((int) total);
        if (!autosaveCampaign()) {
            player.restoreInventory(before);
            return false;
        }
        quicksellOffers.removeAll(sold);
        return true;
    }

    /** The cost, reward, bonus and completion are committed to the same save. */
    public synchronized boolean redeemSet(CampaignSet set, List<President> selection) {
        if (set == null || !sets.contains(set)) {
            System.out.println("That Set is unavailable.");
            return false;
        }
        String problem = set.getUnmetRequirement(player, selection);
        if (problem != null) {
            System.out.println(problem);
            return false;
        }
        if ((long) player.getPC() + set.getRewardPC() > Integer.MAX_VALUE) {
            System.out.println("This reward would exceed the Political Capital limit.");
            return false;
        }
        CampaignPlayer.InventorySnapshot before = player.snapshotInventory();
        if (!set.isAdministration()) {
            Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
            for (President card : selection) {
                String name = CampaignCardRecord.normalizeCardName(card.getName());
                counts.put(name, counts.getOrDefault(name, 0) + 1);
            }
            if (!player.removeDuplicates(counts)) {
                System.out.println("The selected duplicates are no longer available.");
                return false;
            }
        }
        beginPackReveal();
        if (player.recordSetCompletion(set.getId()) && openPackInternal(
                set.getRewardPackName(), set.buildRewardPack(), false,
                CampaignEconomy.SET_DUPLICATE_SALE_PERCENT, false, false,
                CampaignCardRecord.Source.SET_REWARD)) {
            player.addPC(set.getRewardPC());
            if (autosaveCampaign()) {
                if (set.getRewardPC() > 0) {
                    System.out.println("Set bonus: " + formatPC(set.getRewardPC()) + ".");
                }
                return true;
            }
        }
        player.restoreInventory(before);
        discardPackReveal();
        System.out.println("Set redemption cancelled. Your cards and Political Capital were restored.");
        return false;
    }

    /**
     * Buys/opens a pack. This handles both paid packs and free packs.
     *
     * If pack.getCost() is 0, this functions exactly like a normal free reward
     * pack because player.spendPC(0) succeeds and subtracts nothing.
     */
    public boolean buyPack(String packName, CampaignPack pack) {
        return buyPack(packName, pack, inferCardSource(packName, pack));
    }

    public synchronized boolean buyPack(
            String packName, CampaignPack pack, CampaignCardRecord.Source acquisitionSource
    ) {
        beginPackReveal();
        return openPackInternal(
                packName, pack, true, DUPLICATE_SALE_PERCENT, true, true,
                acquisitionSource
        );
    }

    /**
     * Opens a pack using custom duplicate handling.
     *
     * Every extra copy enters inventory. Its source-specific quicksell offer
     * lasts only through this reveal. A caller awarding several packs owns
     * the enclosing save and can show their offers together.
     */
    private boolean openPackInternal(
            String packName, CampaignPack pack, boolean chargeCost,
            double duplicateSalePercent, boolean printStatusAfter,
            boolean autosaveAfter, CampaignCardRecord.Source acquisitionSource
    ) {
        if (pack == null) {
            System.out.println("That pack does not exist.");
            return false;
        }

        List<President> pulls = acquisitionSource == CampaignCardRecord.Source.STARTER_DECK && !chargeCost
                ? pack.pullNewFor(player) : pack.pull();
        if (pulls.isEmpty()) {
            System.out.println("No eligible cards were found for " + packName + ".");
            return false;
        }
        CampaignPlayer.InventorySnapshot before = autosaveAfter ? player.snapshotInventory() : null;
        if (chargeCost && !player.spendPC(pack.getCost())) {
            System.out.println("Not enough Political Capital for " + packName + ".");
            System.out.println("  Cost: " + formatPC(pack.getCost()));
            System.out.println("  Current balance: " + formatPC(player.getPC()));
            return false;
        }

        System.out.println();
        System.out.println("Opened " + packName + "!");

        int newCards = 0;
        int duplicates = 0;
        long acquiredAtCampaignMillis = getTotalPlayTimeMillis();
        long acquiredAtEpochMillis = System.currentTimeMillis();
        CampaignCardRecord.Source cleanSource = acquisitionSource == null
                ? CampaignCardRecord.Source.UNKNOWN
                : acquisitionSource;

        List<Boolean> duplicatePulls = new ArrayList<>(pulls.size());
        for (President president : pulls) {
            boolean added = player.addPresident(
                    president,
                    cleanSource,
                    acquiredAtCampaignMillis,
                    acquiredAtEpochMillis
            );
            duplicatePulls.add(!added);
            if (added) {
                newCards++;
                System.out.println("  New card: " + president.toString() + " "
                        + String.format("%.2f", president.getAv()));
            } else {
                if (!player.addDuplicate(president)) {
                    if (before != null) {
                        player.restoreInventory(before);
                    }
                    discardPackReveal();
                    System.out.println("Could not store another copy of " + president.getName() + ".");
                    return false;
                }
                duplicates++;
                int duplicateValue = CampaignEconomy.getDuplicateSaleValue(president, duplicateSalePercent);
                quicksellOffers.add(new QuicksellOffer(nextOfferId++, president, duplicateValue, packName));
                System.out.println("  Duplicate: " + president.getName() + " stored (+1).");
            }
        }

        System.out.println("  Summary: " + newCards + " new, " + duplicates
                + (duplicates == 1 ? " duplicate stored." : " duplicates stored."));
        if (printStatusAfter) {
            printStatus();
        }
        System.out.println();
        if (autosaveAfter && !autosaveCampaign()) {
            player.restoreInventory(before);
            discardPackReveal();
            System.out.println("Pack cancelled because the campaign could not be saved.");
            return false;
        }
        openedPacks.add(new OpenedPack(packName, cleanSource, pulls, duplicatePulls));
        return true;
    }

    /**
     * Keeps the long-standing two-argument buyPack API compatible while giving
     * every normal/starter pack a stable acquisition source. Dynamic targeted
     * and reward packs pass their source explicitly.
     */
    private CampaignCardRecord.Source inferCardSource(
            String packName, CampaignPack pack
    ) {
        if (pack == starterElitePack || pack == starterMidPack || pack == starterPack) {
            return CampaignCardRecord.Source.STARTER_DECK;
        }
        if (pack == campaignTrailPack) {
            return CampaignCardRecord.Source.CAMPAIGN_TRAIL_PACK;
        }
        if (pack == fillerPack) {
            return CampaignCardRecord.Source.FILLER_PACK;
        }
        if (pack == starPack) {
            return CampaignCardRecord.Source.STAR_PACK;
        }
        if (pack == standardPack) {
            return CampaignCardRecord.Source.STANDARD_PACK;
        }
        if (pack == elitePack) {
            return CampaignCardRecord.Source.ELITE_PACK;
        }

        String cleanName = packName == null ? "" : packName.trim().toLowerCase();
        if (cleanName.startsWith("starter")) {
            return CampaignCardRecord.Source.STARTER_DECK;
        }
        if ("campaign trail pack".equals(cleanName)) {
            return CampaignCardRecord.Source.CAMPAIGN_TRAIL_PACK;
        }
        if ("filler pack".equals(cleanName)) {
            return CampaignCardRecord.Source.FILLER_PACK;
        }
        if ("star pack".equals(cleanName)) {
            return CampaignCardRecord.Source.STAR_PACK;
        }
        if ("standard pack".equals(cleanName)) {
            return CampaignCardRecord.Source.STANDARD_PACK;
        }
        if ("elite pack".equals(cleanName)) {
            return CampaignCardRecord.Source.ELITE_PACK;
        }
        return CampaignCardRecord.Source.UNKNOWN;
    }

    /*** V9.0 ERA ROTATION / TOURNAMENT PROGRESSION METHODS ***/

    public static int getActiveTournamentEraCount() {
        return ACTIVE_TOURNAMENT_ERA_COUNT;
    }

    public static int getActiveTournamentTagCount() {
        return ACTIVE_TOURNAMENT_TAG_COUNT;
    }

    public static long getTournamentRotationMillis() {
        return TOURNAMENT_ROTATION_MILLIS;
    }

    private long getCurrentTournamentRotationSerial() {
        /*
         * v9.1: Align tournament rotation to the player's local clock instead of
         * raw UTC/epoch three-hour blocks. This makes visible rotations happen at
         * clean local times: 12, 3, 6, and 9.
         *
         * The slot count still advances eight times per day. With ten eras, that
         * means the era/time pairing drifts across the week instead of one era
         * being trapped in the same inconvenient time window every day.
         *
         * v12.7: Tag tournaments use the same slot serial as a deterministic
         * shuffle seed. That gives the player three random-looking active tags
         * that stay stable until the next rotation instead of changing every
         * time the menu refreshes.
         */
        Calendar now = Calendar.getInstance();
        int hourBlock = now.get(Calendar.HOUR_OF_DAY) / 3;
        long daySerial = ((long) now.get(Calendar.YEAR) * 366L) + now.get(Calendar.DAY_OF_YEAR);
        return (daySerial * 8L) + hourBlock;
    }

    public int getCurrentTournamentRotationIndex() {
        if (eraTournaments == null || eraTournaments.isEmpty()) {
            return 0;
        }
        return (int) (getCurrentTournamentRotationSerial() % eraTournaments.size());
    }

    public List<CampaignTournament> getActiveEraTournaments() {
        ArrayList<CampaignTournament> active = new ArrayList<CampaignTournament>();
        if (eraTournaments == null || eraTournaments.isEmpty()) {
            return active;
        }

        int startIndex = getCurrentTournamentRotationIndex();
        int count = Math.min(ACTIVE_TOURNAMENT_ERA_COUNT, eraTournaments.size());
        for (int i = 0; i < count; i++) {
            active.add(eraTournaments.get((startIndex + i) % eraTournaments.size()));
        }
        return active;
    }

    public List<CampaignTournament> getActiveTagTournaments() {
        ArrayList<CampaignTournament> active = new ArrayList<CampaignTournament>();
        if (tagTournaments == null || tagTournaments.isEmpty()) {
            return active;
        }

        ArrayList<CampaignTournament> shuffled = new ArrayList<CampaignTournament>(tagTournaments);
        long seed = (getCurrentTournamentRotationSerial() * 1000003L) + 1207L;
        Collections.shuffle(shuffled, new Random(seed));

        int count = Math.min(ACTIVE_TOURNAMENT_TAG_COUNT, shuffled.size());
        for (int i = 0; i < count; i++) {
            active.add(shuffled.get(i));
        }
        return active;
    }

    public List<CampaignTournament> getActiveCampaignTournaments() {
        ArrayList<CampaignTournament> active = new ArrayList<CampaignTournament>();
        active.addAll(getActiveEraTournaments());
        active.addAll(getActiveTagTournaments());
        return active;
    }

    public boolean isTournamentActive(CampaignTournament tournament) {
        if (tournament == null) {
            return false;
        }
        for (CampaignTournament activeTournament : getActiveCampaignTournaments()) {
            if (tournament.equals(activeTournament)) {
                return true;
            }
        }
        return false;
    }

    public boolean canStartTournament(CampaignTournament tournament) {
        return isTournamentActive(tournament) && canEnterTournament(tournament);
    }

    public long getMillisUntilNextTournamentRotation() {
        Calendar now = Calendar.getInstance();
        Calendar nextRotation = (Calendar) now.clone();

        int currentHour = now.get(Calendar.HOUR_OF_DAY);
        int nextRotationHour = ((currentHour / 3) + 1) * 3;

        nextRotation.set(Calendar.MINUTE, 0);
        nextRotation.set(Calendar.SECOND, 0);
        nextRotation.set(Calendar.MILLISECOND, 0);

        if (nextRotationHour >= 24) {
            nextRotation.add(Calendar.DAY_OF_YEAR, 1);
            nextRotation.set(Calendar.HOUR_OF_DAY, 0);
        } else {
            nextRotation.set(Calendar.HOUR_OF_DAY, nextRotationHour);
        }

        long remaining = nextRotation.getTimeInMillis() - now.getTimeInMillis();
        return remaining <= 0L ? TOURNAMENT_ROTATION_MILLIS : remaining;
    }

    public boolean isTournamentRotationClose() {
        return getMillisUntilNextTournamentRotation() <= TOURNAMENT_ROTATION_WARNING_MILLIS;
    }

    public String getTournamentRotationCountdownText() {
        long remainingMillis = getMillisUntilNextTournamentRotation();
        long totalMinutes = Math.max(1L, (remainingMillis + 59999L) / 60000L);
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;

        if (hours <= 0L) {
            return totalMinutes + " min";
        }
        if (minutes <= 0L) {
            return hours + (hours == 1L ? " hr" : " hrs");
        }
        return hours + (hours == 1L ? " hr, " : " hrs, ")
                + minutes + (minutes == 1L ? " min" : " min");
    }

    public String getActiveEraNamesText() {
        return getTournamentNamesText(getActiveEraTournaments());
    }

    public String getActiveTagNamesText() {
        return getTournamentNamesText(getActiveTagTournaments());
    }

    public String getActiveTournamentNamesText() {
        return getTournamentNamesText(getActiveCampaignTournaments());
    }

    private String getTournamentNamesText(List<CampaignTournament> tournaments) {
        StringBuilder builder = new StringBuilder();
        if (tournaments == null || tournaments.isEmpty()) {
            return "None";
        }
        for (int i = 0; i < tournaments.size(); i++) {
            if (i > 0) {
                builder.append(", ");
            }
            CampaignTournament tournament = tournaments.get(i);
            builder.append(tournament == null ? "Unknown" : tournament.getScopeName());
        }
        return builder.toString();
    }

    public String getTournamentAvailabilityText(CampaignTournament tournament) {
        if (tournament == null) {
            return "Unavailable";
        }
        if (isTournamentActive(tournament)) {
            return "Active now";
        }
        return "Rotated out";
    }

    public void recordTournamentAttemptStarted(CampaignTournament tournament) {
        beginTournamentRun(tournament);
    }

    public CampaignTournamentRecord getTournamentRecord(CampaignTournament tournament) {
        if (player == null || tournament == null) {
            return new CampaignTournamentRecord(tournament == null ? "" : tournament.getId());
        }
        return player.getTournamentRecord(tournament.getId());
    }

    public int getCompletedTournamentEraCount() {
        if (player == null || eraTournaments == null) {
            return 0;
        }
        int completed = 0;
        for (CampaignTournament tournament : eraTournaments) {
            if (tournament != null && player.hasTournamentTitle(tournament.getId())) {
                completed++;
            }
        }
        return completed;
    }

    public int getCompletedTournamentCount() {
        if (player == null) {
            return 0;
        }
        int completed = 0;
        for (CampaignTournament tournament : getAllTournaments()) {
            if (tournament != null && player.hasTournamentTitle(tournament.getId())) {
                completed++;
            }
        }
        return completed;
    }

    public int getCompletedTournamentTagCount() {
        if (player == null || tagTournaments == null) {
            return 0;
        }
        int completed = 0;
        for (CampaignTournament tournament : tagTournaments) {
            if (tournament != null && player.hasTournamentTitle(tournament.getId())) {
                completed++;
            }
        }
        return completed;
    }

    public int getTotalTournamentTitles() {
        return player == null ? 0 : player.getTotalTournamentTitles();
    }

    public int getTotalTournamentAttempts() {
        return player == null ? 0 : player.getTotalTournamentAttempts();
    }

    public int getFirstTournamentTitleBonusPC() {
        return FIRST_TOURNAMENT_TITLE_BONUS_PC;
    }

    public int getTournamentRoundSouvenirCardCount(int roundNumber) {
        return CampaignEconomy.getTournamentRoundSouvenirCardCount(roundNumber);
    }

    public int getFirstTournamentTitleChampionCardCount() {
        return FIRST_TOURNAMENT_TITLE_CHAMPION_CARDS;
    }

    /*** TOURNAMENT METHODS ***/

    public List<CampaignTournament> getEraTournaments() {
        return new ArrayList<CampaignTournament>(eraTournaments);
    }

    public List<CampaignTournament> getTagTournaments() {
        return new ArrayList<CampaignTournament>(tagTournaments);
    }

    public List<CampaignTournament> getAllTournaments() {
        ArrayList<CampaignTournament> tournaments = new ArrayList<CampaignTournament>();
        if (eraTournaments != null) {
            tournaments.addAll(eraTournaments);
        }
        if (tagTournaments != null) {
            tournaments.addAll(tagTournaments);
        }
        return tournaments;
    }

    public CampaignTournament getTournamentById(String tournamentId) {
        if (tournamentId == null) {
            return null;
        }

        for (CampaignTournament tournament : getAllTournaments()) {
            if (tournament != null && tournamentId.equalsIgnoreCase(tournament.getId())) {
                return tournament;
            }
        }
        return null;
    }

    public int getEraProspectPackCost() {
        return ERA_PROSPECT_PACK_COST;
    }

    public String getEraProspectPackName(CampaignTournament tournament) {
        if (tournament == null) {
            return "Era Prospect Pack";
        }
        return tournament.getScopeName() + " Prospect Pack";
    }

    public CampaignPack getEraProspectPack(CampaignTournament tournament) {
        if (tournament == null || tournament.isTagTournament()) {
            return null;
        }
        return new CampaignPack(
                ERA_PROSPECT_PACK_CARD_COUNT,
                ERA_PROSPECT_PACK_COST,
                ERA_PROSPECT_PACK_MIN_RATING,
                ERA_PROSPECT_PACK_MAX_RATING,
                getPresidentsForTournament(tournament),
                null
        );
    }

    public boolean buyEraProspectPack(CampaignTournament tournament) {
        if (tournament == null || tournament.isTagTournament()) {
            System.out.println("That tournament scope does not exist.");
            return false;
        }
        return buyPack(
                getEraProspectPackName(tournament),
                getEraProspectPack(tournament),
                CampaignCardRecord.Source.ERA_PROSPECT_PACK
        );
    }

    public int getTagProspectPackCost() {
        return TAG_PROSPECT_PACK_COST;
    }

    public int getTagProspectPackCost(CampaignTournament tournament) {
        return CampaignEconomy.getTagProspectPackCost(tournament);
    }

    public String getTagProspectPackName(CampaignTournament tournament) {
        if (tournament == null) {
            return "Tag Prospect Pack";
        }
        return tournament.getScopeName() + " Prospect Pack";
    }

    public boolean isTagProspectPackAvailable(CampaignTournament tournament) {
        return tournament != null && tournament.isTagTournament()
                && CampaignEconomy.isProspectPackScopeAvailable(tournament);
    }

    public CampaignPack getTagProspectPack(CampaignTournament tournament) {
        if (!isTagProspectPackAvailable(tournament)) {
            return null;
        }
        return new CampaignPack(
                TAG_PROSPECT_PACK_CARD_COUNT,
                getTagProspectPackCost(tournament),
                TAG_PROSPECT_PACK_MIN_RATING,
                TAG_PROSPECT_PACK_MAX_RATING,
                getPresidentsForTournament(tournament),
                null
        );
    }

    public boolean buyTagProspectPack(CampaignTournament tournament) {
        if (!isTagProspectPackAvailable(tournament)) {
            System.out.println("That tag does not have a Prospect Pack in the store.");
            return false;
        }
        return buyPack(
                getTagProspectPackName(tournament),
                getTagProspectPack(tournament),
                CampaignCardRecord.Source.TAG_PROSPECT_PACK
        );
    }

    public int getStateCampaignTrailPackCost() {
        return STATE_TRAIL_PACK_COST;
    }

    public String getStateCampaignTrailPackName(String state) {
        String cleanState = cleanPackFilterText(state);
        if (cleanState.isEmpty()) {
            return "State Campaign Trail Pack";
        }
        return cleanState + " Campaign Trail Pack";
    }

    public CampaignPack getStateCampaignTrailPack(String state) {
        String cleanState = cleanPackFilterText(state);
        if (cleanState.isEmpty()) {
            return null;
        }
        return new CampaignPack(
                STATE_TRAIL_PACK_CARD_COUNT,
                STATE_TRAIL_PACK_COST,
                STATE_TRAIL_PACK_MIN_RATING,
                STATE_TRAIL_PACK_MAX_RATING,
                getPresidentsForState(cleanState),
                null
        );
    }

    public boolean buyStateCampaignTrailPack(String state) {
        CampaignPack pack = getStateCampaignTrailPack(state);
        if (pack == null) {
            System.out.println("That state pack does not exist.");
            return false;
        }
        return buyPack(
                getStateCampaignTrailPackName(state),
                pack,
                CampaignCardRecord.Source.STATE_CAMPAIGN_TRAIL_PACK
        );
    }

    public int getIdeologyStarPackCost() {
        return IDEOLOGY_STAR_PACK_COST;
    }

    public String getIdeologyStarPackName(String ideology) {
        String cleanIdeology = cleanPackFilterText(ideology);
        if (cleanIdeology.isEmpty()) {
            return "Ideology Star Pack";
        }
        return cleanIdeology + " Star Pack";
    }

    public CampaignPack getIdeologyStarPack(String ideology) {
        String cleanIdeology = cleanPackFilterText(ideology);
        if (cleanIdeology.isEmpty()) {
            return null;
        }
        return new CampaignPack(
                IDEOLOGY_STAR_PACK_CARD_COUNT,
                IDEOLOGY_STAR_PACK_COST,
                IDEOLOGY_STAR_PACK_MIN_RATING,
                IDEOLOGY_STAR_PACK_MAX_RATING,
                getPresidentsForIdeology(cleanIdeology),
                null
        );
    }

    public boolean buyIdeologyStarPack(String ideology) {
        CampaignPack pack = getIdeologyStarPack(ideology);
        if (pack == null) {
            System.out.println("That ideology pack does not exist.");
            return false;
        }
        return buyPack(
                getIdeologyStarPackName(ideology),
                pack,
                CampaignCardRecord.Source.IDEOLOGY_STAR_PACK
        );
    }

    private void indexPackCard(Map<String, List<President>> pools, String scope, President card) {
        String label = cleanPackFilterText(scope);
        if (!label.isEmpty()) {
            pools.computeIfAbsent(label, key -> new ArrayList<>()).add(card);
        }
    }

    public List<String> getAvailableStatePackStates() {
        return new ArrayList<>(statePackPools.keySet());
    }

    public List<String> getAvailableIdeologyPackIdeologies() {
        return new ArrayList<>(ideologyPackPools.keySet());
    }

    public List<President> getPresidentsForState(String state) {
        return new ArrayList<>(statePackPools.getOrDefault(cleanPackFilterText(state), Collections.emptyList()));
    }

    public List<President> getPresidentsForIdeology(String ideology) {
        return new ArrayList<>(ideologyPackPools.getOrDefault(cleanPackFilterText(ideology), Collections.emptyList()));
    }

    private String cleanPackFilterText(String value) {
        return value == null ? "" : value.trim();
    }

    public List<President> getPresidentsForTournament(CampaignTournament tournament) {
        return getPresidentsForTournament(tournament, Double.NEGATIVE_INFINITY);
    }

    public List<President> getPresidentsForTournament(
            CampaignTournament tournament, double minimumRating
    ) {
        ArrayList<President> eligiblePresidents = new ArrayList<President>();
        if (tournament == null || allPresidents == null) {
            return eligiblePresidents;
        }

        for (President president : allPresidents) {
            if (president != null
                    && tournament.matchesPresident(president)
                    && president.getAv() >= minimumRating) {
                eligiblePresidents.add(president);
            }
        }
        Collections.sort(eligiblePresidents, presidentAverageComparator());
        return eligiblePresidents;
    }

    static final class TournamentCpuPool {
        final String difficulty;
        final double minimum;
        final List<President> cards;
        final boolean allRatings;

        TournamentCpuPool(String difficulty, double minimum, List<President> cards, boolean allRatings) {
            this.difficulty = difficulty;
            this.minimum = minimum;
            this.cards = cards;
            this.allRatings = allRatings;
        }

        String opponentLabel() {
            String ratings = allRatings ? "All ratings" : String.format(Locale.US, "%.1f+ cards", minimum);
            return difficulty + " CPU · " + ratings;
        }
    }

    TournamentCpuPool getTournamentCpuPool(CampaignTournament tournament, int roundNumber) {
        int round = Math.max(1, Math.min(roundNumber, 3));
        double minimum = CampaignEconomy.getTournamentRoundCpuMinimumRating(round);
        List<President> cards = getPresidentsForTournament(tournament, minimum);
        boolean allRatings = cards.size() < CampaignTournament.REQUIRED_TOURNAMENT_CARDS;
        if (allRatings) cards = getPresidentsForTournament(tournament);
        return new TournamentCpuPool(CampaignEconomy.getTournamentRoundDifficulty(round), minimum, cards, allRatings);
    }

    public List<President> getCpuPresidentsForTournamentRound(CampaignTournament tournament, int roundNumber) {
        return getTournamentCpuPool(tournament, roundNumber).cards;
    }

    public String getTournamentCpuDeckDescription(CampaignTournament tournament, int roundNumber) {
        TournamentCpuPool pool = getTournamentCpuPool(tournament, roundNumber);
        String scope = tournament == null ? "era" : tournament.getScopeName();
        if (pool.allRatings) {
            return String.format(Locale.US, "full %s CPU pool (%d cards; fewer than %d rated %.1f+)",
                    scope, pool.cards.size(), CampaignTournament.REQUIRED_TOURNAMENT_CARDS, pool.minimum);
        }
        return String.format(Locale.US, "%.1f+ %s CPU pool (%d cards)", pool.minimum, scope, pool.cards.size());
    }

    public List<President> getOwnedPresidentsForTournament(CampaignTournament tournament) {
        ArrayList<President> ownedPresidents = new ArrayList<President>();
        if (tournament == null || player == null) {
            return ownedPresidents;
        }

        for (President president : player.getPresidentCollection()) {
            if (tournament.matchesPresident(president)) {
                ownedPresidents.add(president);
            }
        }
        Collections.sort(ownedPresidents, presidentAverageComparator());
        return ownedPresidents;
    }

    public int getOwnedCountForTournament(CampaignTournament tournament) {
        return tournament == null || player == null ? 0 : player.countOwnedForTournament(tournament);
    }

    public boolean canEnterTournament(CampaignTournament tournament) {
        return getOwnedCountForTournament(tournament) >= CampaignTournament.REQUIRED_TOURNAMENT_CARDS;
    }

    public List<President> getTournamentActiveDeck(CampaignTournament tournament) {
        List<President> ownedPresidents = getOwnedPresidentsForTournament(tournament);
        int deckSize = Math.min(CampaignTournament.REQUIRED_TOURNAMENT_CARDS, ownedPresidents.size());
        return new ArrayList<President>(ownedPresidents.subList(0, deckSize));
    }

    public double getTournamentDeckStrength(CampaignTournament tournament) {
        return calculateDeckStrength(getTournamentActiveDeck(tournament));
    }

    public String getTournamentEligibilityText(CampaignTournament tournament) {
        if (tournament == null) {
            return "Tournament not found.";
        }

        int owned = getOwnedCountForTournament(tournament);
        int required = CampaignTournament.REQUIRED_TOURNAMENT_CARDS;
        if (owned >= required) {
            return "Ready: " + owned + "/" + required + " " + tournament.getScopeName()
                    + " cards owned | Deck Strength: "
                    + String.format("%.2f", getTournamentDeckStrength(tournament));
        }
        return "Locked: " + owned + "/" + required + " " + tournament.getScopeName()
                + " cards owned | Need " + (required - owned) + " more.";
    }

    /**
     * Plays one round of a tournament through the v06 config/result bridge.
     *
     * The first round locks the best ten cards. Subsequent rounds use the same
     * saved editions even when a reward has improved the player's collection.
     */
    public boolean playTournamentRound(CampaignTournament tournament, int roundNumber) {
        return playTournamentRound(tournament, roundNumber, null);
    }

    public synchronized boolean playTournamentRound(
            CampaignTournament tournament, int roundNumber, List<President> tournamentDeck
    ) {
        if (!canStartTournamentRound(tournament, roundNumber)) {
            return false;
        }

        List<President> usableTournamentDeck = tournamentRun == null ? getTournamentActiveDeck(tournament) : tournamentRun.deck;
        if (tournamentDeck != null && !sameTournamentDeck(usableTournamentDeck, tournamentDeck)) {
            System.out.println("This round must use the locked tournament deck.");
            return false;
        }
        List<President> cpuTournamentPool = getCpuPresidentsForTournamentRound(tournament, roundNumber);

        System.out.println();
        System.out.println(tournament.getTournamentName() + " | Round " + roundNumber);
        System.out.println("Scope: " + tournament.getScopeName());
        System.out.println("Eligibility: " + getTournamentEligibilityText(tournament));

        if (usableTournamentDeck.size() < CampaignTournament.REQUIRED_TOURNAMENT_CARDS) {
            System.out.println("You need at least " + CampaignTournament.REQUIRED_TOURNAMENT_CARDS
                    + " cards from the " + tournament.getScopeName() + " to enter.");
            return false;
        }

        if (cpuTournamentPool.size() < CampaignMatchConfig.DEFAULT_STARTING_HAND_SIZE) {
            System.out.println("Not enough eligible CPU cards exist for this tournament yet.");
            System.out.println("Eligible CPU cards found: " + cpuTournamentPool.size());
            return false;
        }

        if (!beginTournamentRun(tournament)) {
            return false;
        }
        String difficulty = tournament.getRoundDifficulty(roundNumber);
        System.out.println("Round " + roundNumber + " opponent: " + difficulty
                + " AI using " + getTournamentCpuDeckDescription(tournament, roundNumber) + ".");
        System.out.println("Tournament Deck Strength: "
                + String.format("%.2f", calculateDeckStrength(usableTournamentDeck)));

        CampaignMatchConfig config = buildTournamentRoundConfig(
                tournament,
                roundNumber,
                usableTournamentDeck,
                false
        );
        CampaignMatchResult result = simulateCampaignMatchConfig(config);
        return applyTournamentRoundResult(tournament, roundNumber, result);
    }

    /**
     * Plays a full v5-style tournament in console/sim mode.
     *
     * The GUI uses playTournamentRound(...) directly so it can show a dashboard
     * between rounds. This console helper now uses the same round-by-round bridge
     * path, which keeps tournament rewards consistent with future playable mode.
     */
    public void playTournament(CampaignTournament tournament) {
        if (tournament == null) {
            System.out.println("That tournament does not exist.");
            return;
        }

        if (!canStartTournamentRound(tournament, getNextTournamentRound())) {
            return;
        }
        List<President> tournamentDeck = tournamentRun == null ? getTournamentActiveDeck(tournament) : tournamentRun.deck;

        System.out.println();
        System.out.println("Entering " + tournament.getTournamentName());
        System.out.println("Scope: " + tournament.getScopeName());
        if (!tournament.getDescription().isEmpty()) {
            System.out.println(tournament.getDescription());
        }
        System.out.println("Eligibility: " + getTournamentEligibilityText(tournament));

        if (tournamentDeck.size() < CampaignTournament.REQUIRED_TOURNAMENT_CARDS) {
            System.out.println("You need at least " + CampaignTournament.REQUIRED_TOURNAMENT_CARDS
                    + " cards from the " + tournament.getScopeName() + " to enter.");
            return;
        }

        System.out.println("Tournament Deck:");
        for (President president : tournamentDeck) {
            System.out.println("  - " + president.toString() + " "
                    + String.format("%.2f", president.getAv()));
        }
        System.out.println("Tournament Deck Strength: "
                + String.format("%.2f", calculateDeckStrength(tournamentDeck)));

        int firstRound = getNextTournamentRound();
        int roundsWon = firstRound - 1;
        for (int round = firstRound; round <= 3; round++) {
            boolean wonRound = playTournamentRound(tournament, round, tournamentDeck);
            if (!wonRound) {
                break;
            }
            roundsWon++;
        }

        System.out.println();
        System.out.println(tournament.getTournamentName() + " Result: " + roundsWon + "/3 rounds won.");
        System.out.println("Campaign record: " + player.getRecordSummary());
        printStatus();
    }

    private String formatTournamentReward(int pcReward, int cardCount, String packName) {
        String cardReward = formatCardRewardCount(cardCount, packName);
        if (pcReward > 0 && !cardReward.isEmpty()) {
            return formatPC(pcReward) + " + " + cardReward;
        }
        if (pcReward > 0) {
            return formatPC(pcReward);
        }
        if (!cardReward.isEmpty()) {
            return cardReward;
        }
        return "No reward";
    }

    private String formatCardRewardCount(int cardCount, String packName) {
        if (cardCount <= 0) {
            return "";
        }
        if (cardCount == 1) {
            return packName;
        }
        return cardCount + " " + packName + " cards";
    }

    private boolean awardTournamentSouvenirPack(CampaignTournament tournament, int cardCount) {
        if (cardCount <= 0) {
            return true;
        }
        CampaignPack pack = new CampaignPack(
                cardCount,
                0,
                CampaignTournament.SOUVENIR_MIN_RATING,
                CampaignTournament.SOUVENIR_MAX_RATING,
                getPresidentsForTournament(tournament),
                null
        );
        if (!pack.hasEligibleCards()) {
            System.out.println("No eligible cards in " + tournament.getSouvenirPackName() + ".");
            return true;
        }
        return openPackInternal(
                formatCardRewardCount(cardCount, tournament.getSouvenirPackName()),
                pack,
                false,
                CampaignTournament.TOURNAMENT_DUPLICATE_SALE_PERCENT,
                false,
                false,
                CampaignCardRecord.Source.TOURNAMENT_SOUVENIR
        );
    }

    int getAvailableChampionCardCount(CampaignTournament tournament) {
        int count = getFirstTournamentTitleChampionCardCount();
        return Math.min(count, tournamentChampionPack(tournament, count).eligibleCards().size());
    }

    private CampaignPack tournamentChampionPack(CampaignTournament tournament, int cardCount) {
        return new CampaignPack(
                cardCount,
                0,
                CampaignTournament.CHAMPION_MIN_RATING,
                CampaignTournament.CHAMPION_MAX_RATING,
                getPresidentsForTournament(tournament),
                null
        );
    }

    private boolean awardTournamentChampionPack(CampaignTournament tournament, int cardCount) {
        if (cardCount <= 0) {
            return true;
        }
        CampaignPack pack = tournamentChampionPack(tournament, cardCount);
        if (!pack.hasEligibleCards()) {
            System.out.println("No eligible cards in " + tournament.getChampionPackName() + ".");
            return true;
        }
        return openPackInternal(
                formatCardRewardCount(cardCount, tournament.getChampionPackName()),
                pack,
                false,
                CampaignTournament.TOURNAMENT_DUPLICATE_SALE_PERCENT,
                false,
                false,
                CampaignCardRecord.Source.TOURNAMENT_CHAMPION
        );
    }

    /**
     * Simulates one full best-of-five ElectionGame match.
     *
     * Backward-compatible default: play a Medium match.
     */
    public void playSimulatedMatch() {
        playSimulatedMatch("Medium");
    }

    /**
     * Simulates one full best-of-five ElectionGame match at the chosen campaign
     * difficulty.
     *
     * Player side: Medium AI using the campaign player's active deck.
     * CPU side:
     *   Easy   = Easy AI + full card pool
     *   Medium = Medium AI + 3.0+ card pool
     *   Hard   = Hard AI + 5.0+ card pool
     */
    public void playSimulatedMatch(String matchDifficulty) {
        String difficulty = normalizeMatchDifficulty(matchDifficulty);

        if (player.getActiveDeckSize() < player.getActiveDeckMaxSize()) {
            System.out.println("Your Active Deck is not ready yet.");
            System.out.println("  Current Active Deck: " + player.getActiveDeckSize()
                    + "/" + player.getActiveDeckMaxSize() + " cards");
            System.out.println("  Open more packs until you have a full Active Deck.");
            return;
        }

        CampaignMatchConfig config = buildQuickMatchConfig(difficulty, false);
        CampaignMatchResult result = simulateCampaignMatchConfig(config);
        applyQuickMatchResult(difficulty, result);
    }

    /**
     * Runs the actual ElectionGame model with AI-vs-AI decisions.
     *
     * Backward-compatible helper retained for older console/debug callers. New
     * v06 code should prefer simulateCampaignMatchConfig(...).
     */
    private MatchResult simulateAIMatch(String difficulty) {
        CampaignMatchConfig config = buildQuickMatchConfig(difficulty, false);
        CampaignMatchResult result = simulateCampaignMatchConfig(config);
        return new MatchResult(
                result.didPlayerWin(),
                result.getPlayerRoundsWon(),
                result.getCpuRoundsWon(),
                result.getObjectiveMatch()
        );
    }

    /**
     * Shared AI-vs-AI runner for configs. This mirrors the future playable path:
     * exact President decks come from CampaignMatchConfig, then ElectionGame does
     * the normal best-of-five match work.
     */
    private MatchResult simulateAIMatch(
            CampaignMatchConfig config, String playerDeckDescription,
            String cpuDeckDescription, double displayedDeckStrength
    ) {
        String difficulty = normalizeMatchDifficulty(config.getDifficulty());

        ElectionGame match = new ElectionGame();
        match.resetForCampaignMatch(config);
        match.setAIDifficulty(difficulty);

        AI playerAI = (AI) match.getPlayer1();
        AI cpuAI = (AI) match.getPlayer2();
        playerAI.setDifficulty(PLAYER_SIM_AI_DIFFICULTY);
        cpuAI.setDifficulty(getCpuAIDifficulty(config, difficulty));

        Deck playerPresidentDeck = match.getPlayer1PresidentDeck();
        Deck cpuPresidentDeck = match.getPlayer2PresidentDeck();
        Deck policyDeck = match.getPol();

        System.out.println();
        System.out.println("Simulating " + config.getMatchTitle());
        System.out.println("  " + playerDeckDescription);
        System.out.println("  " + cpuDeckDescription);
        System.out.println("Deck Strength: " + String.format("%.2f", displayedDeckStrength));

        int roundNumber = 1;
        int playerRoundsWon = 0;
        int cpuRoundsWon = 0;

        while (match.checkWinner() == 0) {
            President playerCard = playerAI.play(playerPresidentDeck, match.getElection());
            President cpuCard = cpuAI.play(cpuPresidentDeck, match.getElection());

            ArrayList<Policy> playerPolicies = playerAI.playPolicies(playerCard, policyDeck);
            ArrayList<Policy> cpuPolicies = cpuAI.playPolicies(cpuCard, policyDeck);

            int playerRoundScore = match.getElection().getScore(
                    playerCard, playerPolicies.get(0), playerPolicies.get(1)
            );
            int cpuRoundScore = match.getElection().getScore(
                    cpuCard, cpuPolicies.get(0), cpuPolicies.get(1)
            );

            match.playRound(playerCard, playerPolicies, cpuCard, cpuPolicies);

            boolean playerWonRound = match.getLastWinner();
            if (playerWonRound) {
                playerRoundsWon++;
            } else {
                cpuRoundsWon++;
            }

            System.out.println("  Round " + roundNumber + ": "
                    + (playerWonRound ? "W" : "L")
                    + " | " + playerCard.toString() + " (" + playerRoundScore + ")"
                    + " vs " + cpuCard.toString() + " (" + cpuRoundScore + ")");

            if (match.checkWinner() == 0) {
                match.finishRound();
            }
            roundNumber++;
        }

        return new MatchResult(match.checkWinner() == 1, playerRoundsWon, cpuRoundsWon, match.snapshotObjectives());
    }

    private String normalizeMatchDifficulty(String matchDifficulty) {
        if (matchDifficulty == null) {
            return "Medium";
        }

        String trimmed = matchDifficulty.trim();
        if (trimmed.equalsIgnoreCase("Easy")) {
            return "Easy";
        } else if (trimmed.equalsIgnoreCase("Hard")) {
            return "Hard";
        } else {
            return "Medium";
        }
    }

    private double getCpuAIDifficulty(String difficulty) {
        if ("Easy".equals(difficulty)) {
            return EASY_CPU_AI_DIFFICULTY;
        } else if ("Hard".equals(difficulty)) {
            return HARD_CPU_AI_DIFFICULTY;
        } else {
            return MEDIUM_CPU_AI_DIFFICULTY;
        }
    }

    private double getCpuAIDifficulty(CampaignMatchConfig config, String difficulty) {
        if (config != null && config.isLeagueMatch()) {
            CampaignLeagueDivision division = getLeagueDivisionById(config.getLeagueDivisionId());
            if (division != null) {
                return division.getCpuAiDifficulty();
            }
        }
        return getCpuAIDifficulty(difficulty);
    }

    private double getCpuMinRating(String difficulty) {
        if ("Easy".equals(difficulty)) {
            return EASY_CPU_MIN_RATING;
        } else if ("Hard".equals(difficulty)) {
            return HARD_CPU_MIN_RATING;
        } else {
            return MEDIUM_CPU_MIN_RATING;
        }
    }

    private String getCpuDeckDescription(String difficulty) {
        if ("Easy".equals(difficulty)) {
            return "full CPU card pool";
        } else if ("Hard".equals(difficulty)) {
            return "5.0+ rated CPU card pool";
        } else {
            return "3.0+ rated CPU card pool";
        }
    }

    private Deck buildPresidentDeck(List<President> presidents) {

        Deck deck = new Deck();
        deck.fillPres(presidents);
        deck.shuffle();
        return deck;
    }

    private Deck buildPolicyDeck() {
        Deck deck = new Deck();
        deck.fillPol(CardData.getPolicies());
        deck.shuffle();
        return deck;
    }

    private Comparator<President> presidentAverageComparator() {
        return new Comparator<President>() {
            @Override
            public int compare(President p1, President p2) {
                if (p1 == null && p2 == null) {
                    return 0;
                }
                if (p1 == null) {
                    return 1;
                }
                if (p2 == null) {
                    return -1;
                }

                int averageCompare = Double.compare(p2.getAv(), p1.getAv());
                if (averageCompare != 0) {
                    return averageCompare;
                }

                int valueCompare = Double.compare(p2.getValue(), p1.getValue());
                if (valueCompare != 0) {
                    return valueCompare;
                }

                return p1.getName().compareToIgnoreCase(p2.getName());
            }
        };
    }

    /**
     * Tournament deck strength mirrors the flatter v4 active-deck philosophy:
     * stars still matter, but full 10-card depth matters more.
     */
    private double calculateDeckStrength(List<President> presidents) {
        if (presidents == null || presidents.isEmpty()) {
            return 0.0;
        }

        List<President> sorted = new ArrayList<President>(presidents);
        Collections.sort(sorted, presidentAverageComparator());

        double topFiveAverage = averagePresidentRating(sorted, Math.min(5, sorted.size()));
        double fullDeckAverage = averagePresidentRating(sorted, sorted.size());
        return (0.30 * topFiveAverage) + (0.70 * fullDeckAverage);
    }

    private double averagePresidentRating(List<President> presidents, int count) {
        if (presidents == null || presidents.isEmpty() || count <= 0) {
            return 0.0;
        }

        int usableCount = Math.min(count, presidents.size());
        double total = 0.0;
        for (int i = 0; i < usableCount; i++) {
            total += presidents.get(i).getAv();
        }
        return total / usableCount;
    }

    private static class MatchResult {
        private boolean playerWon;
        private int playerRoundsWon;
        private int cpuRoundsWon;

        private final ObjectiveMatch objectives;

        private MatchResult(boolean playerWon, int playerRoundsWon, int cpuRoundsWon, ObjectiveMatch objectives) {
            this.objectives = objectives;
            this.playerWon = playerWon;
            this.playerRoundsWon = playerRoundsWon;
            this.cpuRoundsWon = cpuRoundsWon;
        }
    }

    /**
     * Saves the current campaign to a simple text file.
     *
     * Current format:
     *   line 1 = save version
     *   later lines = KEY=value pairs
     *   CARDS is one CSV row of owned President names
     */
    public boolean saveCampaign() {
        return saveCampaign(true);
    }

    public boolean saveCampaignToSlot(int slot) {
        int previous = activeSaveSlot;
        boolean saved = saveCampaignToSlot(slot, true);
        if (saved && previous != slot) {
            discardPackReveal();
        }
        return saved;
    }

    private List<CampaignObjective> creditPlaceholderRewards() {
        List<CampaignObjective> credited = new ArrayList<>();
        for (CampaignObjective objective : CampaignObjective.values()) {
            if (player.getObjectiveProgress().hasPlaceholderClaim(objective) && creditObjectiveReward(objective)) {
                credited.add(objective);
            }
        }
        return credited;
    }

    private boolean creditObjectiveReward(CampaignObjective objective) {
        if ((long) player.getPC() + objective.getRewardPC() > Integer.MAX_VALUE
                || !player.getObjectiveProgress().markRewardClaimed(objective)) return false;
        player.addPC(objective.getRewardPC());
        return true;
    }

    public synchronized boolean collectObjectiveReward(CampaignObjective objective) {
        if (player == null || objective == null) return false;
        CampaignObjectiveProgress progress = player.getObjectiveProgress();
        boolean placeholder = progress.hasPlaceholderClaim(objective);
        int balance = player.getPC();
        if (!creditObjectiveReward(objective)) return false;
        if (autosaveCampaign()) return true;

        player.setPC(balance);
        progress.undoRewardClaim(objective, placeholder);
        return false;
    }

    private boolean autosaveCampaign() {
        return saveCampaign(false);
    }

    private boolean saveCampaign(boolean printMessage) {
        return saveCampaignToSlot(activeSaveSlot, printMessage);
    }

    private synchronized boolean saveCampaignToSlot(int slot, boolean printMessage) {
        if (player == null) return false;
        if (!isValidSaveSlot(slot)) {
            System.out.println("Invalid save slot: " + slot + ".");
            return false;
        }

        flushPlayTimeToPlayer();
        ensureSaveDirectoryExists();

        File saveFile = getSaveSlotFile(slot);
        boolean previousSaveExisted = saveFile.exists();
        CampaignMilestones milestones = new CampaignMilestones(player, sets);

        CampaignSaveManager.Result result = CampaignSaveManager.writeAtomically(
                saveFile,
                getAutomaticBackupFile(slot),
                writer -> {
                    writer.write(SAVE_VERSION);
                    writer.newLine();
                    writer.write("NAME=" + player.getName());
                    writer.newLine();
                    writer.write("PC=" + player.getPC());
                    writer.newLine();
                    writer.write("WINS=" + player.getWins());
                    writer.newLine();
                    writer.write("LOSSES=" + player.getLosses());
                    writer.newLine();
                    writer.write("CARDS=");
                    writeCardCsvRow(writer, player.getPresidentCollection());
                    writer.newLine();
                    writer.write("CARD_RECORDS=" + player.getCardRecordsSaveString());
                    writer.newLine();
                    writer.write("DUPLICATE_COUNTS=" + player.getDuplicateCountsSaveString());
                    writer.newLine();
                    writer.write("SET_COMPLETIONS=" + player.getSetCompletionsSaveString());
                    writer.newLine();
                    writer.write(CampaignObjectiveProgress.SAVE_FIELD + "=" + milestones.forSave().toSaveString());
                    writer.newLine();
                    if (starterIntroduction != null) {
                        writer.write("STARTER_INTRO=" + starterIntroduction.encode());
                        writer.newLine();
                    }
                    writer.write("ACTIVE_DECK_MODE=" + player.getActiveDeckMode());
                    writer.newLine();
                    writer.write("ACTIVE_DECK=" + player.getCustomActiveDeckCsv());
                    writer.newLine();
                    writer.write("PLAY_TIME_MILLIS=" + player.getTotalPlayTimeMillis());
                    writer.newLine();
                    writer.write("TOURNAMENT_RECORDS=" + player.getTournamentRecordsSaveString());
                    writer.newLine();
                    writeTournamentRunFields(writer);
                    writer.write("LEAGUE_ACTIVE_SEASON=" + player.getActiveLeagueSeasonSaveString());
                    writer.newLine();
                    writer.write("LEAGUE_RECORDS=" + player.getLeagueRecordsSaveString());
                    writer.newLine();
                    writePendingPlayableMatchFields(writer);
                    player.matchHistory.write(writer);
                }
        );

        if (!result.isSuccess()) {
            System.out.println("Could not save campaign to Save Slot " + slot
                    + " (" + saveFile.getPath() + "): " + result.getMessage());
            return false;
        }
        milestones.commit();
        announceSavedAchievements();
        activeSaveSlot = slot;
        writeActiveSaveSlot(slot);

        if (printMessage) {
            System.out.println("Campaign saved safely to Save Slot " + slot + " ("
                    + saveFile.getPath() + ").");
            if (previousSaveExisted) {
                System.out.println("Previous version preserved as automatic backup at "
                        + getAutomaticBackupFile(slot).getPath() + ".");
            }
        }
        return true;
    }

    private void writeCardCsvRow(BufferedWriter writer, List<President> cards) throws IOException {
        if (cards == null) {
            return;
        }

        boolean firstCard = true;
        for (President president : cards) {
            if (president == null) {
                continue;
            }
            if (!firstCard) {
                writer.write(",");
            }
            writer.write(president.getName());
            firstCard = false;
        }
    }

    private void writeTournamentRunFields(BufferedWriter writer) throws IOException {
        if (tournamentReview != null) {
            writer.write("TOURNAMENT_REVIEW_ID=" + tournamentReview.getTournament().getId());
            writer.newLine();
            writer.write("TOURNAMENT_REVIEW=" + tournamentReview.toSaveString());
            writer.newLine();
        }
        if (tournamentRun != null) {
            writer.write("TOURNAMENT_RUN_ID=" + tournamentRun.tournament.getId());
            writer.newLine();
            writer.write("TOURNAMENT_RUN_ROUND=" + tournamentRun.round);
            writer.newLine();
            writer.write("TOURNAMENT_RUN_SWEEP=" + tournamentRun.sweepStillPossible);
            writer.newLine();
            writer.write("TOURNAMENT_RUN_DECK=");
            writeCardCsvRow(writer, tournamentRun.deck);
            writer.newLine();
        }
    }

    private CampaignTournamentFinish loadTournamentReview(Map<String, String> fields) {
        String data = fields.get("TOURNAMENT_REVIEW");
        CampaignTournament event = getTournamentById(fields.get("TOURNAMENT_REVIEW_ID"));
        if (data != null && event != null) {
            try {
                CampaignTournamentFinish review = CampaignTournamentFinish.fromSaveString(
                        event, data, player::findOwnedPresident);
                if (tournamentRun == null ? review.isFinished()
                        : tournamentRun.tournament.equals(event) && !review.isFinished()
                        && review.getScores().size() == tournamentRun.round - 1) {
                    return review;
                }
            } catch (IllegalArgumentException e) {
                System.out.println("Tournament review could not be read: " + e.getMessage());
            }
        }
        return tournamentRun == null ? null
                : CampaignTournamentFinish.start(tournamentRun.tournament, tournamentRun.round);
    }

    private TournamentRun loadTournamentRun(Map<String, String> fields) {
        if (!fields.containsKey("TOURNAMENT_RUN_ID") && !fields.containsKey("TOURNAMENT_RUN_ROUND")
                && !fields.containsKey("TOURNAMENT_RUN_DECK")) {
            return null;
        }
        CampaignTournament tournament = getTournamentById(cleanSaveField(fields.get("TOURNAMENT_RUN_ID"), ""));
        int round = parseOptionalPositiveInt(fields.get("TOURNAMENT_RUN_ROUND"), 0);
        String csv = cleanSaveField(fields.get("TOURNAMENT_RUN_DECK"), "");
        List<President> deck = loadOwnedCardsFromCsvRow(player, csv);
        if (tournament != null && round >= 1 && round <= 3 && deck.size() == tournament.getRequiredCards()
                && csv.split(",", -1).length == deck.size()) {
            for (President card : deck) {
                if (!tournament.matchesPresident(card)) {
                    System.out.println("Saved tournament run ignored: locked deck contains an ineligible card.");
                    return null;
                }
            }
            // A saved first-round bracket has no prior results. Older mid-run saves have no round scores.
            boolean sweep = round == 1 || parseSaveBoolean(fields.get("TOURNAMENT_RUN_SWEEP"));
            return new TournamentRun(tournament, deck, round, sweep);
        }
        System.out.println("Saved tournament run could not be restored: its event, round or locked deck is invalid.");
        return null;
    }

    private void writePendingPlayableMatchFields(BufferedWriter writer) throws IOException {
        if (pendingPlayableMatchConfig == null) {
            writer.write("PENDING_PLAYABLE_MATCH=false");
            writer.newLine();
            return;
        }

        writer.write("PENDING_PLAYABLE_MATCH=true");
        writer.newLine();
        writer.write("PENDING_MATCH_ID=" + pendingPlayableMatchConfig.getMatchId());
        writer.newLine();
        writer.write("PENDING_MATCH_TITLE=" + pendingPlayableMatchConfig.getMatchTitle());
        writer.newLine();
        writer.write("PENDING_MATCH_TYPE=" + pendingPlayableMatchConfig.getMatchType());
        writer.newLine();
        writer.write("PENDING_DIFFICULTY=" + pendingPlayableMatchConfig.getDifficulty());
        writer.newLine();
        writer.write("PENDING_TOURNAMENT_ID=" + pendingPlayableMatchConfig.getTournamentId());
        writer.newLine();
        writer.write("PENDING_TOURNAMENT_NAME=" + pendingPlayableMatchConfig.getTournamentName());
        writer.newLine();
        writer.write("PENDING_TOURNAMENT_ROUND=" + pendingPlayableMatchConfig.getTournamentRound());
        writer.newLine();
        writer.write("PENDING_LEAGUE_DIVISION_ID=" + pendingPlayableMatchConfig.getLeagueDivisionId());
        writer.newLine();
        writer.write("PENDING_LEAGUE_DIVISION_NAME=" + pendingPlayableMatchConfig.getLeagueDivisionName());
        writer.newLine();
        writer.write("PENDING_LEAGUE_GAME_NUMBER=" + pendingPlayableMatchConfig.getLeagueGameNumber());
        writer.newLine();
        writer.write("PENDING_STARTED_AT=" + pendingPlayableMatchStartedAtMillis);
        writer.newLine();
    }

    /**
     * Loads campaign progress from the save file, if one exists.
     */
    public boolean loadCampaign() {
        return loadCampaignFromSlot(activeSaveSlot);
    }

    public synchronized boolean loadCampaignFromSlot(int slot) {
        migrateLegacySingleSaveIfNeeded();

        if (!isValidSaveSlot(slot)) {
            System.out.println("Invalid save slot: " + slot + ".");
            return false;
        }

        File saveFile = getSaveSlotFile(slot);
        if (!saveFile.exists()) {
            System.out.println("No campaign save found in Save Slot " + slot + ".");
            return false;
        }

        int previousSlot = activeSaveSlot;
        CampaignPlayer previousPlayer = player;
        StarterIntroduction previousIntro = starterIntroduction;
        TournamentRun previousRun = tournamentRun;
        CampaignTournamentFinish previousReview = tournamentReview;
        CampaignMatchConfig previousPending = pendingPlayableMatchConfig;
        long previousStarted = pendingPlayableMatchStartedAtMillis;
        long previousAnchor = playTimeSessionAnchorMillis;
        boolean loaded = false;
        activeSaveSlot = slot;
        try {
            // A recovered forfeit replaces the primary file. Release the Windows file handle first.
            String contents = new String(Files.readAllBytes(saveFile.toPath()), Charset.defaultCharset());
            BufferedReader reader = new BufferedReader(new StringReader(contents));
            String version = reader.readLine();

            if (isKeyValueSaveVersion(version)) {
                loaded = loadCurrentSaveFormat(reader, SAVE_VERSION.equals(version));
            } else if (SAVE_VERSION_V1.equals(version)) {
                loaded = loadLegacyV1SaveFormat(reader);
            } else {
                System.out.println("Save file version was not recognized.");
                printAutomaticBackupHint(slot);
                return false;
            }
            if (loaded) {
                new CampaignMilestones(player, sets).commit();
                int balanceBeforeCredit = player.getPC();
                List<CampaignObjective> credited = creditPlaceholderRewards();
                if (!credited.isEmpty() && !autosaveCampaign()) {
                    player.setPC(balanceBeforeCredit);
                    for (CampaignObjective objective : credited) player.getObjectiveProgress().undoRewardClaim(objective, true);
                }
                discardPackReveal();
                unsettledResult = null;
                writeActiveSaveSlot(slot);
            }
            return loaded;
        } catch (IOException e) {
            System.out.println("Could not load campaign from Save Slot " + slot
                    + " (" + saveFile.getPath() + ").");
            printAutomaticBackupHint(slot);
            return false;
        } catch (IllegalArgumentException e) {
            System.out.println("Save file could not be loaded: " + e.getMessage());
            printAutomaticBackupHint(slot);
            return false;
        } finally {
            if (!loaded) {
                activeSaveSlot = previousSlot;
                player = previousPlayer;
                starterIntroduction = previousIntro;
                tournamentRun = previousRun;
                tournamentReview = previousReview;
                pendingPlayableMatchConfig = previousPending;
                pendingPlayableMatchStartedAtMillis = previousStarted;
                playTimeSessionAnchorMillis = previousAnchor;
            }
        }
    }

    private void printAutomaticBackupHint(int slot) {
        if (hasAutomaticBackup(slot)) {
            System.out.println("An automatic backup is available at "
                    + getAutomaticBackupFile(slot).getPath() + ".");
        }
    }

    private boolean loadCurrentSaveFormat(BufferedReader reader, boolean hasSetInventory) throws IOException {
        CampaignMatchHistory history = new CampaignMatchHistory();
        Map<String, String> fields = new HashMap<String, String>();
        String line = reader.readLine();
        while (line != null) {
            if (line.startsWith(CampaignMatchHistory.PREFIX)) {
                history.readLine(line);
                line = reader.readLine();
                continue;
            }
            int equalsIndex = line.indexOf('=');
            if (equalsIndex > 0) {
                String key = line.substring(0, equalsIndex).trim().toUpperCase();
                String value = line.substring(equalsIndex + 1);
                fields.put(key, value);
            }
            line = reader.readLine();
        }

        String savedName = getRequiredSaveField(fields, "NAME");
        int savedPC = parseNonNegativeInt(getRequiredSaveField(fields, "PC"), "PC");
        int savedWins = parseNonNegativeInt(fields.containsKey("WINS") ? fields.get("WINS") : "0", "WINS");
        int savedLosses = parseNonNegativeInt(fields.containsKey("LOSSES") ? fields.get("LOSSES") : "0", "LOSSES");
        String cardCsvRow = fields.containsKey("CARDS") ? fields.get("CARDS") : "";
        String cardRecords = fields.containsKey("CARD_RECORDS")
                ? fields.get("CARD_RECORDS")
                : "";
        String activeDeckMode = fields.containsKey("ACTIVE_DECK_MODE")
                ? fields.get("ACTIVE_DECK_MODE")
                : CampaignPlayer.ACTIVE_DECK_MODE_AUTO;
        String activeDeckCsvRow = fields.containsKey("ACTIVE_DECK") ? fields.get("ACTIVE_DECK") : "";
        long savedPlayTimeMillis = parseOptionalNonNegativeLong(fields.get("PLAY_TIME_MILLIS"), 0L);
        String tournamentRecords = fields.containsKey("TOURNAMENT_RECORDS")
                ? fields.get("TOURNAMENT_RECORDS")
                : "";
        String activeLeagueSeason = fields.containsKey("LEAGUE_ACTIVE_SEASON")
                ? fields.get("LEAGUE_ACTIVE_SEASON")
                : "";
        String leagueRecords = fields.containsKey("LEAGUE_RECORDS")
                ? fields.get("LEAGUE_RECORDS")
                : "";

        Map<String, Integer> duplicates = hasSetInventory
                ? CampaignPlayer.decodeCounts(getRequiredSaveField(fields, "DUPLICATE_COUNTS"))
                : Collections.emptyMap();
        Map<String, Integer> completions = hasSetInventory
                ? CampaignPlayer.decodeCounts(getRequiredSaveField(fields, "SET_COMPLETIONS"))
                : Collections.emptyMap();
        CampaignObjectiveProgress objectives = CampaignObjectiveProgress.fromSaveString(
                fields.get(CampaignObjectiveProgress.SAVE_FIELD));
        boolean loaded = applyLoadedCampaign(
                savedName, savedPC, savedWins, savedLosses, cardCsvRow, cardRecords,
                activeDeckMode, activeDeckCsvRow, savedPlayTimeMillis, tournamentRecords,
                activeLeagueSeason, leagueRecords, false
        );
        if (loaded) {
            history.loadBaseline(fields.get(CampaignMatchHistory.BASELINE_FIELD));
            player.matchHistory = history;
            starterIntroduction = StarterIntroduction.decode(fields.get("STARTER_INTRO"), player);
            player.loadSetInventory(duplicates, completions);
            player.getObjectiveProgress().restore(objectives);
            // Auto-Best saves can retain a previously saved custom lineup in this field.
            if (CampaignPlayer.ACTIVE_DECK_MODE_AUTO.equalsIgnoreCase(activeDeckMode)
                    && activeDeckCsvRow.split(",", -1).length == 10
                    && loadOwnedCardsFromCsvRow(player, activeDeckCsvRow).size() == 10) {
                player.getObjectiveProgress().advance(CampaignObjective.FILL_THE_TICKET);
            }
            tournamentRun = loadTournamentRun(fields);
            tournamentReview = loadTournamentReview(fields);
            return applyAbandonedPendingPlayableMatchIfNeeded(fields);
        }
        return loaded;
    }

    private boolean applyAbandonedPendingPlayableMatchIfNeeded(Map<String, String> fields) {
        if (fields == null || !parseSaveBoolean(fields.get("PENDING_PLAYABLE_MATCH"))) {
            clearPendingPlayableMatchInMemory();
            return true;
        }

        String matchTitle = cleanSaveField(fields.get("PENDING_MATCH_TITLE"), "Playable Campaign Match");
        String matchType = cleanSaveField(fields.get("PENDING_MATCH_TYPE"), "");
        String difficulty = normalizeMatchDifficulty(fields.get("PENDING_DIFFICULTY"));
        String tournamentId = cleanSaveField(fields.get("PENDING_TOURNAMENT_ID"), "");
        String tournamentName = cleanSaveField(fields.get("PENDING_TOURNAMENT_NAME"), "Era Tournament");
        int roundNumber = parseOptionalPositiveInt(fields.get("PENDING_TOURNAMENT_ROUND"), 0);

        System.out.println();
        System.out.println("Previous playable match was abandoned: " + matchTitle + ".");

        CampaignLeagueSeason activeSeason = getActiveLeagueSeason();
        String seasonKey = CampaignMatchConfig.MATCH_TYPE_LEAGUE.equals(matchType) && activeSeason != null
                ? activeSeason.getDivisionId() + "#" + (player.getLeagueRecord(activeSeason.getDivisionId()).getSeasonsPlayed() + 1)
                : null;
        player.matchHistory.interrupted(fields, seasonKey);
        player.recordMatch(false);

        if (CampaignMatchConfig.MATCH_TYPE_TOURNAMENT.equals(matchType)) {
            if (!tournamentId.trim().isEmpty()) {
                player.recordTournamentRoundLoss(tournamentId, Math.max(1, roundNumber), true);
            }
            CampaignTournament event = getTournamentById(tournamentId);
            if (event != null && roundNumber >= 1 && roundNumber <= 3
                    && (tournamentRun == null || (tournamentRun.tournament.equals(event)
                    && tournamentRun.round == roundNumber))) {
                if (tournamentRun == null) tournamentReview = CampaignTournamentFinish.start(event, roundNumber);
                tournamentReview = tournamentReview.record("", false, true, 0, false, 0, Collections.emptyList());
                tournamentRun = null;
            }
            System.out.println("Tournament result: " + tournamentName
                    + (roundNumber > 0 ? " Round " + roundNumber : "")
                    + " ended by forfeit. No tournament reward earned.");
        } else if (CampaignMatchConfig.MATCH_TYPE_LEAGUE.equals(matchType)) {
            CampaignLeagueSeason season = getActiveLeagueSeason();
            if (season != null && !season.isCompleted()) {
                season.recordGame(false, true);
                finalizeLeagueSeasonHistoryIfNeeded(season);
                CampaignLeagueDivision division = getLeagueDivisionById(season.getDivisionId());
                String divisionName = division == null ? "League" : division.getName();
                System.out.println("League result: " + divisionName + " Game "
                        + season.getGamesPlayed() + " forfeited. No Political Capital earned.");
            } else {
                System.out.println("League result: abandoned match forfeited. No Political Capital earned.");
            }
        } else {
            System.out.println("Quick match result: " + difficulty
                    + " campaign match forfeited. No Political Capital earned.");
        }

        clearPendingPlayableMatchInMemory();
        printStatus();
        if (!autosaveCampaign()) {
            System.out.println("The forfeit could not be saved. Load the slot again to retry.");
            return false;
        }
        System.out.println("The forfeit loss was saved with no reward.");
        return true;
    }

    private boolean parseSaveBoolean(String text) {
        return text != null && text.trim().equalsIgnoreCase("true");
    }

    private int parseOptionalPositiveInt(String text, int defaultValue) {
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

    private long parseOptionalNonNegativeLong(String text, long defaultValue) {
        if (text == null || text.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            long value = Long.parseLong(text.trim());
            return value < 0L ? defaultValue : value;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private String cleanSaveField(String text, String defaultValue) {
        if (text == null || text.trim().isEmpty()) {
            return defaultValue;
        }
        return text.trim();
    }

    private boolean loadLegacyV1SaveFormat(BufferedReader reader) throws IOException {
        String savedName = reader.readLine();
        String savedPCText = reader.readLine();
        String cardCsvRow = reader.readLine();

        if (savedName == null || savedPCText == null) {
            throw new IllegalArgumentException("legacy save file is missing required lines");
        }

        int savedPC = parseNonNegativeInt(savedPCText, "PC");
        CampaignObjectiveProgress objectives = readLegacyObjectives(reader);
        boolean loaded = applyLoadedCampaign(
                savedName, savedPC, 0, 0, cardCsvRow, "",
                CampaignPlayer.ACTIVE_DECK_MODE_AUTO, "", 0L, "", "", "", true
        );
        if (loaded) {
            player.getObjectiveProgress().restore(objectives);
        }
        return loaded;
    }

    // Classic play can record progress before this positional save is opened and upgraded.
    private static CampaignObjectiveProgress readLegacyObjectives(BufferedReader reader) throws IOException {
        String data = null;
        String line;
        while ((line = reader.readLine()) != null) {
            int equals = line.indexOf('=');
            if (equals > 0 && CampaignObjectiveProgress.SAVE_FIELD.equalsIgnoreCase(line.substring(0, equals).trim())) {
                if (data != null) {
                    throw new IllegalArgumentException("repeated objective progress field");
                }
                data = line.substring(equals + 1);
            }
        }
        return CampaignObjectiveProgress.fromSaveString(data);
    }

    private boolean applyLoadedCampaign(
            String savedName, int savedPC, int savedWins, int savedLosses,
            String cardCsvRow, String cardRecordsSaveString,
            String activeDeckMode, String activeDeckCsvRow,
            long savedPlayTimeMillis, String tournamentRecordsSaveString,
            String activeLeagueSeasonSaveString, String leagueRecordsSaveString, boolean legacySave
    ) {
        CampaignPlayer loadedPlayer = new CampaignPlayer(savedName, 0);
        loadedPlayer.setPC(savedPC);
        loadedPlayer.setRecord(savedWins, savedLosses);
        loadedPlayer.setTotalPlayTimeMillis(savedPlayTimeMillis);
        loadedPlayer.loadTournamentRecordsFromSaveString(tournamentRecordsSaveString);
        loadedPlayer.loadLeagueRecordsFromSaveString(leagueRecordsSaveString);
        loadedPlayer.loadActiveLeagueSeasonFromSaveString(activeLeagueSeasonSaveString);

        int loadedCards = loadCardsFromCsvRow(loadedPlayer, cardCsvRow);
        loadedPlayer.loadCardRecordsFromSaveString(cardRecordsSaveString);
        applyLoadedActiveDeck(loadedPlayer, activeDeckMode, activeDeckCsvRow);
        player = loadedPlayer;
        starterIntroduction = null;
        tournamentRun = null;
        tournamentReview = null;
        clearPendingPlayableMatchInMemory();
        restartPlayTimeSessionClock();

        if (legacySave) {
            System.out.println("Loaded legacy campaign save from Save Slot " + activeSaveSlot
                    + " (" + getActiveSaveFilePath() + ").");
            System.out.println("This save will be upgraded the next time it autosaves.");
        } else {
            System.out.println("Loaded campaign from Save Slot " + activeSaveSlot
                    + " (" + getActiveSaveFilePath() + ").");
        }
        System.out.println("Loaded " + loadedCards + " cards.");
        printStatus();
        return true;
    }

    private void applyLoadedActiveDeck(
            CampaignPlayer loadedPlayer, String activeDeckMode, String activeDeckCsvRow
    ) {
        if (loadedPlayer == null) {
            return;
        }

        if (!CampaignPlayer.ACTIVE_DECK_MODE_CUSTOM.equalsIgnoreCase(cleanSaveField(activeDeckMode, ""))) {
            loadedPlayer.setActiveDeckAutoMode();
            return;
        }

        List<President> customDeck = loadOwnedCardsFromCsvRow(loadedPlayer, activeDeckCsvRow);
        boolean customApplied = loadedPlayer.setCustomActiveDeck(customDeck);
        if (!customApplied) {
            loadedPlayer.setActiveDeckAutoMode();
            if (activeDeckCsvRow != null && !activeDeckCsvRow.trim().isEmpty()) {
                System.out.println("Saved custom Active Deck was incomplete or invalid. Reverted to Auto-Best.");
            }
        }
    }

    private List<President> loadOwnedCardsFromCsvRow(CampaignPlayer loadedPlayer, String cardCsvRow) {
        ArrayList<President> cards = new ArrayList<President>();
        if (loadedPlayer == null || cardCsvRow == null || cardCsvRow.trim().isEmpty()) {
            return cards;
        }

        String[] cardNames = cardCsvRow.split(",");
        for (String cardName : cardNames) {
            String cleanName = cardName == null ? "" : cardName.trim();
            President president = loadedPlayer.findOwnedPresident(cleanName);
            if (president != null && !containsPresident(cards, president)) {
                cards.add(president);
            }
        }
        return cards;
    }

    private boolean containsPresident(List<President> presidents, President target) {
        if (presidents == null || target == null) {
            return false;
        }
        for (President president : presidents) {
            if (president != null && president.getName().equalsIgnoreCase(target.getName())) {
                return true;
            }
        }
        return false;
    }

    private String getRequiredSaveField(Map<String, String> fields, String key) {
        if (!fields.containsKey(key)) {
            throw new IllegalArgumentException("missing " + key + " field");
        }
        return fields.get(key);
    }

    private int parseNonNegativeInt(String text, String fieldName) {
        try {
            int value = Integer.parseInt(text.trim());
            if (value < 0) {
                throw new IllegalArgumentException(fieldName + " cannot be negative");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + " is not a valid number");
        }
    }

    private int loadCardsFromCsvRow(CampaignPlayer loadedPlayer, String cardCsvRow) {
        if (loadedPlayer == null || cardCsvRow == null || cardCsvRow.trim().isEmpty()) {
            return 0;
        }

        Map<String, President> catalogByName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (President president : allPresidents) {
            if (president != null && president.getName() != null) {
                catalogByName.putIfAbsent(president.getName(), president);
            }
        }

        List<President> cards = new ArrayList<>();
        for (String cardName : cardCsvRow.split(",")) {
            String name = cardName.trim();
            President president = catalogByName.get(name);
            if (president != null) {
                cards.add(president);
            } else if (!name.isEmpty()) {
                System.out.println("Warning: save file card not found: " + name);
            }
        }
        return loadedPlayer.addPresidents(cards);
    }

    private boolean saveFileExists() {
        return saveSlotExists(activeSaveSlot);
    }


    private int roundToNearest(int value, int nearest) {
        return CampaignEconomy.roundToNearest(value, nearest);
    }

    public static String formatPC(int amount) {
        return String.format("%,d PC", amount);
    }

    public CampaignPlayer getPlayer() {
        return player;
    }

    public CampaignCardRecord getCardRecord(President president) {
        return player == null ? null : player.getCardRecord(president);
    }

    public CampaignCardRecord getCardRecord(String presidentName) {
        return player == null ? null : player.getCardRecord(presidentName);
    }

    public boolean isCardFavorite(President president) {
        return player != null && player.isCardFavorite(president);
    }

    public boolean isCardFavorite(String presidentName) {
        return player != null && player.isCardFavorite(presidentName);
    }

    public boolean setCardFavorite(President president, boolean favorite) {
        return player != null && player.setCardFavorite(president, favorite);
    }

    public boolean setCardFavorite(String presidentName, boolean favorite) {
        return player != null && player.setCardFavorite(presidentName, favorite);
    }

    public void printStatus() {
        int totalPresidents = allPresidents == null ? 0 : allPresidents.size();
        int ownedPresidents = player.getCollectionSize();
        double completionPct = totalPresidents == 0
                ? 0.0
                : (ownedPresidents * 100.0) / totalPresidents;

        System.out.println("Status: " + player.getName()
                + " | Political Capital: " + formatPC(player.getPC())
                + " | Cards owned: " + ownedPresidents
                + "/" + totalPresidents
                + " (" + String.format("%.1f", completionPct) + "%)"
                + " | Active Deck: " + player.getActiveDeckModeLabel() + " " + player.getActiveDeckSize()
                + "/" + player.getActiveDeckMaxSize()
                + " | Strength: " + String.format("%.2f", player.getActiveDeckStrength())
                + " | Record: " + player.getRecordSummary()
                + " | Time Played: " + getFormattedPlayTime());
    }

    /**
     * Console loop for testing the basic campaign flow.
     */
    public void runConsoleGame() {
        runConsoleGame(new Scanner(System.in));
    }

    /**
     * Console loop using a supplied Scanner. Keeping one Scanner for System.in
     * avoids input-buffer weirdness when main() already read the player name.
     */
    public void runConsoleGame(Scanner scanner) {
        if (!runStartMenu(scanner)) {
            System.out.println("Goodbye.");
            return;
        }

        boolean keepPlaying = true;

        while (keepPlaying) {
            System.out.println();
            System.out.println("What would you like to do?");
            System.out.println("  1 - Play AI-Simulated Match");
            System.out.println("  2 - Buy/Open Packs");
            System.out.println("  3 - Play Tournament");
            System.out.println("  4 - View Collection");
            System.out.println("  5 - View Active Deck");
            System.out.println("  6 - View Status");
            System.out.println("  7 - Save Campaign");
            System.out.println("  0 - Quit");
            System.out.print("> ");

            String input = scanner.nextLine().trim();

            if (input.equals("1")) {
                runMatchMenu(scanner);
            } else if (input.equals("2")) {
                runPackMenu(scanner);
            } else if (input.equals("3")) {
                runTournamentMenu(scanner);
            } else if (input.equals("4")) {
                player.printCollection();
            } else if (input.equals("5")) {
                player.printActiveDeck();
            } else if (input.equals("6")) {
                printStatus();
            } else if (input.equals("7")) {
                saveCampaign();
            } else if (input.equals("0") || input.equalsIgnoreCase("q") || input.equalsIgnoreCase("quit")) {
                keepPlaying = false;
            } else {
                System.out.println("Invalid option. Try again.");
            }
        }

        autosaveCampaign();
        System.out.println();
        System.out.println("Thanks for playing Campaign Mode test mode.");
        printStatus();
    }

    private boolean runStartMenu(Scanner scanner) {
        while (true) {
            System.out.println("Campaign Clash - Campaign Mode Console Test");
            System.out.println("Active save slot: " + activeSaveSlot + " (" + getActiveSaveFilePath() + ")");
            System.out.println();

            if (saveFileExists()) {
                System.out.println("  1 - Continue Campaign");
                System.out.println("  2 - Restart Campaign");
                System.out.println("  0 - Quit");
            } else {
                System.out.println("  1 - Start New Campaign");
                System.out.println("  0 - Quit");
            }
            System.out.print("> ");

            String input = scanner.nextLine().trim();

            if (saveFileExists()) {
                if (input.equals("1")) {
                    if (loadCampaign()) {
                        return true;
                    }
                    System.out.println("Load failed. You can restart or quit.");
                    System.out.println();
                } else if (input.equals("2")) {
                    if (confirmRestart(scanner)) {
                        player = new CampaignPlayer(askPlayerName(scanner), 0);
                        return startNewCampaign();
                    }
                } else if (input.equals("0") || input.equalsIgnoreCase("q")
                        || input.equalsIgnoreCase("quit")) {
                    return false;
                } else {
                    System.out.println("Invalid option. Try again.");
                    System.out.println();
                }
            } else {
                if (input.equals("1")) {
                    player = new CampaignPlayer(askPlayerName(scanner), 0);
                    return startNewCampaign();
                } else if (input.equals("0") || input.equalsIgnoreCase("q")
                        || input.equalsIgnoreCase("quit")) {
                    return false;
                } else {
                    System.out.println("Invalid option. Try again.");
                    System.out.println();
                }
            }
        }
    }

    private String askPlayerName(Scanner scanner) {
        System.out.print("Enter player name (blank for Player): ");
        String name = scanner.nextLine().trim();
        if (name.isEmpty()) {
            return "Player";
        }
        return name;
    }

    private boolean confirmRestart(Scanner scanner) {
        System.out.println("Restarting will overwrite your current Campaign Mode save.");
        System.out.print("Are you sure? (y/n): ");
        String input = scanner.nextLine().trim();
        return input.equalsIgnoreCase("y") || input.equalsIgnoreCase("yes");
    }

    private void runMatchMenu(Scanner scanner) {
        boolean inMatchMenu = true;

        while (inMatchMenu) {
            System.out.println();
            System.out.println("Choose a match difficulty:");
            System.out.println("  1 - " + getMatchDescription("Easy"));
            System.out.println("  2 - " + getMatchDescription("Medium"));
            System.out.println("  3 - " + getMatchDescription("Hard"));
            System.out.println("  0 - Back");
            System.out.print("> ");

            String input = scanner.nextLine().trim();

            if (input.equals("1")) {
                playSimulatedMatch("Easy");
            } else if (input.equals("2")) {
                playSimulatedMatch("Medium");
            } else if (input.equals("3")) {
                playSimulatedMatch("Hard");
            } else if (input.equals("0") || input.equalsIgnoreCase("b") || input.equalsIgnoreCase("back")) {
                inMatchMenu = false;
            } else {
                System.out.println("Invalid option. Try again.");
            }
        }
    }

    private void runTournamentMenu(Scanner scanner) {
        boolean inTournamentMenu = true;

        while (inTournamentMenu) {
            if (hasUnsettledTournamentRound()) {
                System.out.println("Retrying the completed tournament round.");
                retryUnsettledTournamentRound();
                if (hasUnsettledTournamentRound()) {
                    return;
                }
            }
            List<CampaignTournament> choices = tournamentRun == null ? getActiveCampaignTournaments()
                    : Collections.singletonList(tournamentRun.tournament);
            String prompt = tournamentRun == null ? "Choose a tournament in the current rotation:"
                    : "Continue your tournament in Round " + tournamentRun.round + ":";
            CampaignTournament tournament = chooseTournamentFromMenu(scanner, prompt, choices);
            if (tournament == null) {
                inTournamentMenu = false;
            } else {
                playTournament(tournament);
            }
        }
    }

    private CampaignTournament chooseTournamentFromMenu(Scanner scanner, String header) {
        return chooseTournamentFromMenu(scanner, header, eraTournaments);
    }

    private CampaignTournament chooseTournamentFromMenu(Scanner scanner, String header, List<CampaignTournament> choices) {
        while (true) {
            System.out.println();
            System.out.println(header);

            for (int i = 0; i < choices.size(); i++) {
                CampaignTournament tournament = choices.get(i);
                System.out.println("  " + (i + 1) + " - "
                        + tournament.getTournamentName() + " ("
                        + tournament.getScopeName() + ") | "
                        + getTournamentEligibilityText(tournament));
            }
            System.out.println("  0 - Back");
            System.out.print("> ");

            String input = scanner.nextLine().trim();
            if (input.equals("0") || input.equalsIgnoreCase("b") || input.equalsIgnoreCase("back")) {
                return null;
            }

            try {
                int choice = Integer.parseInt(input);
                if (choice >= 1 && choice <= choices.size()) {
                    return choices.get(choice - 1);
                }
            } catch (NumberFormatException e) {
                // Fall through to invalid-option message.
            }

            System.out.println("Invalid option. Try again.");
        }
    }

    private void runPackMenu(Scanner scanner) {
        boolean inPackMenu = true;

        while (inPackMenu) {
            System.out.println();
            System.out.println("Choose a pack:");
            System.out.println("  1 - Campaign Trail Pack (1 card, rating 0.0-10.0, cost "
                    + formatPC(campaignTrailPack.getCost()) + ")");
            System.out.println("  2 - Filler Pack (5 cards, rating 0.0-3.0, cost "
                    + formatPC(fillerPack.getCost()) + ")");
            System.out.println("  3 - Star Pack (1 card, rating 3.5-10.0, cost "
                    + formatPC(starPack.getCost()) + ")");
            System.out.println("  4 - Standard Pack (5 cards, rating 2.0-10.0, cost "
                    + formatPC(standardPack.getCost()) + ")");
            System.out.println("  5 - Elite Pack (3 cards, rating 4.0-10.0, cost "
                    + formatPC(elitePack.getCost()) + ")");
            System.out.println("  6 - Era Prospect Pack (5 same-era cards, rating 0.0-4.0, cost "
                    + formatPC(ERA_PROSPECT_PACK_COST) + ")");
            System.out.println("  0 - Back");
            System.out.print("> ");

            String input = scanner.nextLine().trim();

            if (input.equals("1")) {
                openPackFromMenu("Campaign Trail Pack", campaignTrailPack);
            } else if (input.equals("2")) {
                openPackFromMenu("Filler Pack", fillerPack);
            } else if (input.equals("3")) {
                openPackFromMenu("Star Pack", starPack);
            } else if (input.equals("4")) {
                openPackFromMenu("Standard Pack", standardPack);
            } else if (input.equals("5")) {
                openPackFromMenu("Elite Pack", elitePack);
            } else if (input.equals("6")) {
                CampaignTournament tournament = chooseTournamentFromMenu(scanner, "Choose an era for the Era Prospect Pack:");
                if (tournament != null) {
                    buyEraProspectPack(tournament);
                }
            } else if (input.equals("0") || input.equalsIgnoreCase("b") || input.equalsIgnoreCase("back")) {
                inPackMenu = false;
            } else {
                System.out.println("Invalid option. Try again.");
            }
        }
    }

    private void openPackFromMenu(String packName, CampaignPack pack) {
        buyPack(packName, pack);
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        CampaignMode campaign = new CampaignMode();
        campaign.runConsoleGame(scanner);
    }
}
