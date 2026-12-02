package org.cis120.electiongame;

import java.util.List;

/** A played election's score. The numerical path also serves simulations without building a reveal. */
final class RoundScoreBreakdown {
    // Declaration order is the sequence shown by the election reveal.
    enum Beat { ATTRIBUTE_ONE, ATTRIBUTE_TWO, REGION, MARQUEE, IDEOLOGY, MAIN, SIDE_ONE, SIDE_TWO, TIEBREAKER }

    private static final int BEAT_COUNT = Beat.values().length;
    private static final int CANDIDATE = 1, UPPER_POLICY = 2, LOWER_POLICY = 4;
    final Election election;
    final Side first, second;

    RoundScoreBreakdown(Election election, President firstCard, List<Policy> firstPolicies,
            President secondCard, List<Policy> secondPolicies) {
        this.election = election;
        first = new Side(election, firstCard, firstPolicies);
        second = new Side(election, secondCard, secondPolicies);
        if (tied()) {
            first.highlights[Beat.TIEBREAKER.ordinal()] = CANDIDATE;
            second.highlights[Beat.TIEBREAKER.ordinal()] = CANDIDATE;
        }
    }

    boolean tied() {
        return first.total == second.total;
    }

    boolean coinFlip() {
        return tied() && first.tiebreakTotal == second.tiebreakTotal;
    }

    String label(Beat beat) {
        switch (beat) {
            case REGION: return "Swing Region · " + election.getRegion();
            case MARQUEE: return "Marquee Policy";
            case IDEOLOGY: return "Ideology Match";
            case ATTRIBUTE_ONE: return "Key Attribute 1 · " + attributeLabel(election.getAttrOne());
            case ATTRIBUTE_TWO: return "Key Attribute 2 · " + attributeLabel(election.getAttrTwo());
            case MAIN: return "Main Issue · " + election.getMain();
            case SIDE_ONE: return "Side Issue 1 · " + election.getSide1();
            case SIDE_TWO: return "Side Issue 2 · " + election.getSide2();
            case TIEBREAKER: return coinFlip() ? "Tiebreaker · Coin toss" : "Tiebreaker · Four-attribute total";
            default: throw new AssertionError(beat);
        }
    }

    private static String attributeLabel(String stat) {
        switch (stat) {
            case "exp": return "Experience (EXP)";
            case "infl": return "Influence (INFL)";
            case "pol": return "Policy (POL)";
            case "nam": return "Name Recognition (NAM)";
            default: throw new IllegalArgumentException("Unknown election attribute: " + stat);
        }
    }

    static final class Side {
        private final int[] points = new int[BEAT_COUNT];
        private final int[] highlights = new int[BEAT_COUNT];
        final int total, tiebreakTotal;

        private Side(Election election, President card, List<Policy> policies) {
            total = score(election, card, policies.get(0), policies.get(1), this);
            tiebreakTotal = card.getTieBreaker();
        }

        int points(Beat beat) { return points[beat.ordinal()]; }
        int highlights(Beat beat) { return highlights[beat.ordinal()]; }

        private void add(Beat beat, int value, int cards) {
            points[beat.ordinal()] += value;
            highlights[beat.ordinal()] |= cards;
        }

    }

    /** With no detail collector, the ordinary match/AI path allocates nothing per score. */
    static int score(Election election, President card, Policy upper, Policy lower, Side detail) {
        int attributes = card.getAttributePair(election.getAttrOne(), election.getAttrTwo());
        int region = card.regionPoints(election.getRegion());
        if (detail != null) {
            detail.add(Beat.ATTRIBUTE_ONE, card.getAttributeValue(election.getAttrOne()), CANDIDATE);
            detail.add(Beat.ATTRIBUTE_TWO, card.getAttributeValue(election.getAttrTwo()), CANDIDATE);
            if (region != 0) detail.add(Beat.REGION, region, CANDIDATE);
        }
        return attributes + region + policyScore(election, card, upper, UPPER_POLICY, detail)
                + policyScore(election, card, lower, LOWER_POLICY, detail);
    }

    private static int policyScore(Election election, President card, Policy policy, int slot, Side detail) {
        int marquee = card.marqueePoints(policy);
        int ideology = card.ideologyPoints(policy, marquee);
        if (detail != null) {
            if (marquee != 0) detail.add(Beat.MARQUEE, marquee, CANDIDATE | slot);
            if (ideology != 0) detail.add(Beat.IDEOLOGY, ideology, CANDIDATE | slot);
        }
        return marquee + ideology + issuePoints(election, policy, slot, detail);
    }

    static int issuePoints(Election election, Policy policy, int slot, Side detail) {
        String category = policy.getCategory();
        if (election.getMain().equals(category)) {
            if (detail != null) detail.add(Beat.MAIN, 3, slot);
            return 3;
        }
        // Each printed side issue scores independently, even when both name the same category.
        int total = 0;
        if (election.getSide1().equals(category)) {
            if (detail != null) detail.add(Beat.SIDE_ONE, 2, slot);
            total += 2;
        }
        if (election.getSide2().equals(category)) {
            if (detail != null) detail.add(Beat.SIDE_TWO, 2, slot);
            total += 2;
        }
        return total;
    }
}
