package org.cis120.electiongame;

import java.util.*;
import java.util.function.Consumer;

/** In-memory v16 inventory for seeded economy studies. Never opens or saves a campaign slot. */
final class CampaignSimInventory {
    enum Policy {
        CASH,       // Ignore the Sets screen, sell every duplicate at reveal.
        SELL,       // Same sales, claim earned administrations.
        EXCHANGE,   // Keep every duplicate and use the best immediately feasible recipe.
        PLANNED,    // Reserve duplicates for their best long-run recipe, including its downstream exchanges.
        HYBRID      // Keep a copy only when a potential exchange beats this reveal's offer.
    }

    /** Immutable indexes shared across simulated accounts. */
    static final class Catalog {
        final List<CampaignSet> sets;
        final Map<President, List<Integer>> inputs = new HashMap<>();
        final Map<President, List<Integer>> supporters = new HashMap<>();
        final Map<President, Double> bestReturn = new HashMap<>();

        final Map<President, Integer> plannedRecipe = new HashMap<>();
        final Map<President, Double> plannedReturn = new HashMap<>();

        final double setSaleRate;
        final boolean scopedOnly = Boolean.getBoolean("campaign.sim.scopedOnly");

        double rewardRate(CampaignSet set) {
            return set.isAdministration() || (scopedOnly && !CampaignSet.SCOPED.equals(set.getCategory()))
                    ? CampaignEconomy.SET_DUPLICATE_SALE_PERCENT : setSaleRate;
        }

        Catalog(List<CampaignSet> source, double setSaleRate) {
            if (!(setSaleRate >= 0 && setSaleRate <= 1)) throw new IllegalArgumentException("Invalid simulated Set sale rate");
            this.setSaleRate = setSaleRate;
            sets = new ArrayList<>(source);
            // Free ownership claims first. For exchanges rank expected reward per copy.
            // Ties retain catalog order. This is a reproducible greedy policy.
            sets.sort(Comparator.comparingDouble(this::returnPerCopy).reversed());
            for (int i = 0; i < sets.size(); i++) {
                CampaignSet s = sets.get(i);
                double estimate = returnPerCopy(s);
                for (President card : s.getEligibleInputs()) {
                    inputs.computeIfAbsent(card, k -> new ArrayList<>()).add(i);
                    bestReturn.merge(card, estimate, Math::max);
                }
                for (President card : s.getRequiredCards()) {
                    supporters.computeIfAbsent(card, k -> new ArrayList<>()).add(i);
                }
            }
            planExchanges();
        }

        // At full ownership a reward can be sold at its reveal price or exchanged again.
        // Any eligible extra can fill multiple slots of the same recipe, including identical copies.
        private void planExchanges() {
            for (int iteration = 0; iteration < 500; iteration++) {
                double largestChange = 0;
                for (int i = 0; i < sets.size(); i++) {
                    CampaignSet s = sets.get(i);
                    if (s.isAdministration()) continue;
                    double total = 0;
                    for (President card : s.getRewardPool()) {
                        total += Math.max(CampaignEconomy.getDuplicateSaleValue(card, rewardRate(s)),
                                plannedReturn.getOrDefault(card, 0.0));
                    }
                    double perCopy = (s.getRewardPC() + s.getRewardCount() * total / s.getRewardPool().size()) / s.getInputCount();
                    for (President card : s.getEligibleInputs()) {
                        double delta = perCopy - plannedReturn.getOrDefault(card, 0.0);
                        if (delta > 0.00001) {
                            largestChange = Math.max(largestChange, delta);
                            plannedReturn.put(card, perCopy);
                            plannedRecipe.put(card, i);
                        }
                    }
                }
                if (largestChange < 0.001) return;
            }
            throw new IllegalStateException("Set return estimates did not converge");
        }

        double returnPerCopy(CampaignSet s) {
            if (s.isAdministration()) return Double.POSITIVE_INFINITY;
            double mean = s.getRewardPool().stream().mapToInt(card ->
                    CampaignEconomy.getDuplicateSaleValue(card, rewardRate(s)))
                    .average().getAsDouble();
            return (s.getRewardPC() + s.getRewardCount() * mean) / s.getInputCount();
        }
    }

    final Set<President> owned = new HashSet<>();
    final Map<President, Integer> extras = new HashMap<>();
    final Catalog catalog;
    final Policy policy;
    final Consumer<President> onNewCard;
    final int[] available;
    final BitSet ready = new BitSet();
    final BitSet claimed = new BitSet();
    int exchanges, administrations, held, sold, spent, pulled, bonusPC;
    long salePC;
    double ownedValue;

    CampaignSimInventory(Catalog catalog, Policy policy, Consumer<President> onNewCard) {
        this.catalog = catalog;
        this.policy = policy;
        this.onNewCard = onNewCard;
        this.available = new int[catalog.sets.size()];
    }

    void grantOriginal(President card) {
        if (!owned.add(card)) throw new IllegalStateException("Card already owned");
        ownedValue += CampaignEconomy.getCardCampaignValue(card);
        onNewCard.accept(card);
        if (policy != Policy.CASH) update(catalog.supporters.get(card), 1);
    }

    private void update(List<Integer> affected, int delta) {
        if (affected == null) return;
        for (int i : affected) {
            available[i] += delta;
            ready.set(i, !claimed.get(i) && available[i] >= catalog.sets.get(i).getInputCount());
        }
    }

    private void updateCopy(President card, int delta) {
        if (policy == Policy.PLANNED) {
            Integer i = catalog.plannedRecipe.get(card);
            if (i != null) {
                available[i] += delta;
                ready.set(i, available[i] >= catalog.sets.get(i).getInputCount());
            }
        } else if (policy == Policy.EXCHANGE || policy == Policy.HYBRID) {
            update(catalog.inputs.get(card), delta);
        }
    }

    /** Sample distinct cards within a pack, like CampaignPack.pull(), with the run's seed. */
    private long reveal(List<President> pool, int count, double rate, Random rng, boolean canSell) {
        long revenue = 0;
        int size = Math.min(count, pool.size());
        int[] picks = new int[size];
        for (int i = 0; i < size; i++) {
            int pick;
            boolean repeated;
            do {
                pick = rng.nextInt(pool.size());
                repeated = false;
                for (int j = 0; j < i; j++) if (picks[j] == pick) repeated = true;
            } while (repeated);
            picks[i] = pick;
            President card = pool.get(pick);
            pulled++;
            if (!owned.contains(card)) {
                grantOriginal(card);
                continue;
            }
            int offer = CampaignEconomy.getDuplicateSaleValue(card, rate);
            boolean keep = policy == Policy.EXCHANGE || (policy == Policy.HYBRID
                    && catalog.bestReturn.getOrDefault(card, 0.0) > offer) || (policy == Policy.PLANNED
                    && catalog.plannedReturn.getOrDefault(card, 0.0) > offer);
            if (canSell && !keep) {
                sold++;
                salePC += offer;
                revenue += offer;
            } else {
                held++;
                extras.merge(card, 1, Integer::sum);
                updateCopy(card, 1);
            }
        }
        return revenue;
    }

    long open(List<President> pool, int count, double rate, Random rng, boolean canSell) {
        long revenue = reveal(pool, count, rate, rng, canSell);
        int index;
        while ((index = ready.nextSetBit(0)) >= 0) {
            CampaignSet set = catalog.sets.get(index);
            if (set.isAdministration()) {
                claimed.set(index);
                ready.clear(index);
                administrations++;
            } else {
                // Catalog inputs have the same value/name ordering as the game's Autofill.
                int needed = set.getInputCount();
                for (President card : set.getEligibleInputs()) {
                    if (policy == Policy.PLANNED && catalog.plannedRecipe.getOrDefault(card, -1) != index) continue;
                    int n = Math.min(needed, extras.getOrDefault(card, 0));
                    if (n == 0) continue;
                    int left = extras.get(card) - n;
                    if (left == 0) extras.remove(card); else extras.put(card, left);
                    updateCopy(card, -n);
                    held -= n;
                    spent += n;
                    needed -= n;
                    if (needed == 0) break;
                }
                if (needed != 0) throw new IllegalStateException("Incomplete exchange");
                exchanges++;
            }
            bonusPC += set.getRewardPC();
            revenue += set.getRewardPC() + reveal(set.getRewardPool(), set.getRewardCount(),
                    catalog.rewardRate(set), rng, true);
        }
        return revenue;
    }
}

