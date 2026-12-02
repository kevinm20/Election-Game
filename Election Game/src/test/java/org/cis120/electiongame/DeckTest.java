package org.cis120.electiongame;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

public class DeckTest {
    @Test
    public void constructorCopiesTheInputAndDrawsFromTheEnd() {
        Card first = new Card();
        Card last = new Card();
        List<Card> input = new ArrayList<>(Arrays.asList(first, last));
        Deck deck = new Deck(input);
        input.clear();

        assertEquals(2, deck.getSize());
        assertSame(last, deck.draw());
        assertSame(first, deck.draw());
        assertNull(deck.draw());
        assertEquals(0, deck.getSize());
    }

    @Test
    public void fillingANonemptyDeckAppendsCards() {
        Policy first = new Policy("Tax Cuts", "Conservative");
        Policy second = new Policy("Social Programs", "Progressive");
        Deck deck = new Deck();
        deck.fillPol(Collections.singletonList(first));
        deck.fillPol(Collections.singletonList(second));

        assertEquals(2, deck.getSize());
        assertSame(second, deck.draw());
        assertEquals(1, deck.getSize());
        assertSame(first, deck.draw());
        assertNull(deck.draw());
    }
}
