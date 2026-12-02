package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class CampaignPack {
    private final List<President> presidents = new ArrayList<President>();
    private final int cost;
    private final int count;

    public CampaignPack(int count, int cost, double minRate, double maxRate,
            List<President> candidates, List<String> tags) {
        this.cost = cost;
        this.count = count;
        for (President card : candidates) {
            double rating = card.getWeightedAve();
            if (rating < minRate || rating > maxRate) {
                continue;
            }
            // A null filter is unrestricted. An empty filter matches no tags.
            if (tags == null || !Collections.disjoint(tags, Arrays.asList(card.getTags()))) {
                presidents.add(card);
            }
        }
    }

    int cardCount() { return count; }

    List<President> eligibleCards() {
        return Collections.unmodifiableList(presidents);
    }

    boolean hasEligibleCards() {
        return !presidents.isEmpty() && count > 0;
    }

    List<President> pullNewFor(CampaignPlayer player) {
        List<President> available = new ArrayList<>(presidents);
        available.removeIf(player::ownsPresident);
        Collections.shuffle(available);
        if (available.size() < count) return Collections.emptyList();
        return new ArrayList<>(available.subList(0, count));
    }

    public List<President> pull() {
        Collections.shuffle(presidents);
        int pullCount = Math.max(0, Math.min(count, presidents.size()));
        return new ArrayList<President>(presidents.subList(0, pullCount));
    }

    public int getCost() {
        return cost;
    }
}
