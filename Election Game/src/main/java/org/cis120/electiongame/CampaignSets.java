package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** Builds feasible Sets from the same canonical campaign pool used by packs and matches. */
public final class CampaignSets {
    private static final int UNLIMITED = Integer.MAX_VALUE;
    private static final int MIN_SCOPE_SIZE = 10;
    private static final int MIN_SCOPE_INPUTS = 5;
    private static final int MIN_SCOPE_REWARDS = 3;
    private static final int STAR_PC = 10000;
    private static final double ADMINISTRATION_RETURN = 1.05;
    private static final int ADMINISTRATION_PC_INCREMENT = 5000;
    private static final Pattern NUMERIC_LABEL = Pattern.compile("[+-]?[0-9]+(?:[.][0-9]+)?");

    private CampaignSets() { }

    public static List<CampaignSet> build(List<President> catalog) {
        Map<String, President> byName = new LinkedHashMap<String, President>();
        if (catalog != null) {
            for (President card : catalog) {
                if (card != null) {
                    byName.putIfAbsent(CampaignCardRecord.normalizeCardName(card.getName()), card);
                }
            }
        }
        List<President> cards = new ArrayList<President>(byName.values());
        ArrayList<CampaignSet> sets = new ArrayList<CampaignSet>();
        // All bounds are inclusive at the low end and exclusive at the high end, in hundredths.
        addGeneric(sets, cards, "Basic Upgrade",        3, 100, 200, 1, 250, 300);
        addGeneric(sets, cards, "Intermediate Upgrade", 3, 200, 300, 1, 350, 450);
        addGeneric(sets, cards, "Star Upgrade",         3, 300, 400, 1, 400, UNLIMITED);
        addGeneric(sets, cards, "Elite Upgrade",        3, 400, 500, 1, 500, UNLIMITED);
        addGeneric(sets, cards, "Premier Upgrade",      3, 500, 600, 1, 600, UNLIMITED);
        addGeneric(sets, cards, "Legend Upgrade",       2, 600, 700, 1, 700, UNLIMITED);
        addGeneric(sets, cards, "Filler Reroll",        2,   0, 250, 1,   0, 250);
        addGeneric(sets, cards, "Filler Downgrade",     1, 500, UNLIMITED, 2, 0, 300);
        addGeneric(sets, cards, "Legend Reroll",        2, 700, UNLIMITED, 1, 700, UNLIMITED);
        addScoped(sets, cards);
        addAdministrations(sets, byName);
        return Collections.unmodifiableList(sets);
    }

    private static void addGeneric(List<CampaignSet> sets, List<President> cards, String name,
            int inputCount, int inputMin, int inputMax, int rewardCount, int rewardMin, int rewardMax) {
        List<President> inputs = inBand(cards, inputMin, inputMax);
        List<President> rewards = inBand(cards, rewardMin, rewardMax);
        if (!inputs.isEmpty() && rewards.size() >= rewardCount) {
            sets.add(exchange("generic-" + idPart(name), name, "", "", inputCount, inputs,
                    bandLabel(inputMin, inputMax), rewardCount, rewards, bandLabel(rewardMin, rewardMax), 0));
        }
    }

    private static void addScoped(List<CampaignSet> sets, List<President> cards) {
        // Keep dimensions separate: a tag and a party sharing a label identify different pools.
        Map<String, Map<String, List<President>>> dimensions = new LinkedHashMap<String, Map<String, List<President>>>();
        for (String dimension : new String[] { "Era", "Tag", "Party", "State", "Ideology" }) {
            dimensions.put(dimension, new TreeMap<String, List<President>>(String.CASE_INSENSITIVE_ORDER));
        }
        for (President card : cards) {
            addToScope(dimensions.get("Era"), card.getEra(), card);
            addToScope(dimensions.get("Party"), card.getParty(), card);
            addToScope(dimensions.get("State"), card.getState(), card);
            addToScope(dimensions.get("Ideology"), card.getIdeology(), card);
            for (String tag : card.getTags()) {
                if (!tag.equalsIgnoreCase(card.getEra()) && !CampaignTournament.isEraTag(tag)) {
                    addToScope(dimensions.get("Tag"), tag, card);
                }
            }
        }
        for (Map.Entry<String, Map<String, List<President>>> dimension : dimensions.entrySet()) {
            for (Map.Entry<String, List<President>> scope : dimension.getValue().entrySet()) {
                List<President> pool = scope.getValue();
                if (pool.size() < MIN_SCOPE_SIZE) {
                    continue;
                }
                List<President> inputs = inBand(pool, 300, 400);
                if (inputs.size() < MIN_SCOPE_INPUTS) {
                    continue;
                }
                String label = scope.getKey();
                String scopeName = dimension.getKey() + " · " + label;
                String id = "scoped-" + idPart(dimension.getKey()) + "-" + idPart(label);
                List<President> prospects = inBand(pool, 400, 500);
                if (prospects.size() >= MIN_SCOPE_REWARDS) {
                    sets.add(exchange(id + "-prospect", label + " Prospect Upgrade", scopeName, label,
                            2, inputs, bandLabel(300, 400), 1, prospects, bandLabel(400, 500), 0));
                }
                List<President> stars = inBand(pool, 400, UNLIMITED);
                if (stars.size() >= MIN_SCOPE_REWARDS) {
                    sets.add(exchange(id + "-star", label + " Star Upgrade", scopeName, label,
                            3, inputs, bandLabel(300, 400), 1, stars, bandLabel(400, UNLIMITED), STAR_PC));
                }
            }
        }
    }

    private static void addToScope(Map<String, List<President>> scopes, String label, President card) {
        String cleanLabel = label == null ? "" : label.trim();
        if (cleanLabel.isEmpty() || NUMERIC_LABEL.matcher(cleanLabel).matches()) {
            return;
        }
        scopes.computeIfAbsent(cleanLabel, ignored -> new ArrayList<President>()).add(card);
    }

    private static CampaignSet exchange(String id, String name, String scope, String label,
            int inputCount, List<President> inputs, String inputBand, int rewardCount,
            List<President> rewards, String rewardBand, int pc) {
        String sameScope = label.isEmpty() ? "" : label + " ";
        String requirement = "Submit " + inputCount + " " + sameScope + "duplicate "
                + (inputCount == 1 ? "copy" : "copies") + " rated " + inputBand + ".";
        String pack = name + " Pack";
        String reward = pack + " (" + rewardCount + " " + sameScope
                + (rewardCount == 1 ? "card" : "cards") + " rated " + rewardBand + ")";
        if (pc > 0) {
            reward += " + " + CampaignMode.formatPC(pc);
        }
        String category = scope.isEmpty() ? CampaignSet.GENERIC : CampaignSet.SCOPED;
        return new CampaignSet(id, name, category, scope, inputCount, requirement, inputs,
                Collections.<President>emptyList(), pack, reward, rewardCount, rewards, pc);
    }

    private static void addAdministrations(List<CampaignSet> sets, Map<String, President> byName) {
        for (Map.Entry<String, List<String>> entry : CampaignAdministrations.rosters().entrySet()) {
            President featured = byName.get(CampaignCardRecord.normalizeCardName(entry.getKey()));
            if (featured == null || !featured.hasTag("President") || entry.getValue().size() != 5) {
                continue;
            }
            List<President> required = new ArrayList<President>();
            Set<String> seen = new HashSet<String>();
            seen.add(CampaignCardRecord.normalizeCardName(featured.getName()));
            double totalValue = 0;
            for (String name : entry.getValue()) {
                String key = CampaignCardRecord.normalizeCardName(name);
                President candidate = byName.get(key);
                if (candidate != null && seen.add(key)) {
                    required.add(candidate);
                    totalValue += CampaignEconomy.getCardCampaignValue(candidate);
                }
            }
            if (required.size() != 5) {
                continue;
            }
            double difference = ADMINISTRATION_RETURN * totalValue - CampaignEconomy.getCardCampaignValue(featured);
            int bonus = ADMINISTRATION_PC_INCREMENT * (int) Math.ceil(
                    Math.max(0.0, difference) / ADMINISTRATION_PC_INCREMENT);
            String name = featured.getName() + " Administration";
            String pack = featured.getName() + " Presidential Pack";
            String reward = pack + " (guaranteed " + featured.getName() + ")"
                    + (bonus > 0 ? " + " + CampaignMode.formatPC(bonus) : "");
            sets.add(new CampaignSet("admin-" + idPart(featured.getName()), name, CampaignSet.ADMINISTRATION,
                    featured.getName(), required.size(), "Own all five cards to claim once. You keep all five.",
                    Collections.<President>emptyList(), required, pack, reward, 1,
                    Collections.singletonList(featured), bonus));
        }
    }

    private static List<President> inBand(List<President> cards, int min, int max) {
        List<President> result = new ArrayList<President>();
        for (President card : cards) {
            // 3.999999... is possible with the floating-point EXP/INFL/POL/NAM weights.
            long rating = Math.round(100 * card.getWeightedAve());
            if (rating >= min && rating < max) {
                result.add(card);
            }
        }
        return result;
    }

    private static String bandLabel(int min, int max) {
        if (max == UNLIMITED) {
            return ratingLabel(min) + "+";
        }
        if (min == 0) {
            return "below " + ratingLabel(max);
        }
        return ratingLabel(min) + "–" + ratingLabel(max - 1);
    }

    private static String ratingLabel(int hundredths) {
        return String.format(Locale.US, "%.2f", hundredths / 100.0);
    }

    private static String idPart(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("-$", "");
    }
}
