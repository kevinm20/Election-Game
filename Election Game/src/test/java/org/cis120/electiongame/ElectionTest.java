package org.cis120.electiongame;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.cis120.electiongame.RoundScoreBreakdown.Beat;

public class ElectionTest {
    /*
     * First, declare some presidents to use for testing
     */

    President georgeWash = new President(
            "George Washington", "South", 3, 10, 6, 10, "Libertarian", "Nationalism"
    );

    President abeLincoln = new President(
            "Abraham Lincoln", "Midwest", 3, 10, 9, 7, "Conservative", "Civil Rights"
    );

    President johnAdams = new President(
            "John Adams", "Northeast", 10, 3, 7, 8, "Conservative", "Social Hierarchy"
    );

    President fdr = new President(
            "Franklin D. Roosevelt", "Northeast", 5, 9, 10, 6, "Progressive", "Social Programs"
    );

    private final Election e1920 = CardData.e1920;
    private final Election e1924 = CardData.e1924;
    private final Policy imperialism = CardData.toughfp1;
    private final Policy isolationism = CardData.isolationism1;
    private final Policy taxcuts = CardData.taxcuts1;
    private final Policy socialprograms = CardData.socialprogram1;

    @Test
    public void repeatedSideIssueScoresBothRevealStepsForEitherPolicyPosition() {
        Election election = CardData.e1860;
        RoundScoreBreakdown tally = new RoundScoreBreakdown(election,
                georgeWash, Arrays.asList(CardData.statesrights1, taxcuts),
                abeLincoln, Arrays.asList(CardData.civilrights1, CardData.centralization1));

        for (Beat beat : Arrays.asList(Beat.SIDE_ONE, Beat.SIDE_TWO)) {
            assertEquals(2, tally.first.points(beat));
            assertEquals(2, tally.first.highlights(beat));  // upper policy
            assertEquals(2, tally.second.points(beat));
            assertEquals(4, tally.second.highlights(beat)); // lower policy
        }
        assertEquals(0, tally.first.points(Beat.MAIN));
        assertEquals(3, tally.second.points(Beat.MAIN));
        assertEquals(4, election.getPolMatch(CardData.statesrights1));
        assertEquals(4, election.getPolMatch(CardData.centralization1));
        assertEquals(election.getScore(georgeWash, CardData.statesrights1, taxcuts), tally.first.total);
        assertEquals(election.getScore(abeLincoln, CardData.civilrights1, CardData.centralization1), tally.second.total);
    }

    @Test
    public void second1860SideIssueCanDecideTheWinner() {
        President first = new President("First", "West", 1, 2, 2, 1, "Neutral", "None");
        President second = new President("Second", "West", 1, 3, 4, 1, "Neutral", "None");
        Election election = CardData.e1860;
        assertEquals(8, election.getScore(first, CardData.statesrights1, taxcuts));
        assertEquals(7, election.getScore(second, imperialism, taxcuts));
        assertTrue(election.getWinner(first, CardData.statesrights1, taxcuts, second, imperialism, taxcuts));
    }

    @Test
    public void testAiPolicySelectionScores() {
        // Washington starts at 19. Both policies fit a side issue (+2).
        // Only Isolationism matches his ideology (+2) and earns the AI preference (+1).
        assertEquals(24, e1920.getScore(georgeWash, isolationism));
        assertEquals(21, e1920.getScore(georgeWash, imperialism));
    }

    @Test
    public void testCheckMatchMarquee() {
        int score = fdr.checkMatch(socialprograms);
        assertEquals(5, score);
    }

    @Test
    public void testCheckMatchIdeology() {
        int score = georgeWash.checkMatch(taxcuts);
        assertEquals(2, score);
    }

    @Test
    public void testCheckMatchNoIdeology() {
        int score = georgeWash.checkMatch(socialprograms);
        assertEquals(0, score);
    }

    @Test
    public void testGetPolMatchMain() {
        int score = e1924.getPolMatch(socialprograms);
        assertEquals(3, score);
    }

    @Test
    public void testGetPolMatchSide1() {
        int score = e1920.getPolMatch(imperialism);
        assertEquals(2, score);
    }

    @Test
    public void testGetPolMatchSide2() {
        int score = e1920.getPolMatch(socialprograms);
        assertEquals(2, score);
    }

    @Test
    public void testGetPolMatchNone() {
        int score = e1924.getPolMatch(imperialism);
        assertEquals(0, score);
    }

    @Test
    public void testGetScore1() {
        int score = e1920.getScore(georgeWash, isolationism, taxcuts);
        assertEquals(27, score);
    }

    @Test
    public void testGetScore2() {
        int score = e1920.getScore(fdr, imperialism, socialprograms);
        assertEquals(30, score);
    }

    @Test
    public void testGetWinner() {
        assertFalse(
                e1920.getWinner(georgeWash, isolationism, taxcuts, fdr, imperialism, socialprograms)
        );
    }

    @Test
    public void testGetWinnerReverse() {
        assertTrue(
                e1920.getWinner(fdr, imperialism, socialprograms, georgeWash, isolationism, taxcuts)
        );
    }

    @Test
    public void testSameCategorySameCard() {
        assertTrue(imperialism.sameCategory(imperialism));
    }

    @Test
    public void testSameCategoryDiffCard() {
        assertTrue(imperialism.sameCategory(isolationism));
    }

    @Test
    public void testSameCategoryDiffCategory() {
        assertFalse(imperialism.sameCategory(taxcuts));
    }
}
