package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;

/** The receipts for the three packs already granted to a new manager. */
final class StarterIntroduction {
    private static final String[] NAMES = {"Starter Elite Pack", "Starter Mid Pack", "Starter Pack"};
    private static final int[] SIZES = {1, 3, 6};
    final List<CampaignMode.OpenedPack> packs;
    final int step;

    StarterIntroduction(List<CampaignMode.OpenedPack> packs, int step) {
        this.packs = Collections.unmodifiableList(new ArrayList<>(packs));
        this.step = step;
    }

    boolean ready() { return step == packs.size(); }

    StarterIntroduction next() {
        return ready() ? null : new StarterIntroduction(packs, step + 1);
    }

    String encode() {
        StringJoiner fields = new StringJoiner(";");
        fields.add(String.valueOf(step));
        for (CampaignMode.OpenedPack pack : packs) {
            StringJoiner cards = new StringJoiner(",");
            for (President card : pack.cards) cards.add(CampaignCardRecord.encodeText(card.getName()));
            fields.add(cards.toString());
        }
        return fields.toString();
    }

    static StarterIntroduction decode(String value, CampaignPlayer player) {
        if (value == null) return null;
        String[] fields = value.split(";", -1);
        if (fields.length != 4) return null;
        List<CampaignMode.OpenedPack> packs = new ArrayList<>();
        Set<President> seen = new HashSet<>();
        try {
            int step = Integer.parseInt(fields[0]);
            if (step < 0 || step > 3) return null;
            for (int i = 0; i < NAMES.length; i++) {
                String[] names = fields[i + 1].split(",", -1);
                if (names.length != SIZES[i]) return null;
                List<President> cards = new ArrayList<>();
                for (String name : names) {
                    President card = player.findOwnedPresident(CampaignCardRecord.decodeText(name));
                    if (card == null || !seen.add(card)) return null;
                    cards.add(card);
                }
                packs.add(new CampaignMode.OpenedPack(NAMES[i], CampaignCardRecord.Source.STARTER_DECK,
                        cards, Collections.nCopies(cards.size(), false)));
            }
            return new StarterIntroduction(packs, step);
        } catch (IllegalArgumentException invalidReceipt) {
            return null; // The collection itself still belongs to the player.
        }
    }
}
