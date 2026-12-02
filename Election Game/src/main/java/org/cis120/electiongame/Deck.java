package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A draw pile for one kind of match card. */
public class Deck {
    private final List<Card> cards;

    public Deck() {
        cards = new ArrayList<>();
    }

    public Deck(List<Card> initialCards) {
        cards = new ArrayList<>(initialCards);
    }

    public int getSize() {
        return cards.size();
    }

    public void fillElec(List<Election> elections) {
        cards.addAll(elections);
    }

    public void fillPres(List<President> presidents) {
        cards.addAll(presidents);
    }

    public void fillPol(List<Policy> policies) {
        cards.addAll(policies);
    }

    public void shuffle() {
        // Preserve the sequence of random draws used by existing match setups.
        for (int i = cards.size() - 1; i > 0; i--) {
            Collections.swap(cards, i, (int) (Math.random() * (i + 1)));
        }
        Collections.shuffle(cards);
    }

    public Card draw() {
        if (cards.isEmpty()) {
            return null;
        }
        Card card = cards.get(cards.size() - 1);
        // Some presets contain repeated copies of the same card object.
        cards.remove(card);
        return card;
    }

    public void clear() {
        cards.clear();
    }
}
