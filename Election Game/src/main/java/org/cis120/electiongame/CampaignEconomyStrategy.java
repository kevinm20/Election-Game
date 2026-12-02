package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Declarative strategy settings for CampaignEconomySimulator.
 *
 * v14.8 separates two ideas that were intentionally bundled in v14.6:
 *   1) mode mix: how much the player plays Quick Play / League / Tournaments
 *   2) pack mix: how the player spends PC across Standard and specialty packs
 *
 * This keeps the simulator focused. We can compare the same playstyle with
 * different pack-buying plans, and we can compare natural pack plans for each
 * playstyle without changing the economy constants themselves.
 */
public class CampaignEconomyStrategy {

    public enum PackBuyingPlan {
        ONLY_TARGET_PACK,
        TARGET_SPEND_MIX
    }

    public enum DifficultyPlan {
        CUSTOM_DECK_THRESHOLDS
    }

    public enum ModeType {
        QUICK_PLAY,
        LEAGUE,
        TOURNAMENT
    }

    /**
     * Simulator pack targets. PROSPECT is a generic simulator target that buys
     * an active tournament-scoped Prospect Pack; the simulator chooses the best
     * current active tournament scope and uses the Era/Tag Prospect economics.
     */
    public enum PackTarget {
        STANDARD,
        FILLER,
        STAR,
        ELITE,
        PROSPECT
    }

    /**
     * v14.8 pack strategies are allowed to change over the account lifecycle.
     * This is intentionally still simple/declarative: the simulator asks the
     * strategy for its current target spend mix, then the simulator enforces
     * that mix using budget buckets.
     */
    public enum PackPreferenceProfile {
        STATIC_MIX,
        BALANCED_ADAPTIVE,
        QUICK_PLAY_POWER_CURVE,
        LEAGUE_FILLER_CURVE,
        TOURNAMENT_PROSPECT_CURVE
    }

    public static final class ModeBlock {
        private final ModeType modeType;
        private final int targetGames;

        public ModeBlock(ModeType modeType, int targetGames) {
            if (modeType == null) {
                throw new IllegalArgumentException("Mode type cannot be null.");
            }
            this.modeType = modeType;
            this.targetGames = Math.max(0, targetGames);
        }

        public ModeType getModeType() {
            return modeType;
        }

        public int getTargetGames() {
            return targetGames;
        }

        public String describe() {
            return modeType + " " + targetGames + "G";
        }
    }

    public static final class PackMixEntry {
        private final PackTarget packTarget;
        private final double targetSpendShare;

        public PackMixEntry(PackTarget packTarget, double targetSpendShare) {
            if (packTarget == null) {
                throw new IllegalArgumentException("Pack target cannot be null.");
            }
            this.packTarget = packTarget;
            this.targetSpendShare = Math.max(0.0, targetSpendShare);
        }

        public PackTarget getPackTarget() {
            return packTarget;
        }

        public double getTargetSpendShare() {
            return targetSpendShare;
        }

        public String describe() {
            return packTarget + " " + String.format(Locale.US, "%.0f%%", targetSpendShare * 100.0);
        }
    }

    private boolean prioritizeNewTitles;
    private final String name;
    private final CampaignEconomy.PackType targetPackType;
    private final PackBuyingPlan packBuyingPlan;
    private final DifficultyPlan difficultyPlan;
    private final double mediumDeckStrengthThreshold;
    private final double hardDeckStrengthThreshold;
    private final int pcReserve;
    private final double startPlayerSkill;
    private final double endPlayerSkill;
    private final int skillCapHours;
    private final List<ModeBlock> modeCycle;
    private final double tournamentMinimumDeckStrength;
    private final List<PackMixEntry> packMix;
    private final PackPreferenceProfile packPreferenceProfile;

    public CampaignEconomyStrategy(String name,
                                   CampaignEconomy.PackType targetPackType,
                                   PackBuyingPlan packBuyingPlan,
                                   DifficultyPlan difficultyPlan,
                                   double mediumDeckStrengthThreshold,
                                   double hardDeckStrengthThreshold,
                                   int pcReserve,
                                   double startPlayerSkill,
                                   double endPlayerSkill,
                                   int skillCapHours) {
        this(
                name,
                targetPackType,
                packBuyingPlan,
                difficultyPlan,
                mediumDeckStrengthThreshold,
                hardDeckStrengthThreshold,
                pcReserve,
                startPlayerSkill,
                endPlayerSkill,
                skillCapHours,
                defaultQuickPlayOnlyCycle(),
                4.25,
                standardOnlyPackMix()
        );
    }

    public CampaignEconomyStrategy(String name,
                                   CampaignEconomy.PackType targetPackType,
                                   PackBuyingPlan packBuyingPlan,
                                   DifficultyPlan difficultyPlan,
                                   double mediumDeckStrengthThreshold,
                                   double hardDeckStrengthThreshold,
                                   int pcReserve,
                                   double startPlayerSkill,
                                   double endPlayerSkill,
                                   int skillCapHours,
                                   List<ModeBlock> modeCycle,
                                   double tournamentMinimumDeckStrength) {
        this(
                name,
                targetPackType,
                packBuyingPlan,
                difficultyPlan,
                mediumDeckStrengthThreshold,
                hardDeckStrengthThreshold,
                pcReserve,
                startPlayerSkill,
                endPlayerSkill,
                skillCapHours,
                modeCycle,
                tournamentMinimumDeckStrength,
                standardOnlyPackMix()
        );
    }

    public CampaignEconomyStrategy(String name,
                                   CampaignEconomy.PackType targetPackType,
                                   PackBuyingPlan packBuyingPlan,
                                   DifficultyPlan difficultyPlan,
                                   double mediumDeckStrengthThreshold,
                                   double hardDeckStrengthThreshold,
                                   int pcReserve,
                                   double startPlayerSkill,
                                   double endPlayerSkill,
                                   int skillCapHours,
                                   List<ModeBlock> modeCycle,
                                   double tournamentMinimumDeckStrength,
                                   List<PackMixEntry> packMix) {
        this(
                name,
                targetPackType,
                packBuyingPlan,
                difficultyPlan,
                mediumDeckStrengthThreshold,
                hardDeckStrengthThreshold,
                pcReserve,
                startPlayerSkill,
                endPlayerSkill,
                skillCapHours,
                modeCycle,
                tournamentMinimumDeckStrength,
                packMix,
                PackPreferenceProfile.STATIC_MIX
        );
    }

    public CampaignEconomyStrategy(String name,
                                   CampaignEconomy.PackType targetPackType,
                                   PackBuyingPlan packBuyingPlan,
                                   DifficultyPlan difficultyPlan,
                                   double mediumDeckStrengthThreshold,
                                   double hardDeckStrengthThreshold,
                                   int pcReserve,
                                   double startPlayerSkill,
                                   double endPlayerSkill,
                                   int skillCapHours,
                                   List<ModeBlock> modeCycle,
                                   double tournamentMinimumDeckStrength,
                                   List<PackMixEntry> packMix,
                                   PackPreferenceProfile packPreferenceProfile) {
        this.name = name == null || name.trim().isEmpty() ? "Unnamed Strategy" : name.trim();
        this.targetPackType = targetPackType == null ? CampaignEconomy.PackType.STANDARD : targetPackType;
        this.packBuyingPlan = packBuyingPlan == null ? PackBuyingPlan.TARGET_SPEND_MIX : packBuyingPlan;
        this.difficultyPlan = difficultyPlan == null
                ? DifficultyPlan.CUSTOM_DECK_THRESHOLDS
                : difficultyPlan;
        this.mediumDeckStrengthThreshold = mediumDeckStrengthThreshold;
        this.hardDeckStrengthThreshold = hardDeckStrengthThreshold;
        this.pcReserve = Math.max(0, pcReserve);
        this.startPlayerSkill = startPlayerSkill;
        this.endPlayerSkill = endPlayerSkill;
        this.skillCapHours = Math.max(1, skillCapHours);
        this.modeCycle = sanitizeModeCycle(modeCycle);
        this.tournamentMinimumDeckStrength = Math.max(0.0, tournamentMinimumDeckStrength);
        this.packMix = sanitizePackMix(packMix, this.targetPackType);
        this.packPreferenceProfile = packPreferenceProfile == null
                ? PackPreferenceProfile.STATIC_MIX
                : packPreferenceProfile;
    }

    public static CampaignEconomyStrategy standardOnlyLearningCurve() {
        return quickPlayOnlyStandard();
    }

    public static CampaignEconomyStrategy quickPlayOnly() {
        return quickPlayOnlyStandard();
    }

    public static CampaignEconomyStrategy quickPlayOnlyStandard() {
        return buildStrategy(
                "QP Only + Standard",
                quickPlayOnlyCycle(),
                4.25,
                standardOnlyPackMix()
        );
    }

    public static CampaignEconomyStrategy balancedStandard() {
        return buildStrategy(
                "Balanced + Standard",
                balancedCycle(),
                4.25,
                standardOnlyPackMix()
        );
    }

    public static CampaignEconomyStrategy balancedPackMix() {
        return buildStrategy(
                "Balanced + Adaptive Packs",
                balancedCycle(),
                4.25,
                packMix(
                        pack(PackTarget.STANDARD, 0.60),
                        pack(PackTarget.FILLER, 0.15),
                        pack(PackTarget.ELITE, 0.15),
                        pack(PackTarget.PROSPECT, 0.10)
                ),
                PackPreferenceProfile.BALANCED_ADAPTIVE
        );
    }

    public static CampaignEconomyStrategy quickPlayLeanStandard() {
        return buildStrategy(
                "QP Lean + Standard",
                quickPlayLeanCycle(),
                4.25,
                standardOnlyPackMix()
        );
    }

    public static CampaignEconomyStrategy quickPlayLeanPackMix() {
        return buildStrategy(
                "QP Lean + Power Curve",
                quickPlayLeanCycle(),
                4.25,
                packMix(
                        pack(PackTarget.STANDARD, 0.55),
                        pack(PackTarget.STAR, 0.15),
                        pack(PackTarget.ELITE, 0.30)
                ),
                PackPreferenceProfile.QUICK_PLAY_POWER_CURVE
        );
    }

    public static CampaignEconomyStrategy leagueLeanStandard() {
        return buildStrategy(
                "League Lean + Standard",
                leagueLeanCycle(),
                4.25,
                standardOnlyPackMix()
        );
    }

    public static CampaignEconomyStrategy leagueLeanFillerMix() {
        return buildStrategy(
                "League Lean + Filler Curve",
                leagueLeanCycle(),
                4.25,
                packMix(
                        pack(PackTarget.STANDARD, 0.60),
                        pack(PackTarget.FILLER, 0.40)
                ),
                PackPreferenceProfile.LEAGUE_FILLER_CURVE
        );
    }

    public static CampaignEconomyStrategy tournamentLeanStandard() {
        return buildStrategy(
                "Tournament Lean + Standard",
                tournamentLeanCycle(),
                4.25,
                standardOnlyPackMix()
        );
    }

    public static CampaignEconomyStrategy tournamentLeanProspectMix() {
        return buildStrategy(
                "Tournament Lean + Prospect Curve",
                tournamentLeanCycle(),
                4.25,
                packMix(
                        pack(PackTarget.STANDARD, 0.55),
                        pack(PackTarget.PROSPECT, 0.45)
                ),
                PackPreferenceProfile.TOURNAMENT_PROSPECT_CURVE
        );
    }

    // Legacy named helpers retained for older simulator callers.
    public static CampaignEconomyStrategy balancedMixedMode() {
        return balancedStandard();
    }

    public static CampaignEconomyStrategy quickPlayLeanMixedMode() {
        return quickPlayLeanStandard();
    }

    public static CampaignEconomyStrategy leagueLeanMixedMode() {
        return leagueLeanStandard();
    }

    public static CampaignEconomyStrategy tournamentLeanMixedMode() {
        return tournamentLeanStandard();
    }

    /**
     * v14.8 default test set: one QP baseline, then each engaged playstyle with
     * Standard-only and/or its natural specialty pack mix.
     */
    public static List<CampaignEconomyStrategy> defaultMixedModeStrategies() {
        ArrayList<CampaignEconomyStrategy> strategies = new ArrayList<CampaignEconomyStrategy>();
        strategies.add(quickPlayOnlyStandard());
        strategies.add(balancedStandard());
        strategies.add(balancedPackMix());
        strategies.add(quickPlayLeanStandard());
        strategies.add(quickPlayLeanPackMix());
        strategies.add(leagueLeanStandard());
        strategies.add(leagueLeanFillerMix());
        strategies.add(tournamentLeanStandard());
        strategies.add(tournamentLeanProspectMix());
        return Collections.unmodifiableList(strategies);
    }

    static List<CampaignEconomyStrategy> stressStrategies() {
        List<CampaignEconomyStrategy> result = new ArrayList<>();
        result.add(quickPlayOnlyStandard());
        result.add(new CampaignEconomyStrategy("QP Always Hard + Standard", CampaignEconomy.PackType.STANDARD,
                PackBuyingPlan.ONLY_TARGET_PACK, DifficultyPlan.CUSTOM_DECK_THRESHOLDS, 0, 0, 0,
                0.50, 0.80, 100, quickPlayOnlyCycle(), 4.25, standardOnlyPackMix(),
                PackPreferenceProfile.STATIC_MIX));
        result.add(buildStrategy("Pure League + Standard", blocks(block(ModeType.LEAGUE, 10)), 4.25, standardOnlyPackMix()));
        result.add(buildStrategy("Pure Tournament + Standard", blocks(block(ModeType.TOURNAMENT, 10)), 4.25, standardOnlyPackMix()));
        result.add(buildStrategy("Early Tournament + Standard", blocks(block(ModeType.TOURNAMENT, 10)), 0, standardOnlyPackMix()));
        CampaignEconomyStrategy hunter = buildStrategy("Trophy Hunter + Standard",
                blocks(block(ModeType.TOURNAMENT, 10)), 0, standardOnlyPackMix());
        hunter.prioritizeNewTitles = true;
        result.add(hunter);
        for (PackTarget target : PackTarget.values())
            result.add(buildStrategy("Balanced only " + target, balancedCycle(), 4.25, packMix(pack(target, 1.0))));
        return result;
    }

    private static CampaignEconomyStrategy buildStrategy(
            String name, List<ModeBlock> modeCycle, double tournamentMinimumDeckStrength,
            List<PackMixEntry> packMix
    ) {
        return buildStrategy(
                name,
                modeCycle,
                tournamentMinimumDeckStrength,
                packMix,
                PackPreferenceProfile.STATIC_MIX
        );
    }

    private static CampaignEconomyStrategy buildStrategy(
            String name, List<ModeBlock> modeCycle, double tournamentMinimumDeckStrength,
            List<PackMixEntry> packMix, PackPreferenceProfile packPreferenceProfile
    ) {
        return new CampaignEconomyStrategy(
                name,
                CampaignEconomy.PackType.STANDARD,
                PackBuyingPlan.TARGET_SPEND_MIX,
                DifficultyPlan.CUSTOM_DECK_THRESHOLDS,
                4.65,
                6.75,
                0,
                0.50,
                0.80,
                100,
                modeCycle,
                tournamentMinimumDeckStrength,
                packMix,
                packPreferenceProfile
        );
    }

    private static List<ModeBlock> quickPlayOnlyCycle() {
        return blocks(block(ModeType.QUICK_PLAY, 10));
    }

    private static List<ModeBlock> balancedCycle() {
        return blocks(
                block(ModeType.QUICK_PLAY, 10),
                block(ModeType.LEAGUE, 10),
                block(ModeType.TOURNAMENT, 10)
        );
    }

    private static List<ModeBlock> quickPlayLeanCycle() {
        return blocks(
                block(ModeType.QUICK_PLAY, 20),
                block(ModeType.LEAGUE, 10),
                block(ModeType.TOURNAMENT, 10)
        );
    }

    private static List<ModeBlock> leagueLeanCycle() {
        return blocks(
                block(ModeType.QUICK_PLAY, 10),
                block(ModeType.LEAGUE, 20),
                block(ModeType.TOURNAMENT, 10)
        );
    }

    private static List<ModeBlock> tournamentLeanCycle() {
        return blocks(
                block(ModeType.QUICK_PLAY, 10),
                block(ModeType.LEAGUE, 10),
                block(ModeType.TOURNAMENT, 20)
        );
    }

    private static ModeBlock block(ModeType modeType, int targetGames) {
        return new ModeBlock(modeType, targetGames);
    }

    private static List<ModeBlock> blocks(ModeBlock... blocks) {
        ArrayList<ModeBlock> result = new ArrayList<ModeBlock>();
        if (blocks != null) {
            for (ModeBlock block : blocks) {
                if (block != null && block.getTargetGames() > 0) {
                    result.add(block);
                }
            }
        }
        return Collections.unmodifiableList(result);
    }

    private static PackMixEntry pack(PackTarget packTarget, double share) {
        return new PackMixEntry(packTarget, share);
    }

    private static List<PackMixEntry> packMix(PackMixEntry... entries) {
        ArrayList<PackMixEntry> result = new ArrayList<PackMixEntry>();
        if (entries != null) {
            for (PackMixEntry entry : entries) {
                if (entry != null && entry.getTargetSpendShare() > 0.0) {
                    result.add(entry);
                }
            }
        }
        return Collections.unmodifiableList(result);
    }

    private static List<PackMixEntry> standardOnlyPackMix() {
        return packMix(pack(PackTarget.STANDARD, 1.0));
    }

    private static List<ModeBlock> defaultQuickPlayOnlyCycle() {
        return quickPlayOnlyCycle();
    }

    private static List<ModeBlock> sanitizeModeCycle(List<ModeBlock> rawCycle) {
        ArrayList<ModeBlock> result = new ArrayList<ModeBlock>();
        if (rawCycle != null) {
            for (ModeBlock block : rawCycle) {
                if (block != null && block.getTargetGames() > 0) {
                    result.add(block);
                }
            }
        }
        if (result.isEmpty()) {
            result.addAll(defaultQuickPlayOnlyCycle());
        }
        return Collections.unmodifiableList(result);
    }

    private static List<PackMixEntry> sanitizePackMix(
            List<PackMixEntry> rawMix, CampaignEconomy.PackType fallbackPackType
    ) {
        ArrayList<PackMixEntry> result = new ArrayList<PackMixEntry>();
        double total = 0.0;
        if (rawMix != null) {
            for (PackMixEntry entry : rawMix) {
                if (entry != null && entry.getTargetSpendShare() > 0.0) {
                    result.add(entry);
                    total += entry.getTargetSpendShare();
                }
            }
        }

        if (result.isEmpty() || total <= 0.0) {
            PackTarget target = packTargetForLegacyPackType(fallbackPackType);
            result.clear();
            result.add(new PackMixEntry(target, 1.0));
            total = 1.0;
        }

        ArrayList<PackMixEntry> normalized = new ArrayList<PackMixEntry>();
        for (PackMixEntry entry : result) {
            normalized.add(new PackMixEntry(entry.getPackTarget(), entry.getTargetSpendShare() / total));
        }
        return Collections.unmodifiableList(normalized);
    }

    private static PackTarget packTargetForLegacyPackType(CampaignEconomy.PackType packType) {
        if (packType == CampaignEconomy.PackType.FILLER) {
            return PackTarget.FILLER;
        }
        if (packType == CampaignEconomy.PackType.STAR) {
            return PackTarget.STAR;
        }
        if (packType == CampaignEconomy.PackType.ELITE) {
            return PackTarget.ELITE;
        }
        if (packType == CampaignEconomy.PackType.ERA_PROSPECT
                || packType == CampaignEconomy.PackType.TAG_PROSPECT) {
            return PackTarget.PROSPECT;
        }
        return PackTarget.STANDARD;
    }

    boolean prioritizesNewTitles() { return prioritizeNewTitles; }

    public String getName() {
        return name;
    }

    public CampaignEconomy.PackType getTargetPackType() {
        return targetPackType;
    }

    public PackBuyingPlan getPackBuyingPlan() {
        return packBuyingPlan;
    }

    public DifficultyPlan getDifficultyPlan() {
        return difficultyPlan;
    }

    public double getMediumDeckStrengthThreshold() {
        return mediumDeckStrengthThreshold;
    }

    public double getHardDeckStrengthThreshold() {
        return hardDeckStrengthThreshold;
    }

    public int getPcReserve() {
        return pcReserve;
    }

    public double getStartPlayerSkill() {
        return startPlayerSkill;
    }

    public double getEndPlayerSkill() {
        return endPlayerSkill;
    }

    public int getSkillCapHours() {
        return skillCapHours;
    }

    public List<ModeBlock> getModeCycle() {
        return new ArrayList<ModeBlock>(modeCycle);
    }

    public double getTournamentMinimumDeckStrength() {
        return tournamentMinimumDeckStrength;
    }

    public List<PackMixEntry> getPackMix() {
        return new ArrayList<PackMixEntry>(packMix);
    }

    public PackPreferenceProfile getPackPreferenceProfile() {
        return packPreferenceProfile;
    }

    public List<PackMixEntry> getPackMixForState(
            double activeDeckStrength, double bestActiveTournamentDeckStrength,
            int collectionSize, int completedGames, int minutesPerGame
    ) {
        if (packPreferenceProfile == PackPreferenceProfile.QUICK_PLAY_POWER_CURVE) {
            return quickPlayPowerCurvePackMix(activeDeckStrength);
        }
        if (packPreferenceProfile == PackPreferenceProfile.LEAGUE_FILLER_CURVE) {
            return leagueFillerCurvePackMix(collectionSize, activeDeckStrength);
        }
        if (packPreferenceProfile == PackPreferenceProfile.TOURNAMENT_PROSPECT_CURVE) {
            return tournamentProspectCurvePackMix(bestActiveTournamentDeckStrength);
        }
        if (packPreferenceProfile == PackPreferenceProfile.BALANCED_ADAPTIVE) {
            return balancedAdaptivePackMix(activeDeckStrength, bestActiveTournamentDeckStrength);
        }
        return new ArrayList<PackMixEntry>(packMix);
    }

    private static List<PackMixEntry> quickPlayPowerCurvePackMix(double activeDeckStrength) {
        if (activeDeckStrength < 5.25) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.30),
                    pack(PackTarget.STAR, 0.25),
                    pack(PackTarget.ELITE, 0.45)
            ), CampaignEconomy.PackType.STANDARD);
        }
        if (activeDeckStrength < 6.50) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.55),
                    pack(PackTarget.STAR, 0.10),
                    pack(PackTarget.ELITE, 0.35)
            ), CampaignEconomy.PackType.STANDARD);
        }
        if (activeDeckStrength < 7.20) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.75),
                    pack(PackTarget.ELITE, 0.25)
            ), CampaignEconomy.PackType.STANDARD);
        }
        return sanitizePackMix(packMix(
                pack(PackTarget.STANDARD, 0.90),
                pack(PackTarget.ELITE, 0.10)
        ), CampaignEconomy.PackType.STANDARD);
    }

    private static List<PackMixEntry> tournamentProspectCurvePackMix(
            double bestActiveTournamentDeckStrength
    ) {
        if (bestActiveTournamentDeckStrength < 3.50) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.55),
                    pack(PackTarget.PROSPECT, 0.45)
            ), CampaignEconomy.PackType.STANDARD);
        }
        if (bestActiveTournamentDeckStrength < 4.25) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.40),
                    pack(PackTarget.PROSPECT, 0.60)
            ), CampaignEconomy.PackType.STANDARD);
        }
        if (bestActiveTournamentDeckStrength < 5.25) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.50),
                    pack(PackTarget.PROSPECT, 0.50)
            ), CampaignEconomy.PackType.STANDARD);
        }
        if (bestActiveTournamentDeckStrength < 6.00) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.75),
                    pack(PackTarget.PROSPECT, 0.25)
            ), CampaignEconomy.PackType.STANDARD);
        }
        return sanitizePackMix(packMix(
                pack(PackTarget.STANDARD, 0.90),
                pack(PackTarget.PROSPECT, 0.10)
        ), CampaignEconomy.PackType.STANDARD);
    }

    private static List<PackMixEntry> leagueFillerCurvePackMix(
            int collectionSize, double activeDeckStrength
    ) {
        if (collectionSize < 250) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.45),
                    pack(PackTarget.FILLER, 0.55)
            ), CampaignEconomy.PackType.STANDARD);
        }
        if (collectionSize < 600 || activeDeckStrength < 7.00) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.60),
                    pack(PackTarget.FILLER, 0.40)
            ), CampaignEconomy.PackType.STANDARD);
        }
        return sanitizePackMix(packMix(
                pack(PackTarget.STANDARD, 0.80),
                pack(PackTarget.FILLER, 0.20)
        ), CampaignEconomy.PackType.STANDARD);
    }

    private static List<PackMixEntry> balancedAdaptivePackMix(
            double activeDeckStrength, double bestActiveTournamentDeckStrength
    ) {
        if (activeDeckStrength < 5.50) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.50),
                    pack(PackTarget.FILLER, 0.15),
                    pack(PackTarget.STAR, 0.10),
                    pack(PackTarget.ELITE, 0.15),
                    pack(PackTarget.PROSPECT, 0.10)
            ), CampaignEconomy.PackType.STANDARD);
        }
        if (bestActiveTournamentDeckStrength < 4.25) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.55),
                    pack(PackTarget.FILLER, 0.15),
                    pack(PackTarget.ELITE, 0.10),
                    pack(PackTarget.PROSPECT, 0.20)
            ), CampaignEconomy.PackType.STANDARD);
        }
        if (activeDeckStrength >= 7.20 && bestActiveTournamentDeckStrength >= 5.75) {
            return sanitizePackMix(packMix(
                    pack(PackTarget.STANDARD, 0.80),
                    pack(PackTarget.FILLER, 0.10),
                    pack(PackTarget.PROSPECT, 0.10)
            ), CampaignEconomy.PackType.STANDARD);
        }
        return sanitizePackMix(packMix(
                pack(PackTarget.STANDARD, 0.65),
                pack(PackTarget.FILLER, 0.15),
                pack(PackTarget.ELITE, 0.10),
                pack(PackTarget.PROSPECT, 0.10)
        ), CampaignEconomy.PackType.STANDARD);
    }

    public boolean shouldBuyPackNow(int currentPC, int targetPackCostPC) {
        return currentPC - pcReserve >= targetPackCostPC;
    }

    public String chooseQuickPlayDifficulty(double activeDeckStrength) {
        if (activeDeckStrength >= hardDeckStrengthThreshold) {
            return "Hard";
        }
        if (activeDeckStrength >= mediumDeckStrengthThreshold) {
            return "Medium";
        }
        return "Easy";
    }

    public double getPlayerSkillForCompletedGames(int completedGames, int minutesPerGame) {
        int gamesToCap = Math.max(1, skillCapHours * 60 / Math.max(1, minutesPerGame));
        double progress = Math.max(0.0, Math.min(1.0, completedGames / (double) gamesToCap));
        return startPlayerSkill + progress * (endPlayerSkill - startPlayerSkill);
    }

    public String describe() {
        return name
                + " | Packs: " + describePackMix()
                + " | Mode cycle: " + describeModeCycle()
                + " | Tournament min deck: " + formatTwo(tournamentMinimumDeckStrength)
                + " | Medium at " + formatTwo(mediumDeckStrengthThreshold)
                + " | Hard at " + formatTwo(hardDeckStrengthThreshold)
                + " | Skill " + formatTwo(startPlayerSkill)
                + "->" + formatTwo(endPlayerSkill)
                + " by " + skillCapHours + "h"
                + " | PC reserve: " + pcReserve;
    }

    public String describeModeCycle() {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < modeCycle.size(); i++) {
            if (i > 0) {
                builder.append(" / ");
            }
            builder.append(modeCycle.get(i).describe());
        }
        return builder.toString();
    }

    public String describePackMix() {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < packMix.size(); i++) {
            if (i > 0) {
                builder.append(" / ");
            }
            builder.append(packMix.get(i).describe());
        }
        return builder.toString();
    }

    private static String formatTwo(double value) {
        return String.format(Locale.US, "%.2f", value);
    }
}
