package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Player one's objective evidence for a single battle. Only earned progress goes into the save. */
final class ObjectiveMatch {
    private final String id;
    private final List<President> startingDeck;
    private final List<ObjectiveRound> rounds;
    private final boolean completed;

    ObjectiveMatch(String id, List<President> startingDeck, List<ObjectiveRound> rounds, boolean completed) {
        this.id = id;
        this.startingDeck = Collections.unmodifiableList(new ArrayList<>(startingDeck));
        this.rounds = Collections.unmodifiableList(new ArrayList<>(rounds));
        this.completed = completed;
    }

    String getId() {
        return id;
    }

    List<President> getStartingDeck() {
        return startingDeck;
    }

    List<ObjectiveRound> getRounds() {
        return rounds;
    }

    boolean isCompleted() {
        return completed;
    }
}

