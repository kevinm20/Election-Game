package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Seeded full-campaign progression and closed-wallet pack studies using the current card catalog. */
public class CampaignEconomySimulator {

    private static final int DEFAULT_SIM_COUNT = 500;
    private final int maxHours;
    private final int visitLimit = Integer.getInteger("campaign.sim.visitLimit", 10);
    private final double leagueOddsOffset = Double.parseDouble(System.getProperty("campaign.sim.leagueLogit", "0"));
    private static final int MINUTES_PER_GAME = minutesPerGame();

    private static int minutesPerGame() {
        int minutes = Integer.getInteger("campaign.sim.minutes", 10);
        if (minutes <= 0 || 60 % minutes != 0) throw new IllegalArgumentException("Use a positive divisor of 60 for minutes/game");
        return minutes;
    }
    private static final int GAMES_PER_HOUR = 60 / MINUTES_PER_GAME;
    private static final int SITTING_HOURS = 2;
    private static final int SITTING_GAMES = SITTING_HOURS * GAMES_PER_HOUR;
    private static final int PROGRESS_EVERY_SIMS = 25;
    private static final long RANDOM_SEED = 146001L;

    private static final int ACTIVE_ERA_TOURNAMENTS_PER_SITTING = CampaignEconomy.ACTIVE_TOURNAMENT_ERA_COUNT;
    private static final int ACTIVE_TAG_TOURNAMENTS_PER_SITTING = CampaignEconomy.ACTIVE_TOURNAMENT_TAG_COUNT;

    private static final int[] CHECKPOINT_HOURS = {
            1, 2, 5, 6, 10, 15, 20, 25, 30, 40, 50, 60, 70, 80, 90, 100, 125, 150, 200
    };

    public static void main(String[] args) {
        // runs [CASH|SELL|EXCHANGE|HYBRID|PLANNED] [default|stress|audit|pairs|wallet|branch|pack name] [seed] [hours]
        int runs = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_SIM_COUNT;
        CampaignSimInventory.Policy policy = args.length > 1
                ? CampaignSimInventory.Policy.valueOf(args[1].toUpperCase(Locale.ROOT))
                : CampaignSimInventory.Policy.HYBRID;
        String suite = args.length > 2 ? args[2] : "default";
        long seed = args.length > 3 ? Long.parseLong(args[3]) : RANDOM_SEED;
        int hours = args.length > 4 ? Integer.parseInt(args[4]) : 100;
        if (runs <= 0 || hours <= 0 || hours > 200) throw new IllegalArgumentException("Invalid runs or hours");
        CampaignEconomySimulator sim = new CampaignEconomySimulator(runs, policy, suite, seed, hours);
        if ("audit".equals(suite)) sim.auditPacks();
        else if ("pairs".equals(suite)) sim.auditRecipePairs();
        else if ("wallet".equals(suite)) sim.testWallets();
        else sim.run();
    }

    private final CampaignSimInventory.Policy policy;
    private final CampaignSimInventory.Catalog catalog;
    private final long seed;
    private int runIndex;
    private final Map<President,List<CampaignTournament>> memberships = new HashMap<>();
    private final Map<String,List<President>> tournamentPools = new HashMap<>();
    private final List<CampaignPack> starters;
    private final Map<CampaignPack, List<President>> orderedPools = new HashMap<>();

    // CardData shuffles full rosters for live matches. Canonicalize study inputs before seeded draws.
    private static List<President> ordered(List<President> cards) {
        List<President> result = new ArrayList<>(cards);
        result.sort(Comparator.comparing(President::getName));
        return result;
    }

    private List<President> pool(CampaignPack pack) {
        return orderedPools.computeIfAbsent(pack, p -> ordered(p.eligibleCards()));
    }
    private final Map<String,CampaignPack> studyPacks = new java.util.LinkedHashMap<>();
    private final Map<String, CampaignTournament> rotatingPacks = new HashMap<>();
    private final Map<CampaignPack,Integer> studyPrices = new HashMap<>();
    private final Map<CampaignTournament,CampaignPack> prospectPacks = new HashMap<>();
    private final double prospectMargin = Double.parseDouble(System.getProperty("campaign.sim.prospectMargin", "0"));
    private final String suite;
    private final CampaignMode rules = new CampaignMode("Economy simulator");
    private final boolean emitSamples = Boolean.getBoolean("campaign.sim.samples");
    private final int simCount;
    private final List<CampaignEconomyStrategy> strategies;
    private final List<President> allPresidents;
    private final Map<CampaignEconomyStrategy.PackTarget, CampaignEconomy.PackDefinition> packDefinitions;
    private final Map<CampaignEconomyStrategy.PackTarget, List<President>> staticPackPools;
    private final List<President> standardPackCards;

    private final List<CampaignTournament> eraTournaments;
    private final List<CampaignTournament> tagTournaments;
    private final List<CampaignLeagueDivision> leagueDivisions;
    private final Map<String, StrategyAggregate> strategyAggregates;

    private CampaignEconomySimulator(int simCount, CampaignSimInventory.Policy policy, String suite,
            long seed, int maxHours) {
        if (visitLimit <= 0 || !Double.isFinite(leagueOddsOffset) || !(prospectMargin >= 0 && prospectMargin < 1)) throw new IllegalArgumentException("Invalid study settings");
        this.policy = policy;
        this.seed = seed;
        this.suite = suite;
        this.maxHours = maxHours;
        this.simCount = simCount;

        this.allPresidents = ordered(rules.getAllPresidents());
        this.catalog = new CampaignSimInventory.Catalog(CampaignSets.build(allPresidents), Double.parseDouble(System.getProperty(
                "campaign.sim.setSaleRate", Double.toString(CampaignEconomy.SET_DUPLICATE_SALE_PERCENT))));
        this.packDefinitions = buildPackDefinitions();
        this.staticPackPools = buildStaticPackPools();
        this.standardPackCards = staticPackPools.get(CampaignEconomyStrategy.PackTarget.STANDARD);
        this.starters = java.util.Arrays.asList(rules.getStarterElitePack(), rules.getStarterMidPack(), rules.getStarterPack());
        this.eraTournaments = rules.getEraTournaments();
        this.tagTournaments = new ArrayList<>(rules.getTagTournaments());
        this.tagTournaments.sort(Comparator.comparing(CampaignTournament::getId));
        this.leagueDivisions = CampaignLeagueDivision.buildDefaultDivisions();
        for (President card : allPresidents) {
            List<CampaignTournament> matches = new ArrayList<>();
            for (CampaignTournament tournament : rules.getAllTournaments()) {
                if (tournament.matchesPresident(card)) matches.add(tournament);
            }
            memberships.put(card, matches);
        }
        buildStudyPacks();
        if (suite.equals("branch")) {
            strategies = Collections.singletonList(CampaignEconomyStrategy.balancedStandard());
        } else if (suite.equals("default") || suite.equals("audit") || suite.equals("pairs") || suite.equals("wallet")) {
            strategies = CampaignEconomyStrategy.defaultMixedModeStrategies();
        } else if (suite.equals("stress")) {
            strategies = CampaignEconomyStrategy.stressStrategies();
        } else if (studyPacks.containsKey(suite)) {
            strategies = Collections.singletonList(CampaignEconomyStrategy.balancedStandard());
        } else {
            throw new IllegalArgumentException("Unknown suite or pack: " + suite);
        }
        this.strategyAggregates = new HashMap<String, StrategyAggregate>();

        for (CampaignEconomyStrategy strategy : strategies) {
            strategyAggregates.put(strategy.getName(), new StrategyAggregate(strategy));
        }

        if (allPresidents.isEmpty()) {
            throw new IllegalStateException("No campaign presidents were loaded.");
        }
        if (standardPackCards == null || standardPackCards.isEmpty()) {
            throw new IllegalStateException("No Standard Pack eligible cards were loaded.");
        }
        if (leagueDivisions.isEmpty()) {
            throw new IllegalStateException("No League divisions were loaded.");
        }
    }

    private void run() {
        printHeader();
        if (emitSamples) {
            System.out.println("SAMPLE_COLUMNS,run,policy,strategy,hour,games,cards,collectionPC,pc,deck,quick,league,"
                    + "tournament,titles,firstTitle,firstSeason,exchanges,admins,held,sold,salePC,bonusPC,spend,"
                    + "distinctTitles,cappedVisits,quickWins,leagueWins,tournamentWins,firstEligible,firstDeck7,"
                    + "firstHalf,first90pct");
        }

        Random masterRandom = new Random(seed);
        int maxGames = maxHours * GAMES_PER_HOUR;

        for (int simIndex = 1; simIndex <= simCount; simIndex++) {
            runIndex = simIndex;
            long simSeed = masterRandom.nextLong();
            for (int strategyIndex = 0; strategyIndex < strategies.size(); strategyIndex++) {
                CampaignEconomyStrategy strategy = strategies.get(strategyIndex);
                Random rng = new Random(simSeed);
                runSingleStrategySim(strategy, rng, maxGames);
            }

            if (simIndex % PROGRESS_EVERY_SIMS == 0 || simIndex == simCount) {
                System.err.println("Progress: " + simIndex + "/" + simCount
                        + " mixed-mode account sims complete");
            }
        }

        if (studyPacks.containsKey(suite)) {
            System.out.println("Fixed pack: " + suite + " | Final account value: "
                    + formatPc(strategyAggregates.get(strategies.get(0).getName()).finalAggregate.getAvgTotalValue()));
            return;
        }
        printCheckpointTable();
        printFinalComparisonTable();
        printModeUseAuditTable();
        printPackUseAuditTable();
        System.out.println("SETS AT FINAL CHECKPOINT (means per account)");
        System.out.println("Strategy | Exchanges | Administrations | Held copies | Reveal sales PC | Claimed bonus PC");
        for (CampaignEconomyStrategy strategy : strategies) {
            CheckpointAggregate a = strategyAggregates.get(strategy.getName()).finalAggregate;
            System.out.printf(Locale.ROOT, "%s | %.1f | %.1f | %.1f | %.0f | %.0f%n", strategy.getName(),
                    a.avg(a.exchanges), a.avg(a.admins), a.avg(a.held), a.avg(a.salePC), a.avg(a.bonuses));
        }
    }

    private void runSingleStrategySim(
            CampaignEconomyStrategy strategy, Random rng, int maxGames
    ) {
        SimAccount account = new SimAccount();
        for (CampaignPack pack : starters) {
            account.pc += Math.toIntExact(account.inventory.open(pool(pack), pack.cardCount(),
                    CampaignEconomy.STORE_DUPLICATE_SALE_PERCENT, rng, false));
        }
        StrategyAggregate aggregate = strategyAggregates.get(strategy.getName());
        int[] nextCheckpointIndex = new int[] { 0 };
        int blockIndex = 0;

        account.refreshTournamentRotationIfNeeded(
                rng, eraTournaments, tagTournaments, true
        );
        recordReachedCheckpoints(aggregate, account, strategy, nextCheckpointIndex);

        while (account.getTotalGames() < maxGames) {
            List<CampaignEconomyStrategy.ModeBlock> cycle = strategy.getModeCycle();
            CampaignEconomyStrategy.ModeBlock block = cycle.get(blockIndex % cycle.size());
            blockIndex++;
            playModeBlock(account, strategy, block, rng, maxGames, aggregate, nextCheckpointIndex);
            recordReachedCheckpoints(aggregate, account, strategy, nextCheckpointIndex);
        }

        if (account.inventory.pulled != account.getCollectionSize() + account.inventory.held
                + account.inventory.spent + account.inventory.sold) throw new IllegalStateException("Copy conservation");
        aggregate.recordFinal(account, strategy);
    }

    private void playModeBlock(
            SimAccount account,
            CampaignEconomyStrategy strategy,
            CampaignEconomyStrategy.ModeBlock block,
            Random rng,
            int maxGames,
            StrategyAggregate aggregate,
            int[] nextCheckpointIndex
    ) {
        int blockStartGames = account.getTotalGames();
        int blockTargetGames = Math.max(1, block.getTargetGames());

        while (account.getTotalGames() - blockStartGames < blockTargetGames
                && account.getTotalGames() < maxGames) {
            CampaignEconomyStrategy.ModeType mode = block.getModeType();
            if (mode == CampaignEconomyStrategy.ModeType.LEAGUE) {
                playLeagueOrFallback(account, strategy, rng);
            } else if (mode == CampaignEconomyStrategy.ModeType.TOURNAMENT) {
                boolean startedTournament = playTournamentRunOrFallback(account, strategy, rng, maxGames, aggregate, nextCheckpointIndex);
                if (!startedTournament && account.getTotalGames() >= maxGames) {
                    break;
                }
            } else {
                playQuickPlayGame(account, strategy, rng, false);
            }

            recordReachedCheckpoints(aggregate, account, strategy, nextCheckpointIndex);
        }
    }

    private boolean playTournamentRunOrFallback(
            SimAccount account, CampaignEconomyStrategy strategy, Random rng, int maxGames,
            StrategyAggregate aggregate, int[] nextCheckpointIndex
    ) {
        account.refreshTournamentRotationIfNeeded(rng, eraTournaments, tagTournaments, false);
        TournamentChoice choice = selectBestActiveTournamentChoice(
                account, strategy.getTournamentMinimumDeckStrength(), strategy.prioritizesNewTitles()
        );

        if (choice == null) {
            playQuickPlayGame(account, strategy, rng, true);
            return false;
        }

        account.stats.tournamentAttempts++;
        int wins = 0;
        boolean firstTitle = !account.hasTournamentTitle(choice.tournament);

        for (int round = 1; round <= 3 && account.getTotalGames() < maxGames; round++) {
            double playerSkill = strategy.getPlayerSkillForCompletedGames(
                    account.getTotalGames(), MINUTES_PER_GAME
            );
            double winProbability = estimateTournamentRoundWinProbability(
                    choice.tournamentDeckStrength, playerSkill, round
            );
            boolean won = rng.nextDouble() < winProbability;

            account.stats.tournamentGames++;
            account.stats.totalGames++;

            if (won) {
                account.tournamentWins++;
                wins++;
                applyTournamentRoundReward(account, choice.tournament, round, rng);
                if (round == 3) {
                    if (account.firstTitle == 0) account.firstTitle = account.getTotalGames();
                    account.recordTournamentTitle(choice.tournament);
                    account.stats.tournamentTitles++;
                    if (firstTitle) {
                        applyFirstTournamentTitleBonus(account, choice.tournament, rng);
                    }
                }
            }

            buyPacksIfAffordable(account, strategy, rng);
            account.refreshTournamentRotationIfNeeded(rng, eraTournaments, tagTournaments, false);

            recordReachedCheckpoints(aggregate, account, strategy, nextCheckpointIndex);
            if (!won) {
                break;
            }
        }

        account.stats.tournamentRoundWins += wins;
        return true;
    }

    private void playLeagueOrFallback(
            SimAccount account, CampaignEconomyStrategy strategy, Random rng
    ) {
        CampaignLeagueDivision division = account.getActiveLeagueDivision();
        if (division == null) {
            division = getHighestUnlockedLeagueDivision(account.getCollectionSize());
            if (division == null) {
                playQuickPlayGame(account, strategy, rng, true);
                return;
            }
            account.startLeagueSeason(division);
        }

        double playerSkill = strategy.getPlayerSkillForCompletedGames(
                account.getTotalGames(), MINUTES_PER_GAME
        );
        double leagueStrength = account.getLeagueDeckStrength();
        double winProbability = estimateLeagueWinProbability(leagueStrength, playerSkill, division);
        boolean won = rng.nextDouble() < winProbability;

        if (won) account.leagueWins++;
        account.stats.leagueGames++;
        account.stats.totalGames++;
        account.recordLeagueGame(won, division);
        account.addPC(won ? division.getWinRewardPC() : division.getLossRewardPC());

        if (account.isLeagueSeasonComplete()) {
            claimLeagueSeasonReward(account, rng);
        }

        buyPacksIfAffordable(account, strategy, rng);
    }

    private void playQuickPlayGame(
            SimAccount account, CampaignEconomyStrategy strategy, Random rng, boolean fallback
    ) {
        String difficulty = strategy.chooseQuickPlayDifficulty(account.getActiveDeckStrength());
        double playerSkill = strategy.getPlayerSkillForCompletedGames(
                account.getTotalGames(), MINUTES_PER_GAME
        );
        double winProbability = estimateQuickPlayWinProbability(
                account.getActiveDeckStrength(), playerSkill, difficulty
        );
        boolean won = rng.nextDouble() < winProbability;

        if (won) account.qpWins++;
        account.stats.quickPlayGames++;
        account.stats.totalGames++;
        if (fallback) {
            account.stats.fallbackQuickPlayGames++;
        }
        account.addPC(won
                ? CampaignEconomy.getMatchWinRewardPC(difficulty)
                : CampaignEconomy.getMatchLossRewardPC(difficulty));
        buyPacksIfAffordable(account, strategy, rng);
    }

    private void recordReachedCheckpoints(
            StrategyAggregate aggregate, SimAccount account,
            CampaignEconomyStrategy strategy, int[] nextCheckpointIndex
    ) {
        if (nextCheckpointIndex == null || nextCheckpointIndex.length == 0) {
            return;
        }
        while (nextCheckpointIndex[0] < CHECKPOINT_HOURS.length
                && account.getTotalGames() >= hoursToGames(CHECKPOINT_HOURS[nextCheckpointIndex[0]])) {
            aggregate.recordCheckpoint(CHECKPOINT_HOURS[nextCheckpointIndex[0]], account, strategy);
            nextCheckpointIndex[0]++;
        }
    }

    private void applyTournamentRoundReward(
            SimAccount account, CampaignTournament tournament, int round, Random rng
    ) {
        account.addPC(CampaignEconomy.getTournamentRoundWinPC(round));
        int souvenirCards = CampaignEconomy.getTournamentRoundSouvenirCardCount(round);
        if (souvenirCards > 0) {
            account.openRewardCards(
                    getTournamentCardPool(
                            tournament,
                            CampaignEconomy.TOURNAMENT_SOUVENIR_MIN_RATING,
                            CampaignEconomy.TOURNAMENT_SOUVENIR_MAX_RATING
                    ),
                    souvenirCards,
                    CampaignEconomy.TOURNAMENT_DUPLICATE_SALE_PERCENT,
                    rng
            );
            account.stats.tournamentSouvenirCards += souvenirCards;
        }
    }

    private void applyFirstTournamentTitleBonus(
            SimAccount account, CampaignTournament tournament, Random rng
    ) {
        List<President> pool = getTournamentCardPool(tournament,
                CampaignEconomy.TOURNAMENT_CHAMPION_MIN_RATING, CampaignEconomy.TOURNAMENT_CHAMPION_MAX_RATING);
        int championCards = Math.min(CampaignEconomy.FIRST_TOURNAMENT_TITLE_CHAMPION_CARDS, pool.size());
        account.addPC(CampaignEconomy.getFirstTournamentTitleBonusPC(championCards));
        if (championCards > 0) {
            account.openRewardCards(
                    pool,
                    championCards,
                    CampaignEconomy.TOURNAMENT_DUPLICATE_SALE_PERCENT,
                    rng
            );
            account.stats.tournamentChampionCards += championCards;
        }
    }

    private void claimLeagueSeasonReward(SimAccount account, Random rng) {
        CampaignLeagueDivision division = account.getActiveLeagueDivision();
        int wins = account.getActiveLeagueSeasonWins();
        CampaignLeagueDivision.RewardTier tier = division == null
                ? null
                : division.getRewardTierForWins(wins);

        account.stats.leagueSeasonsCompleted++;
        if (account.firstSeason == 0) account.firstSeason = account.getTotalGames();
        if (tier != null) {
            account.openRewardCards(
                    filterCardsByRating(
                            allPresidents,
                            tier.getMinimumRating(),
                            CampaignEconomy.LEAGUE_REWARD_PACK_MAX_RATING
                    ),
                    CampaignEconomy.LEAGUE_REWARD_PACK_CARD_COUNT,
                    CampaignEconomy.LEAGUE_DUPLICATE_SALE_PERCENT,
                    rng
            );
            account.stats.leagueRewardCards += CampaignEconomy.LEAGUE_REWARD_PACK_CARD_COUNT;
        }
        account.clearLeagueSeason();
    }

    private TournamentChoice selectBestActiveTournamentChoice(
            SimAccount account, double minimumDeckStrength, boolean preferNew
    ) {
        TournamentChoice best = null;
        for (CampaignTournament tournament : account.getActiveTournaments()) {
            List<President> owned = account.getOwnedPresidentsForTournament(tournament);
            if (owned.size() < CampaignTournament.REQUIRED_TOURNAMENT_CARDS) {
                continue;
            }
            List<President> deck = bestTournamentDeck(owned);
            double deckStrength = calculateDeckStrength(deck);
            if (deckStrength < minimumDeckStrength) {
                continue;
            }

            TournamentChoice choice = new TournamentChoice(tournament, deck, deckStrength);
            boolean newTitle = preferNew && !account.hasTournamentTitle(tournament);
            boolean bestIsNew = best != null && preferNew && !account.hasTournamentTitle(best.tournament);
            if (best == null || (newTitle && !bestIsNew) || (newTitle == bestIsNew
                    && choice.tournamentDeckStrength > best.tournamentDeckStrength)) {
                best = choice;
            }
        }
        return best;
    }

    private CampaignLeagueDivision getHighestUnlockedLeagueDivision(int collectionSize) {
        CampaignLeagueDivision result = null;
        for (CampaignLeagueDivision division : leagueDivisions) {
            if (division != null && division.isUnlockedByCollectionSize(collectionSize)) {
                if (result == null || division.getDivisionNumber() < result.getDivisionNumber()) {
                    result = division;
                }
            }
        }
        return result;
    }


    private Map<CampaignEconomyStrategy.PackTarget, CampaignEconomy.PackDefinition> buildPackDefinitions() {
        HashMap<CampaignEconomyStrategy.PackTarget, CampaignEconomy.PackDefinition> definitions =
                new HashMap<CampaignEconomyStrategy.PackTarget, CampaignEconomy.PackDefinition>();
        definitions.put(CampaignEconomyStrategy.PackTarget.STANDARD, CampaignEconomy.STANDARD_PACK);
        definitions.put(CampaignEconomyStrategy.PackTarget.FILLER, CampaignEconomy.FILLER_PACK);
        definitions.put(CampaignEconomyStrategy.PackTarget.STAR, CampaignEconomy.STAR_PACK);
        definitions.put(CampaignEconomyStrategy.PackTarget.ELITE, CampaignEconomy.ELITE_PACK);
        // Shared draw count and band. paidPrice resolves the actual scope-specific price.
        definitions.put(CampaignEconomyStrategy.PackTarget.PROSPECT, CampaignEconomy.ERA_PROSPECT_PACK);
        return definitions;
    }

    private Map<CampaignEconomyStrategy.PackTarget, List<President>> buildStaticPackPools() {
        HashMap<CampaignEconomyStrategy.PackTarget, List<President>> pools =
                new HashMap<CampaignEconomyStrategy.PackTarget, List<President>>();
        pools.put(CampaignEconomyStrategy.PackTarget.STANDARD, filterCardsByRating(
                allPresidents,
                CampaignEconomy.STANDARD_PACK.getMinRating(),
                CampaignEconomy.STANDARD_PACK.getMaxRating()
        ));
        pools.put(CampaignEconomyStrategy.PackTarget.FILLER, filterCardsByRating(
                allPresidents,
                CampaignEconomy.FILLER_PACK.getMinRating(),
                CampaignEconomy.FILLER_PACK.getMaxRating()
        ));
        pools.put(CampaignEconomyStrategy.PackTarget.STAR, filterCardsByRating(
                allPresidents,
                CampaignEconomy.STAR_PACK.getMinRating(),
                CampaignEconomy.STAR_PACK.getMaxRating()
        ));
        pools.put(CampaignEconomyStrategy.PackTarget.ELITE, filterCardsByRating(
                allPresidents,
                CampaignEconomy.ELITE_PACK.getMinRating(),
                CampaignEconomy.ELITE_PACK.getMaxRating()
        ));
        return pools;
    }

    private void buyPacksIfAffordable(
            SimAccount account, CampaignEconomyStrategy strategy, Random rng
    ) {
        if (account == null || strategy == null) {
            return;
        }

        // Prospect pack plans should see the current sitting's active tournaments,
        // even if the player has been playing Quick Play or League lately.
        account.refreshTournamentRotationIfNeeded(rng, eraTournaments, tagTournaments, false);

        CampaignPack fixed = studyPacks.get(suite);
        if (fixed != null) {
            CampaignTournament required = rotatingPacks.get(suite);
            if (required != null && !account.activeTournaments.contains(required)) return;
            int purchases = 0;
            while (account.pc >= studyPrice(fixed) && purchases < visitLimit) {
                account.pc -= studyPrice(fixed);
                account.stats.totalPaidPackSpend += studyPrice(fixed);
                account.openRewardCards(pool(fixed), fixed.cardCount(), CampaignEconomy.STORE_DUPLICATE_SALE_PERCENT, rng);
                purchases++;
            }
            if (purchases == visitLimit && account.pc >= studyPrice(fixed)) account.cappedVisits++;
            return;
        }
        int guard = 0;
        while (guard++ < visitLimit) {
            CampaignEconomyStrategy.PackMixEntry next = chooseNextAffordablePack(account, strategy);
            if (next == null) {
                return;
            }
            if (!openPaidPack(account, next.getPackTarget(), rng)) {
                return;
            }
        }
        if (chooseNextAffordablePack(account, strategy) != null) account.cappedVisits++;
    }

    private CampaignEconomyStrategy.PackMixEntry chooseNextAffordablePack(
            SimAccount account, CampaignEconomyStrategy strategy
    ) {
        List<CampaignEconomyStrategy.PackMixEntry> mix = strategy.getPackMixForState(
                account.getActiveDeckStrength(),
                strategy.getPackPreferenceProfile() == CampaignEconomyStrategy.PackPreferenceProfile.STATIC_MIX
                        ? 0 : account.getBestActiveTournamentDeckStrength(),
                account.getCollectionSize(),
                account.getTotalGames(),
                MINUTES_PER_GAME
        );
        CampaignEconomyStrategy.PackMixEntry best = null;
        double bestScore = -999999999.0;
        int spendablePC = Math.max(0, account.getPc() - strategy.getPcReserve());

        /*
         * v14.8: budget buckets instead of "most under-target affordable."
         *
         * v14.7 overbought cheap packs because Star/Filler/Prospect were often
         * affordable before Standard/Elite could catch up to their intended
         * spend share. Here, lifetime paid-pack spend plus current spendable PC
         * is treated as the total pack budget generated so far. Each target gets
         * its current strategy share of that budget and can only buy once its
         * own unspent bucket can afford the pack. This naturally saves for
         * Standard/Elite and makes actual spend shares much closer to intent.
         */
        double availablePackBudget = Math.max(0.0,
                account.stats.totalPaidPackSpend + spendablePC);

        for (CampaignEconomyStrategy.PackMixEntry entry : mix) {
            if (entry == null) {
                continue;
            }
            CampaignEconomy.PackDefinition definition = getPackDefinition(entry.getPackTarget());
            if (definition == null) continue;
            int cost = paidPrice(account, entry.getPackTarget());
            if (cost <= 0 || cost > spendablePC) continue;
            if (!hasEligiblePackPool(account, entry.getPackTarget())) {
                continue;
            }

            double targetBudget = availablePackBudget * entry.getTargetSpendShare();
            double alreadySpent = account.stats.getPaidPackSpend(entry.getPackTarget());
            double unspentTargetBudget = targetBudget - alreadySpent;
            if (unspentTargetBudget + 0.000001 < cost) {
                continue;
            }

            double score = unspentTargetBudget - cost;
            if (best == null || score > bestScore + 0.000001
                    || (Math.abs(score - bestScore) <= 0.000001
                    && entry.getTargetSpendShare() > best.getTargetSpendShare())) {
                best = entry;
                bestScore = score;
            }
        }
        return best;
    }

    private boolean openPaidPack(
            SimAccount account, CampaignEconomyStrategy.PackTarget target, Random rng
    ) {
        CampaignEconomy.PackDefinition definition = getPackDefinition(target);
        List<President> pool = getPackPool(account, target);
        if (account == null || definition == null || pool == null || pool.isEmpty()) {
            return false;
        }
        int cost = paidPrice(account, target);
        if (account.pc < cost) {
            return false;
        }

        account.pc -= cost;
        account.stats.recordPaidPack(target, cost);
        account.openRewardCards(
                pool,
                definition.getCardCount(),
                CampaignEconomy.STORE_DUPLICATE_SALE_PERCENT,
                rng
        );
        return true;
    }

    private CampaignEconomy.PackDefinition getPackDefinition(CampaignEconomyStrategy.PackTarget target) {
        return packDefinitions.get(target);
    }

    private boolean hasEligiblePackPool(SimAccount account, CampaignEconomyStrategy.PackTarget target) {
        List<President> pool = getPackPool(account, target);
        return pool != null && !pool.isEmpty();
    }

    private List<President> getPackPool(SimAccount account, CampaignEconomyStrategy.PackTarget target) {
        if (target == CampaignEconomyStrategy.PackTarget.PROSPECT) {
            CampaignTournament tournament = selectBestProspectPackTournament(account);
            return tournament == null
                    ? new ArrayList<President>()
                    : getTournamentCardPool(
                            tournament,
                            CampaignEconomy.ERA_PROSPECT_PACK.getMinRating(),
                            CampaignEconomy.ERA_PROSPECT_PACK.getMaxRating()
                    );
        }
        List<President> pool = staticPackPools.get(target);
        return pool == null ? new ArrayList<President>() : pool;
    }

    private CampaignTournament selectBestProspectPackTournament(SimAccount account) {
        CampaignTournament best = null;
        double bestScore = -1.0;
        for (CampaignTournament tournament : account.getActiveTournaments()) {
            if (!CampaignEconomy.isProspectPackScopeAvailable(tournament)) {
                continue;
            }
            List<President> packPool = getTournamentCardPool(
                    tournament,
                    CampaignEconomy.ERA_PROSPECT_PACK.getMinRating(),
                    CampaignEconomy.ERA_PROSPECT_PACK.getMaxRating()
            );
            if (packPool.isEmpty()) {
                continue;
            }
            List<President> owned = account.getOwnedPresidentsForTournament(tournament);
            double partialStrength = owned.isEmpty()
                    ? 0.0
                    : calculateDeckStrength(new ArrayList<President>(owned.subList(0, Math.min(10, owned.size()))));
            double score = (owned.size() * 10.0) + partialStrength;
            if (best == null || score > bestScore) {
                best = tournament;
                bestScore = score;
            }
        }
        return best;
    }

    private List<President> filterCardsByRating(List<President> cards, double minRating, double maxRating) {
        ArrayList<President> eligible = new ArrayList<President>();
        if (cards == null) {
            return eligible;
        }
        for (President president : cards) {
            if (president == null) {
                continue;
            }
            double rating = president.getAv();
            if (rating >= minRating && rating <= maxRating) {
                eligible.add(president);
            }
        }
        return eligible;
    }

    private List<President> getTournamentCardPool(
            CampaignTournament tournament, double minRating, double maxRating
    ) {
        String key = tournament.getId() + "/" + minRating + "/" + maxRating;
        return tournamentPools.computeIfAbsent(key, unused ->
                filterCardsByRating(ordered(rules.getPresidentsForTournament(tournament)), minRating, maxRating));
    }

    private static List<President> bestTournamentDeck(List<President> eligibleOwned) {
        List<President> sorted = eligibleOwned; // Membership lists are kept in deck order.
        int count = Math.min(CampaignTournament.REQUIRED_TOURNAMENT_CARDS, sorted.size());
        return new ArrayList<President>(sorted.subList(0, count));
    }

    private static Comparator<President> presidentAverageComparator() {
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

    private static double calculateDeckStrength(List<President> presidents) {
        if (presidents == null || presidents.isEmpty()) {
            return 0.0;
        }

        ArrayList<President> sorted = new ArrayList<President>(presidents);
        Collections.sort(sorted, presidentAverageComparator());

        double topFiveAverage = averagePresidentRating(sorted, Math.min(5, sorted.size()));
        double fullDeckAverage = averagePresidentRating(sorted, Math.min(10, sorted.size()));
        return (0.30 * topFiveAverage) + (0.70 * fullDeckAverage);
    }

    private static double averagePresidentRating(List<President> presidents, int count) {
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

    private static double estimateQuickPlayWinProbability(
            double activeDeckStrength, double playerSkill, String difficulty
    ) {
        String normalizedDifficulty = CampaignEconomy.normalizeMatchDifficulty(difficulty);
        double sixtyPercentDeck;
        double deckSlope;

        if ("Easy".equals(normalizedDifficulty)) {
            sixtyPercentDeck = 3.00;
            deckSlope = 1.35;
        } else if ("Hard".equals(normalizedDifficulty)) {
            sixtyPercentDeck = 7.00;
            deckSlope = 1.20;
        } else {
            sixtyPercentDeck = 4.50;
            deckSlope = 1.45;
        }

        double skillAdjustment = 3.25 * (playerSkill - CampaignEconomy.PLAYER_SIM_AI_DIFFICULTY);
        double logit = logit(0.60) + deckSlope * (activeDeckStrength - sixtyPercentDeck)
                + skillAdjustment;
        return CampaignEconomy.clamp(logistic(logit), 0.01, 0.99);
    }

    private double estimateLeagueWinProbability(
            double leagueDeckStrength, double playerSkill, CampaignLeagueDivision division
    ) {
        double cpuAi = division == null
                ? CampaignEconomy.MEDIUM_CPU_AI_DIFFICULTY
                : division.getCpuAiDifficulty();

        // Maps D5 around 3.0, D3 around 4.3, D1 around 7.0 for a 60% win point.
        double sixtyPercentDeck = 3.0 + ((cpuAi - 0.50) / 0.30) * 4.0;
        sixtyPercentDeck = CampaignEconomy.clamp(sixtyPercentDeck, 3.0, 7.0);
        double skillAdjustment = 3.00 * (playerSkill - CampaignEconomy.PLAYER_SIM_AI_DIFFICULTY);
        double logit = logit(0.60) + 1.25 * (leagueDeckStrength - sixtyPercentDeck)
                + skillAdjustment + leagueOddsOffset;
        return CampaignEconomy.clamp(logistic(logit), 0.01, 0.99);
    }

    private static double estimateTournamentRoundWinProbability(
            double tournamentDeckStrength, double playerSkill, int round
    ) {
        double sixtyPercentDeck;
        double deckSlope;
        if (round == 1) {
            sixtyPercentDeck = 3.25;
            deckSlope = 1.45;
        } else if (round == 2) {
            sixtyPercentDeck = 3.80;
            deckSlope = 1.35;
        } else {
            sixtyPercentDeck = 4.50;
            deckSlope = 1.25;
        }

        double skillAdjustment = 2.25 * (playerSkill - CampaignEconomy.PLAYER_SIM_AI_DIFFICULTY);
        double logit = logit(0.60) + deckSlope * (tournamentDeckStrength - sixtyPercentDeck)
                + skillAdjustment;
        return CampaignEconomy.clamp(logistic(logit), 0.01, 0.99);
    }

    private static double logistic(double x) {
        return 1.0 / (1.0 + Math.exp(-x));
    }

    private static double logit(double p) {
        return Math.log(p / (1.0 - p));
    }

    private static int hoursToGames(int hour) {
        return hour * GAMES_PER_HOUR;
    }

    private void printHeader() {
        System.out.println("MIXED-MODE + PACK ECONOMY SIMULATOR");
        System.out.println("v16 | Mode, pack and Sets strategy comparison");
        System.out.println("Prospect price study margin: " + prospectMargin);
        System.out.println("Store purchase limit per game: " + visitLimit + " | League log-odds offset: " + leagueOddsOffset);
        System.out.println("Runs per strategy: " + simCount);
        System.out.println("Max hours: " + maxHours
                + " | Minutes/game: " + MINUTES_PER_GAME
                + " | Games/hour: " + GAMES_PER_HOUR);
        System.out.println("Sittings: " + SITTING_HOURS + "h / " + SITTING_GAMES
                + " games; fresh tournament rotation at each sitting start");
        System.out.println("Active tournaments per sitting: "
                + ACTIVE_ERA_TOURNAMENTS_PER_SITTING + " era + "
                + ACTIVE_TAG_TOURNAMENTS_PER_SITTING + " tag");
        System.out.println("Pack buying: adaptive budget-bucket target mixes by strategy");
        System.out.println("Duplicate policy: " + policy + " | Suite: " + suite + " | Master seed: " + seed);
        System.out.println("Reveal sale rates: store "
                + formatPercent(CampaignEconomy.STORE_DUPLICATE_SALE_PERCENT)
                + ", tournament " + formatPercent(CampaignEconomy.TOURNAMENT_DUPLICATE_SALE_PERCENT)
                + ", league " + formatPercent(CampaignEconomy.LEAGUE_DUPLICATE_SALE_PERCENT)
                + ", Sets " + formatPercent(catalog.setSaleRate));
        System.out.println("Hypothetical sale-rate override limited to scoped exchanges: " + catalog.scopedOnly);
        System.out.println("Tournament entry threshold: strategy-specific, default 4.25 TDeck");
        System.out.println();
        System.out.println("STRATEGIES");
        for (CampaignEconomyStrategy strategy : strategies) {
            System.out.println("  - " + strategy.describe());
        }
        System.out.println();
    }

    private void printCheckpointTable() {
        System.out.println("MIXED-MODE CHECKPOINT SUMMARY");
        System.out.println("Values are averages. Total Value = unique collection value + liquid PC.");
        System.out.println("Hour | Strategy | Cards | CollVal | PC | TotalVal | Active | BestT | Std | Fill | Star | Elite | Pros | QP G | Lg G | Tn G | FB G | Titles");
        System.out.println("------------------------------------------------------------------------------------------------------------------------------------------------------");

        for (int hour : CHECKPOINT_HOURS) {
            if (hour > maxHours) break;
            for (CampaignEconomyStrategy strategy : strategies) {
                StrategyAggregate aggregate = strategyAggregates.get(strategy.getName());
                CheckpointAggregate checkpoint = aggregate.getCheckpoint(hour);
                if (checkpoint != null && checkpoint.snapshots > 0) {
                    System.out.println(checkpoint.format(strategy.getName(), hour));
                }
            }
            System.out.println();
        }
    }

    private void printFinalComparisonTable() {
        System.out.println("FINAL STRATEGY COMPARISON");
        System.out.println("Strategy | Cards | CollVal | PC | TotalVal | vs QP | Active | BestT | Std | Fill | Star | Elite | Pros | QP G | Lg G | Tn G | Titles | Lg Seas");
        System.out.println("------------------------------------------------------------------------------------------------------------------------------------------------------");

        double qpTotalValue = 0.0;
        StrategyAggregate qpAggregate = strategyAggregates.get(CampaignEconomyStrategy.quickPlayOnly().getName());
        if (qpAggregate != null) {
            qpTotalValue = qpAggregate.finalAggregate.getAvgTotalValue();
        }

        for (CampaignEconomyStrategy strategy : strategies) {
            StrategyAggregate aggregate = strategyAggregates.get(strategy.getName());
            System.out.println(aggregate.finalAggregate.formatFinal(strategy.getName(), qpTotalValue));
        }
        System.out.println();
    }

    private void printModeUseAuditTable() {
        System.out.println("MODE USE AUDIT");
        System.out.println("Use this to check whether mixed strategies actually played the intended modes.");
        System.out.println("Strategy | Total G | QP% | League% | Tourn% | Fallback% | Tourn Att | Tourn G/Att | Titles/Att | Souvenirs | Champs | League Cards");
        System.out.println("----------------------------------------------------------------------------------------------------------------");

        for (CampaignEconomyStrategy strategy : strategies) {
            StrategyAggregate aggregate = strategyAggregates.get(strategy.getName());
            System.out.println(aggregate.finalAggregate.formatModeAudit(strategy.getName()));
        }
    }


    private void printPackUseAuditTable() {
        System.out.println();
        System.out.println("PACK USE AUDIT");
        System.out.println("Pack mixes use dynamic budget buckets. Percent columns show actual paid spend share.");
        System.out.println("Strategy | PaidSpend | Std# | Fill# | Star# | Elite# | Pros# | Std% | Fill% | Star% | Elite% | Pros%");
        System.out.println("----------------------------------------------------------------------------------------------------------------");

        for (CampaignEconomyStrategy strategy : strategies) {
            StrategyAggregate aggregate = strategyAggregates.get(strategy.getName());
            System.out.println(aggregate.finalAggregate.formatPackAudit(strategy.getName()));
        }
    }

    private static String formatOne(double value) {
        return String.format(Locale.US, "%.1f", value);
    }

    private static String formatTwo(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private static String formatPercent(double value) {
        return String.format(Locale.US, "%.1f%%", value * 100.0);
    }

    private static String formatPc(double value) {
        return String.format(Locale.US, "%.1fk", value / 1000.0);
    }

    private static String formatRatio(double numerator, double denominator) {
        if (denominator <= 0.0) {
            return "-";
        }
        return String.format(Locale.US, "%.0f%%", (numerator / denominator) * 100.0);
    }

    private void emitSample(int hour, SimAccount a, CampaignEconomyStrategy strategy) {
        CampaignSimInventory i = a.inventory;
        System.out.printf(Locale.ROOT, "SAMPLE,%d,%s,%s,%d,%d,%d,%.0f,%d,%.3f,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",
                runIndex, policy, studyPacks.containsKey(suite) ? suite : strategy.getName(), hour,
                a.getTotalGames(), a.getCollectionSize(), a.getCollectionValue(), a.pc, a.getActiveDeckStrength(),
                a.stats.quickPlayGames, a.stats.leagueGames, a.stats.tournamentGames, a.stats.tournamentTitles,
                a.firstTitle, a.firstSeason, i.exchanges, i.administrations, i.held, i.sold, i.salePC,
                i.bonusPC, a.stats.totalPaidPackSpend, a.tournamentTitleIds.size(), a.cappedVisits, a.qpWins, a.leagueWins,
                a.tournamentWins, a.firstEligible, a.firstStrong, a.firstHalf, a.firstNearFull);
    }

    private double matureCashCeiling(CampaignPack pack) {
        return pool(pack).stream().mapToDouble(card -> Math.max(CampaignEconomy.getStoreDuplicateSaleValue(card),
                catalog.plannedReturn.getOrDefault(card, 0.0))).average().getAsDouble()
                * Math.min(pack.cardCount(), pool(pack).size());
    }

    private int studyPrice(CampaignPack pack) {
        return studyPrices.getOrDefault(pack, pack.getCost());
    }

    private int paidPrice(SimAccount account, CampaignEconomyStrategy.PackTarget target) {
        if (target == CampaignEconomyStrategy.PackTarget.PROSPECT) {
            CampaignPack pack = prospectPacks.get(selectBestProspectPackTournament(account));
            if (pack != null) return studyPrice(pack);
        }
        return getPackDefinition(target).getCostPC();
    }

    private void addStudyPack(String name, CampaignPack pack) {
        if (pack != null && pack.hasEligibleCards()) studyPacks.put(name, pack);
    }

    private void buildStudyPacks() {
        addStudyPack("Standard", rules.getStandardPack());
        addStudyPack("Filler", rules.getFillerPack());
        addStudyPack("Star", rules.getStarPack());
        addStudyPack("Elite", rules.getElitePack());
        addStudyPack("Trail", rules.getCampaignTrailPack());
        for (CampaignTournament t : rules.getAllTournaments()) {
            boolean tag = t.isTagTournament();
            String name = (tag ? "Tag " : "Era ") + t.getScopeName();
            addStudyPack(name, tag ? rules.getTagProspectPack(t) : rules.getEraProspectPack(t));
            rotatingPacks.put(name, t);
            CampaignPack pack = studyPacks.get(name);
            if (pack != null) {
                prospectPacks.put(t, pack);
                double ceiling = matureCashCeiling(pack);
                if (prospectMargin > 0 && ceiling >= pack.getCost())
                    studyPrices.put(pack, (int)(5000 * Math.ceil(ceiling / (1 - prospectMargin) / 5000)));
            }
        }
        for (String state : rules.getAvailableStatePackStates())
            addStudyPack("State " + state, rules.getStateCampaignTrailPack(state));
        for (String ideology : rules.getAvailableIdeologyPackIdeologies())
            addStudyPack("Ideology " + ideology, rules.getIdeologyStarPack(ideology));
    }

    /** Start from actual starter pulls plus a specified total wallet. No match income or credit. */
    private void testWallets() {
        long bankroll = Long.getLong("campaign.sim.wallet", 500000L);
        int limit = Integer.getInteger("campaign.sim.packLimit", 100);
        if (bankroll < 0 || limit <= 0) throw new IllegalArgumentException("Invalid wallet settings");
        for (Map.Entry<String,CampaignPack> entry : studyPacks.entrySet()) {
            CampaignPack study = entry.getValue();
            Random seeds = new Random(seed);
            for (int run = 1; run <= simCount; run++) {
                CampaignSimInventory inv = new CampaignSimInventory(catalog, policy, card -> {});
                Random rng = new Random(seeds.nextLong());
                for (CampaignPack starter : starters)
                    inv.open(pool(starter), starter.cardCount(), CampaignEconomy.STORE_DUPLICATE_SALE_PERCENT, rng, false);
                long cash = bankroll;
                int bought = 0;
                while (cash >= studyPrice(study) && bought < limit) {
                    cash -= studyPrice(study);
                    cash += inv.open(pool(study), study.cardCount(), CampaignEconomy.STORE_DUPLICATE_SALE_PERCENT, rng, true);
                    bought++;
                }
                System.out.printf(Locale.ROOT, "WALLET,%s,%s,%d,%d,%d,%d,%d,%d,%d,%d%n", policy,
                        entry.getKey(), run, bankroll, bought, cash, inv.owned.size(), inv.exchanges, inv.administrations, inv.bonusPC);
            }
        }
    }

    /** Independent shopping visits from a real simulated progression checkpoint.
     * Copy only permanent ownership. Start with the same bankroll and disable one-time payouts.
     */
    private void branchWallets(SimAccount account, int hour) {
        for (String name : java.util.Arrays.asList("Standard", "Filler", "Era Cold War Era",
                "Tag Vice President", "Tag Failed Nominee")) {
            CampaignPack pack = studyPacks.get(name);
            if (pack == null) continue;
            CampaignSimInventory inv = new CampaignSimInventory(catalog, policy, card -> {});
            inv.owned.addAll(account.inventory.owned);
            for (int i = 0; i < catalog.sets.size(); i++)
                if (catalog.sets.get(i).isAdministration()) inv.claimed.set(i);
            long start = Long.getLong("campaign.sim.wallet", 500000L);
            long cash = start;
            int bought = 0;
            Random rng = new Random(seed + 1009L * runIndex + hour);
            while (cash >= studyPrice(pack) && bought < 100) {
                cash -= studyPrice(pack);
                cash += inv.open(pool(pack), pack.cardCount(), CampaignEconomy.STORE_DUPLICATE_SALE_PERCENT, rng, true);
                bought++;
            }
            System.out.printf(Locale.ROOT, "BRANCH,%s,%s,%d,%d,%d,%d,%d,%d%n",
                    policy, name, runIndex, hour, start, bought, cash, account.getCollectionSize());
        }
    }

    /**
     * Full ownership and repeated purchases. Route a paid duplicate to either of two
     * repeatable Sets or sell it at reveal. Sell all reward duplicates immediately.
     * This gives the expected gross PC per pack before finite-batch leftovers.
     */
    private void auditRecipePairs() {
        List<CampaignSet> recipes = new ArrayList<>();
        Map<CampaignSet, Double> payoffs = new HashMap<>();
        for (CampaignSet set : catalog.sets) {
            if (!set.isAdministration()) {
                recipes.add(set);
                payoffs.put(set, catalog.returnPerCopy(set));
            }
        }

        System.out.println("PAIR_COLUMNS,pack,price,oneRecipePC,twoRecipePC,recipe1,recipe2");
        for (Map.Entry<String, CampaignPack> entry : studyPacks.entrySet()) {
            CampaignPack pack = entry.getValue();
            List<President> cards = pool(pack);
            double[][] returns = new double[recipes.size()][cards.size()];
            for (int i = 0; i < recipes.size(); i++) {
                CampaignSet recipe = recipes.get(i);
                Set<President> eligible = new HashSet<>(recipe.getEligibleInputs());
                for (int j = 0; j < cards.size(); j++) {
                    President card = cards.get(j);
                    double sale = CampaignEconomy.getStoreDuplicateSaleValue(card);
                    returns[i][j] = eligible.contains(card) ? Math.max(sale, payoffs.get(recipe)) : sale;
                }
            }

            double drawProbability = (double) Math.min(pack.cardCount(), cards.size()) / cards.size();
            double bestSingle = 0;
            double bestPair = -1;
            String first = "", second = "";
            for (int i = 0; i < recipes.size(); i++) {
                for (int j = 0; j <= i; j++) {
                    double sum = 0;
                    for (int k = 0; k < cards.size(); k++) {
                        sum += Math.max(returns[i][k], returns[j][k]);
                    }
                    double expected = sum * drawProbability;
                    if (i == j) bestSingle = Math.max(bestSingle, expected);
                    if (expected > bestPair) {
                        bestPair = expected;
                        first = recipes.get(i).getName();
                        second = recipes.get(j).getName();
                    }
                }
            }
            System.out.printf(Locale.ROOT, "PAIR,%s,%d,%.2f,%.2f,%s,%s%n",
                    entry.getKey(), studyPrice(pack), bestSingle, bestPair, first, second);
        }
    }

    /** Mature collection stress test. Exclude finite administration payouts. Reinvest no proceeds. */
    private void auditPacks() {
        final int packsPerBatch = 250;
        for (Map.Entry<String,CampaignPack> entry : studyPacks.entrySet()) {
            CampaignPack study = entry.getValue();
            List<President> pool = pool(study);
            double maturityCeiling = matureCashCeiling(study);
            double bestSimple = pool.stream().mapToInt(CampaignEconomy::getStoreDuplicateSaleValue).average().getAsDouble();
            String bestRecipe = "Quicksell";
            for (CampaignSet set : catalog.sets) {
                if (set.isAdministration()) continue;
                double exchange = catalog.returnPerCopy(set);
                Set<President> eligible = new HashSet<>(set.getEligibleInputs());
                double mean = pool.stream().mapToDouble(card -> eligible.contains(card)
                        ? Math.max(exchange, CampaignEconomy.getStoreDuplicateSaleValue(card))
                        : CampaignEconomy.getStoreDuplicateSaleValue(card)).average().getAsDouble();
                if (mean > bestSimple) {
                    bestSimple = mean;
                    bestRecipe = set.getName();
                }
            }
            System.out.printf(Locale.ROOT, "CEILING,%s,%d,%.2f,%.2f,%s%n", entry.getKey(), studyPrice(study),
                    maturityCeiling, bestSimple * Math.min(pool.size(), study.cardCount()), bestRecipe);
            Random seeds = new Random(seed);
            for (int run = 1; run <= simCount; run++) {
                CampaignSimInventory inv = new CampaignSimInventory(catalog, policy, card -> {});
                inv.owned.addAll(allPresidents);
                Random rng = new Random(seeds.nextLong());
                long cash = 0;
                for (int n = 0; n < packsPerBatch; n++)
                    cash += inv.open(pool, study.cardCount(), CampaignEconomy.STORE_DUPLICATE_SALE_PERCENT, rng, true);
                System.out.printf(Locale.ROOT, "AUDIT,%s,%s,%d,%d,%d,%d,%d,%d,%d,%d%n", policy,
                        entry.getKey(), run, pool.size(), packsPerBatch, studyPrice(study), cash,
                        inv.exchanges, inv.held, inv.bonusPC);
            }
        }
    }

    private static final class TournamentChoice {
        private final CampaignTournament tournament;
        private final List<President> tournamentDeck;
        private final double tournamentDeckStrength;

        private TournamentChoice(
                CampaignTournament tournament, List<President> tournamentDeck,
                double tournamentDeckStrength
        ) {
            this.tournament = tournament;
            this.tournamentDeck = tournamentDeck;
            this.tournamentDeckStrength = tournamentDeckStrength;

            if (this.tournamentDeck == null || this.tournamentDeck.isEmpty()) {
                throw new IllegalArgumentException("Tournament deck cannot be empty.");
            }
        }
    }

    private static final class SimStats {
        private int totalGames;
        private int quickPlayGames;
        private int leagueGames;
        private int tournamentGames;
        private int fallbackQuickPlayGames;
        private int leagueSeasonsCompleted;
        private int leagueRewardCards;
        private int tournamentAttempts;
        private int tournamentRoundWins;
        private int tournamentTitles;
        private int tournamentSouvenirCards;
        private int tournamentChampionCards;

        private int totalPaidPackSpend;
        private int standardPacksOpened;
        private int fillerPacksOpened;
        private int starPacksOpened;
        private int elitePacksOpened;
        private int prospectPacksOpened;
        private int standardPackSpend;
        private int fillerPackSpend;
        private int starPackSpend;
        private int elitePackSpend;
        private int prospectPackSpend;

        private void recordPaidPack(CampaignEconomyStrategy.PackTarget target, int costPC) {
            totalPaidPackSpend += Math.max(0, costPC);
            if (target == CampaignEconomyStrategy.PackTarget.FILLER) {
                fillerPacksOpened++;
                fillerPackSpend += costPC;
            } else if (target == CampaignEconomyStrategy.PackTarget.STAR) {
                starPacksOpened++;
                starPackSpend += costPC;
            } else if (target == CampaignEconomyStrategy.PackTarget.ELITE) {
                elitePacksOpened++;
                elitePackSpend += costPC;
            } else if (target == CampaignEconomyStrategy.PackTarget.PROSPECT) {
                prospectPacksOpened++;
                prospectPackSpend += costPC;
            } else {
                standardPacksOpened++;
                standardPackSpend += costPC;
            }
        }

        private int getPaidPackSpend(CampaignEconomyStrategy.PackTarget target) {
            if (target == CampaignEconomyStrategy.PackTarget.FILLER) {
                return fillerPackSpend;
            }
            if (target == CampaignEconomyStrategy.PackTarget.STAR) {
                return starPackSpend;
            }
            if (target == CampaignEconomyStrategy.PackTarget.ELITE) {
                return elitePackSpend;
            }
            if (target == CampaignEconomyStrategy.PackTarget.PROSPECT) {
                return prospectPackSpend;
            }
            return standardPackSpend;
        }
    }

    private final class SimAccount {
        private int pc;
        private final CampaignSimInventory inventory;
        private final Map<CampaignTournament,List<President>> scoped = new HashMap<>();
        private int firstTitle, firstSeason, cappedVisits, qpWins, leagueWins, tournamentWins;
        private int firstEligible = -1, firstStrong = -1, firstHalf = -1, firstNearFull = -1;
        private final List<President> activeDeck;
        private final HashSet<String> tournamentTitleIds;
        private final SimStats stats;
        private List<CampaignTournament> activeTournaments;
        private int rotationSittingIndex;
        private CampaignLeagueDivision activeLeagueDivision;
        private int activeLeagueGames;
        private int activeLeagueWins;

        private SimAccount() {
            this.pc = CampaignEconomy.STARTING_POLITICAL_CAPITAL;
            this.inventory = new CampaignSimInventory(catalog, policy, this::indexCard);
            this.activeDeck = new ArrayList<President>();
            this.tournamentTitleIds = new HashSet<String>();
            this.stats = new SimStats();
            this.activeTournaments = new ArrayList<CampaignTournament>();
            this.rotationSittingIndex = -1;
            this.activeLeagueDivision = null;
            this.activeLeagueGames = 0;
            this.activeLeagueWins = 0;
        }

        private int getTotalGames() {
            return stats.totalGames;
        }

        private void addPC(int amount) {
            if (amount > 0) {
                pc += amount;
            }
        }

        private void openRewardCards(
                List<President> eligibleRewardCards, int cardCount,
                double duplicateSalePercent, Random rng
        ) {
            pc = Math.toIntExact(pc + inventory.open(eligibleRewardCards, cardCount, duplicateSalePercent, rng, true));
        }

        private void indexCard(President card) {
            insertSorted(activeDeck, card);
            if (activeDeck.size() > 10) activeDeck.remove(10);
            if (firstStrong < 0 && activeDeck.size() == 10 && getActiveDeckStrength() >= 7.0) firstStrong = getTotalGames();
            if (firstHalf < 0 && getCollectionSize() >= allPresidents.size() * 0.50) firstHalf = getTotalGames();
            if (firstNearFull < 0 && getCollectionSize() >= allPresidents.size() * 0.90) firstNearFull = getTotalGames();
            for (CampaignTournament t : memberships.get(card)) {
                List<President> cards = scoped.computeIfAbsent(t, k -> new ArrayList<>());
                insertSorted(cards, card);
                if (firstEligible < 0 && cards.size() >= CampaignTournament.REQUIRED_TOURNAMENT_CARDS)
                    firstEligible = getTotalGames();
            }
        }

        private void insertSorted(List<President> cards, President card) {
            int index = Collections.binarySearch(cards, card, presidentAverageComparator());
            cards.add(index < 0 ? -index - 1 : index, card);
        }

        private void refreshTournamentRotationIfNeeded(
                Random rng,
                List<CampaignTournament> eraTournaments,
                List<CampaignTournament> tagTournaments,
                boolean force
        ) {
            int sittingIndex = Math.max(0, stats.totalGames / SITTING_GAMES);
            if (!force && sittingIndex == rotationSittingIndex) {
                return;
            }
            rotationSittingIndex = sittingIndex;
            activeTournaments = new ArrayList<CampaignTournament>();
            int start = rng.nextInt(eraTournaments.size());
            for (int i = 0; i < Math.min(eraTournaments.size(), ACTIVE_ERA_TOURNAMENTS_PER_SITTING); i++)
                activeTournaments.add(eraTournaments.get((start + i) % eraTournaments.size()));
            activeTournaments.addAll(pickRandomTournaments(
                    tagTournaments, ACTIVE_TAG_TOURNAMENTS_PER_SITTING, rng
            ));
        }

        private List<CampaignTournament> getActiveTournaments() {
            return new ArrayList<CampaignTournament>(activeTournaments);
        }

        private List<President> getOwnedPresidentsForTournament(CampaignTournament tournament) {
            return scoped.getOrDefault(tournament, Collections.emptyList());
        }

        private boolean hasTournamentTitle(CampaignTournament tournament) {
            return tournament != null && tournamentTitleIds.contains(tournament.getId());
        }

        private void recordTournamentTitle(CampaignTournament tournament) {
            if (tournament != null) {
                tournamentTitleIds.add(tournament.getId());
            }
        }

        private void startLeagueSeason(CampaignLeagueDivision division) {
            activeLeagueDivision = division;
            activeLeagueGames = 0;
            activeLeagueWins = 0;
        }

        private void recordLeagueGame(boolean won, CampaignLeagueDivision division) {
            if (activeLeagueDivision == null) {
                startLeagueSeason(division);
            }
            activeLeagueGames++;
            if (won) {
                activeLeagueWins++;
            }
        }

        private boolean isLeagueSeasonComplete() {
            return activeLeagueDivision != null
                    && activeLeagueGames >= activeLeagueDivision.getSeasonLength();
        }

        private CampaignLeagueDivision getActiveLeagueDivision() {
            return activeLeagueDivision;
        }

        private int getActiveLeagueSeasonWins() {
            return activeLeagueWins;
        }

        private void clearLeagueSeason() {
            activeLeagueDivision = null;
            activeLeagueGames = 0;
            activeLeagueWins = 0;
        }

        private int getCollectionSize() {
            return inventory.owned.size();
        }

        private double getCollectionValue() {
            return inventory.ownedValue;
        }

        private int getPc() {
            return pc;
        }

        private double getTotalAccountValue() {
            return getCollectionValue() + pc;
        }

        private double getActiveDeckStrength() {
            return calculateDeckStrength(activeDeck);
        }

        private double getLeagueDeckStrength() {
            // League uses the full owned collection in the live backend. For this
            // high-level economy sim we anchor win odds to the best usable roster,
            // with a small breadth bonus so larger collections are not ignored.
            double breadthBonus = Math.min(0.35, getCollectionSize() / 600.0);
            return getActiveDeckStrength() + breadthBonus;
        }

        private double getBestAnyTournamentDeckStrength(
                List<CampaignTournament> eraTournaments, List<CampaignTournament> tagTournaments
        ) {
            double best = 0.0;
            best = Math.max(best, getBestTournamentDeckStrengthFromList(eraTournaments));
            best = Math.max(best, getBestTournamentDeckStrengthFromList(tagTournaments));
            return best;
        }

        private double getBestActiveTournamentDeckStrength() {
            return getBestTournamentDeckStrengthFromList(activeTournaments);
        }

        private double getBestTournamentDeckStrengthFromList(List<CampaignTournament> tournaments) {
            double best = 0.0;
            if (tournaments == null) {
                return best;
            }
            for (CampaignTournament tournament : tournaments) {
                List<President> owned = getOwnedPresidentsForTournament(tournament);
                if (owned.size() < CampaignTournament.REQUIRED_TOURNAMENT_CARDS) {
                    continue;
                }
                best = Math.max(best, calculateDeckStrength(bestTournamentDeck(owned)));
            }
            return best;
        }
    }

    private static List<CampaignTournament> pickRandomTournaments(
            List<CampaignTournament> tournaments, int count, Random rng
    ) {
        ArrayList<CampaignTournament> shuffled = new ArrayList<CampaignTournament>();
        if (tournaments != null) {
            shuffled.addAll(tournaments);
        }
        Collections.shuffle(shuffled, rng);
        int resultSize = Math.min(Math.max(0, count), shuffled.size());
        return new ArrayList<CampaignTournament>(shuffled.subList(0, resultSize));
    }

    private final class StrategyAggregate {
        private final CampaignEconomyStrategy strategy;
        private final Map<Integer, CheckpointAggregate> checkpoints;
        private final CheckpointAggregate finalAggregate;

        private StrategyAggregate(CampaignEconomyStrategy strategy) {
            this.strategy = strategy;
            this.checkpoints = new HashMap<Integer, CheckpointAggregate>();
            for (int hour : CHECKPOINT_HOURS) {
                checkpoints.put(hour, new CheckpointAggregate());
            }
            this.finalAggregate = new CheckpointAggregate();
        }

        private CheckpointAggregate getCheckpoint(int hour) {
            return checkpoints.get(hour);
        }

        private void recordCheckpoint(
                int hour, SimAccount account, CampaignEconomyStrategy strategy
        ) {
            CheckpointAggregate aggregate = checkpoints.get(hour);
            if (aggregate != null) {
                aggregate.record(account, strategy);
                if (emitSamples) emitSample(hour, account, strategy);
                if ("branch".equals(suite) && (hour == 20 || hour == 50 || hour == 100))
                    branchWallets(account, hour);
            }
        }

        private void recordFinal(SimAccount account, CampaignEconomyStrategy strategy) {
            finalAggregate.record(account, strategy);
        }
    }

    private final class CheckpointAggregate {
        private int snapshots;
        private double exchanges, admins, held, salePC, bonuses;
        private double totalCards;
        private double totalCollectionValue;
        private double totalPc;
        private double totalAccountValue;
        private double totalActiveDeckStrength;
        private double totalBestAnyTournamentDeckStrength;
        private double totalBestActiveTournamentDeckStrength;
        private double totalStandardPacks;
        private double totalFillerPacks;
        private double totalStarPacks;
        private double totalElitePacks;
        private double totalProspectPacks;
        private double totalPaidPackSpend;
        private double totalStandardPackSpend;
        private double totalFillerPackSpend;
        private double totalStarPackSpend;
        private double totalElitePackSpend;
        private double totalProspectPackSpend;
        private double totalGames;
        private double totalQuickPlayGames;
        private double totalLeagueGames;
        private double totalTournamentGames;
        private double totalFallbackGames;
        private double totalTournamentAttempts;
        private double totalTournamentTitles;
        private double totalTournamentRoundWins;
        private double totalLeagueSeasons;
        private double totalTournamentSouvenirCards;
        private double totalTournamentChampionCards;
        private double totalLeagueRewardCards;

        private void record(SimAccount account, CampaignEconomyStrategy strategy) {
            snapshots++;
            exchanges += account.inventory.exchanges;
            admins += account.inventory.administrations;
            held += account.inventory.held;
            salePC += account.inventory.salePC;
            bonuses += account.inventory.bonusPC;
            totalCards += account.getCollectionSize();
            totalCollectionValue += account.getCollectionValue();
            totalPc += account.getPc();
            totalAccountValue += account.getTotalAccountValue();
            totalActiveDeckStrength += account.getActiveDeckStrength();
            totalBestAnyTournamentDeckStrength += account.getBestAnyTournamentDeckStrength(
                    eraTournaments, tagTournaments
            );
            totalBestActiveTournamentDeckStrength += account.getBestActiveTournamentDeckStrength();
            totalStandardPacks += account.stats.standardPacksOpened;
            totalFillerPacks += account.stats.fillerPacksOpened;
            totalStarPacks += account.stats.starPacksOpened;
            totalElitePacks += account.stats.elitePacksOpened;
            totalProspectPacks += account.stats.prospectPacksOpened;
            totalPaidPackSpend += account.stats.totalPaidPackSpend;
            totalStandardPackSpend += account.stats.standardPackSpend;
            totalFillerPackSpend += account.stats.fillerPackSpend;
            totalStarPackSpend += account.stats.starPackSpend;
            totalElitePackSpend += account.stats.elitePackSpend;
            totalProspectPackSpend += account.stats.prospectPackSpend;
            totalGames += account.stats.totalGames;
            totalQuickPlayGames += account.stats.quickPlayGames;
            totalLeagueGames += account.stats.leagueGames;
            totalTournamentGames += account.stats.tournamentGames;
            totalFallbackGames += account.stats.fallbackQuickPlayGames;
            totalTournamentAttempts += account.stats.tournamentAttempts;
            totalTournamentTitles += account.stats.tournamentTitles;
            totalTournamentRoundWins += account.stats.tournamentRoundWins;
            totalLeagueSeasons += account.stats.leagueSeasonsCompleted;
            totalTournamentSouvenirCards += account.stats.tournamentSouvenirCards;
            totalTournamentChampionCards += account.stats.tournamentChampionCards;
            totalLeagueRewardCards += account.stats.leagueRewardCards;

            if (strategy == null) {
                throw new IllegalStateException("Strategy cannot be null.");
            }
        }

        private double avg(double total) {
            return snapshots == 0 ? 0.0 : total / snapshots;
        }

        private double getAvgTotalValue() {
            return avg(totalAccountValue);
        }

        private String format(String strategyName, int hour) {
            return String.format(
                    Locale.US,
                    "%4d | %-24s | %5.1f | %7s | %6s | %8s | %6.2f | %5.2f | %4.0f | %4.0f | %4.0f | %5.0f | %4.0f | %4.0f | %4.0f | %4.0f | %4.0f | %6.1f",
                    hour,
                    shortName(strategyName),
                    avg(totalCards),
                    formatPc(avg(totalCollectionValue)),
                    formatPc(avg(totalPc)),
                    formatPc(avg(totalAccountValue)),
                    avg(totalActiveDeckStrength),
                    avg(totalBestActiveTournamentDeckStrength),
                    avg(totalStandardPacks),
                    avg(totalFillerPacks),
                    avg(totalStarPacks),
                    avg(totalElitePacks),
                    avg(totalProspectPacks),
                    avg(totalQuickPlayGames),
                    avg(totalLeagueGames),
                    avg(totalTournamentGames),
                    avg(totalFallbackGames),
                    avg(totalTournamentTitles)
            );
        }

        private String formatFinal(String strategyName, double qpTotalValue) {
            return String.format(
                    Locale.US,
                    "%-24s | %5.1f | %7s | %6s | %8s | %5s | %6.2f | %5.2f | %4.0f | %4.0f | %4.0f | %5.0f | %4.0f | %4.0f | %4.0f | %4.0f | %6.1f | %7.1f",
                    shortName(strategyName),
                    avg(totalCards),
                    formatPc(avg(totalCollectionValue)),
                    formatPc(avg(totalPc)),
                    formatPc(avg(totalAccountValue)),
                    formatRatio(avg(totalAccountValue), qpTotalValue),
                    avg(totalActiveDeckStrength),
                    avg(totalBestActiveTournamentDeckStrength),
                    avg(totalStandardPacks),
                    avg(totalFillerPacks),
                    avg(totalStarPacks),
                    avg(totalElitePacks),
                    avg(totalProspectPacks),
                    avg(totalQuickPlayGames),
                    avg(totalLeagueGames),
                    avg(totalTournamentGames),
                    avg(totalTournamentTitles),
                    avg(totalLeagueSeasons)
            );
        }

        private String formatModeAudit(String strategyName) {
            double games = avg(totalGames);
            double qpg = avg(totalQuickPlayGames);
            double lgg = avg(totalLeagueGames);
            double tng = avg(totalTournamentGames);
            double fbg = avg(totalFallbackGames);
            double attempts = avg(totalTournamentAttempts);
            double titles = avg(totalTournamentTitles);
            return String.format(
                    Locale.US,
                    "%-24s | %7.1f | %4s | %7s | %6s | %9s | %9.1f | %10.2f | %10s | %9.1f | %6.1f | %12.1f",
                    shortName(strategyName),
                    games,
                    formatPercent(games == 0.0 ? 0.0 : qpg / games),
                    formatPercent(games == 0.0 ? 0.0 : lgg / games),
                    formatPercent(games == 0.0 ? 0.0 : tng / games),
                    formatPercent(games == 0.0 ? 0.0 : fbg / games),
                    attempts,
                    attempts == 0.0 ? 0.0 : tng / attempts,
                    formatPercent(attempts == 0.0 ? 0.0 : titles / attempts),
                    avg(totalTournamentSouvenirCards),
                    avg(totalTournamentChampionCards),
                    avg(totalLeagueRewardCards)
            );
        }

        private String formatPackAudit(String strategyName) {
            double spend = avg(totalPaidPackSpend);
            return String.format(
                    Locale.US,
                    "%-24s | %8s | %5.1f | %5.1f | %5.1f | %5.1f | %5.1f | %5s | %5s | %5s | %5s | %5s",
                    shortName(strategyName),
                    formatPc(spend),
                    avg(totalStandardPacks),
                    avg(totalFillerPacks),
                    avg(totalStarPacks),
                    avg(totalElitePacks),
                    avg(totalProspectPacks),
                    formatPercent(spend == 0.0 ? 0.0 : avg(totalStandardPackSpend) / spend),
                    formatPercent(spend == 0.0 ? 0.0 : avg(totalFillerPackSpend) / spend),
                    formatPercent(spend == 0.0 ? 0.0 : avg(totalStarPackSpend) / spend),
                    formatPercent(spend == 0.0 ? 0.0 : avg(totalElitePackSpend) / spend),
                    formatPercent(spend == 0.0 ? 0.0 : avg(totalProspectPackSpend) / spend)
            );
        }
    }

    private static String shortName(String strategyName) {
        if (strategyName == null) {
            return "-";
        }
        if (strategyName.length() <= 24) {
            return strategyName;
        }
        return strategyName.substring(0, 24);
    }
}
