package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One catalog entry. The catalog owns card eligibility; the campaign save owns quantities. */
public final class CampaignSet {
    public static final String GENERIC = "Generic";
    public static final String SCOPED = "Scoped";
    public static final String ADMINISTRATION = "Administration";

    private final String id;
    private final String name;
    private final String category;
    private final String scope;
    private final int inputCount;
    private final String requirementText;
    private final List<President> eligibleInputs;
    private final Map<String, President> eligibleByName;
    private final List<President> requiredCards;
    private final String rewardPackName;
    private final String rewardText;
    private final int rewardCount;
    private final List<President> rewardPool;
    private final int rewardPC;

    CampaignSet(String id, String name, String category, String scope,
            int inputCount, String requirementText, List<President> eligibleInputs,
            List<President> requiredCards, String rewardPackName, String rewardText,
            int rewardCount, List<President> rewardPool, int rewardPC) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.scope = scope;
        this.inputCount = inputCount;
        this.requirementText = requirementText;
        ArrayList<President> sorted = new ArrayList<President>(eligibleInputs);
        sorted.sort(Comparator.comparingDouble(President::getValue)
                .thenComparing(President::getName, String.CASE_INSENSITIVE_ORDER));
        this.eligibleInputs = Collections.unmodifiableList(sorted);
        this.eligibleByName = new HashMap<String, President>();
        for (President candidate : sorted) {
            eligibleByName.put(CampaignCardRecord.normalizeCardName(candidate.getName()), candidate);
        }
        this.requiredCards = Collections.unmodifiableList(new ArrayList<President>(requiredCards));
        this.rewardPackName = rewardPackName;
        this.rewardText = rewardText;
        this.rewardCount = rewardCount;
        this.rewardPool = Collections.unmodifiableList(new ArrayList<President>(rewardPool));
        this.rewardPC = rewardPC;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getScope() { return scope; }
    public boolean isAdministration() { return ADMINISTRATION.equals(category); }
    public int getInputCount() { return inputCount; }
    public String getRequirementText() { return requirementText; }
    public List<President> getEligibleInputs() { return eligibleInputs; }
    public List<President> getRequiredCards() { return requiredCards; }
    public String getRewardPackName() { return rewardPackName; }
    public String getRewardText() { return rewardText; }
    public int getRewardCount() { return rewardCount; }
    public List<President> getRewardPool() { return rewardPool; }
    public int getRewardPC() { return rewardPC; }

    public CampaignPack buildRewardPack() {
        // Rating and scope were applied once, when the catalog selected the reward pool.
        return new CampaignPack(rewardCount, 0, 0, Double.MAX_VALUE, rewardPool, null);
    }

    /** A partial selection is useful in the UI even when the player cannot finish yet. */
    public List<President> autoFill(CampaignPlayer player) {
        ArrayList<President> selected = new ArrayList<President>();
        if (player == null || isAdministration()) {
            return selected;
        }
        for (President card : eligibleInputs) {
            int copies = Math.min(player.getDuplicateCount(card), inputCount - selected.size());
            for (int i = 0; i < copies; i++) {
                selected.add(card);
            }
            if (selected.size() == inputCount) {
                break;
            }
        }
        return selected;
    }

    public int getProgress(CampaignPlayer player) {
        if (player == null) {
            return 0;
        }
        int available = 0;
        if (isAdministration()) {
            for (President card : requiredCards) {
                if (player.ownsPresident(card)) {
                    available++;
                }
            }
        } else {
            for (President card : eligibleInputs) {
                available += Math.min(inputCount - available, player.getDuplicateCount(card));
                if (available == inputCount) {
                    break;
                }
            }
        }
        return available;
    }

    public boolean isReady(CampaignPlayer player) {
        return player != null && (!isAdministration() || player.getSetCompletionCount(id) == 0)
                && getProgress(player) == inputCount;
    }

    public boolean canRedeem(CampaignPlayer player, List<President> selection) {
        return getUnmetRequirement(player, selection) == null;
    }

    /** Null means the current exact selection can be redeemed against this player. */
    public String getUnmetRequirement(CampaignPlayer player, List<President> selection) {
        if (player == null) {
            return "Open a campaign to complete this Set.";
        }
        if (isAdministration()) {
            if (player.getSetCompletionCount(id) > 0) {
                return "This administration has already been claimed.";
            }
            if (selection != null && !selection.isEmpty()) {
                return "Administration Sets use the five cards in your collection.";
            }
            return getProgress(player) == inputCount ? null : "Collect all five required cards.";
        }
        if (selection == null || selection.size() != inputCount) {
            return "Choose " + inputCount + " eligible duplicate "
                    + (inputCount == 1 ? "copy." : "copies.");
        }
        Map<String, Integer> counts = new HashMap<String, Integer>();
        for (President card : selection) {
            // Save reloads can reconstruct card instances. Resolve the canonical name in the
            // eligible pool rather than trusting the selected object's rating or tags.
            String key = card == null ? "" : CampaignCardRecord.normalizeCardName(card.getName());
            President eligible = eligibleByName.get(key);
            if (eligible == null) {
                return "One of the selected cards is ineligible for this Set.";
            }
            int count = counts.getOrDefault(key, 0) + 1;
            if (count > player.getDuplicateCount(eligible)) {
                return "Insufficient duplicate copies of " + card.getName() + ".";
            }
            counts.put(key, count);
        }
        return null;
    }
}
