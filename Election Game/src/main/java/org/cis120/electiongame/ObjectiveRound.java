package org.cis120.electiongame;

/** Both plays as resolved, before the next election is drawn or the pinned policies are cleared. */
final class ObjectiveRound {
    final President player;
    final President opponent;
    final Policy firstPolicy;
    final Policy secondPolicy;
    final Policy firstOpponentPolicy;
    final Policy secondOpponentPolicy;
    final Election election;
    final boolean won;
    final int playerScore;
    final int opponentScore;

    ObjectiveRound(President player, Policy firstPolicy, Policy secondPolicy,
            President opponent, Policy firstOpponentPolicy, Policy secondOpponentPolicy,
            Election election, boolean won, int playerScore, int opponentScore) {
        this.player = player;
        this.firstPolicy = firstPolicy;
        this.secondPolicy = secondPolicy;
        this.opponent = opponent;
        this.firstOpponentPolicy = firstOpponentPolicy;
        this.secondOpponentPolicy = secondOpponentPolicy;
        this.election = election;
        this.won = won;
        this.playerScore = playerScore;
        this.opponentScore = opponentScore;
    }
}

