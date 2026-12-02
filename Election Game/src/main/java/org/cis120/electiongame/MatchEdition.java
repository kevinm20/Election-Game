package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** Copy and figures for one settled match. The newspaper never grants or claims a reward. */
final class MatchEdition {
    static final class Before {
        final int pc, leagueWins;
        final Set<CampaignObjective> complete = EnumSet.noneOf(CampaignObjective.class);
        Before(int pc, int leagueWins, Set<CampaignObjective> prior) {
            this.pc = pc;
            this.leagueWins = leagueWins;
            complete.addAll(prior);
        }
        Before(CampaignMode game) {
            CampaignPlayer player = game.getPlayer();
            pc = player.getPC();
            CampaignLeagueSeason season = game.getActiveLeagueSeason();
            leagueWins = season == null ? 0 : season.getWins();
            for (CampaignObjective objective : CampaignObjective.values()) {
                if (completed(player, objective)) complete.add(objective);
            }
        }
    }

    final CampaignMatchResult result;
    final CampaignMatchConfig config;
    final String playerName, opponentName;
    private final int playerWins, opponentWins;
    private final boolean localTwoPlayer;
    final List<ObjectiveRound> rounds;
    final List<String> objectives = new ArrayList<>();
    final List<String> awards = new ArrayList<>();
    final int pc;
    final ObjectiveRound last;
    final President decidingCard;
    String masthead, eventLine, distinction = "", consequence, breakdown, headline, subhead;
    boolean championship, previouslyClinched;
    String seasonRecord;

    MatchEdition(CampaignMode game, Before before, CampaignMatchResult result) {
        this.result = result;
        config = result.getConfig();
        playerName = config.getPlayerName();
        opponentName = config.getCpuName();
        playerWins = result.getPlayerRoundsWon();
        opponentWins = result.getCpuRoundsWon();
        localTwoPlayer = false;
        CampaignPlayer player = game.getPlayer();
        pc = player.getPC() - before.pc;
        ObjectiveMatch evidence = result.getObjectiveMatch();
        rounds = evidence == null ? Collections.emptyList() : evidence.getRounds();
        last = rounds.isEmpty() ? null : rounds.get(rounds.size() - 1);
        decidingCard = last == null || result.wasResigned() ? null : last.won ? last.player : last.opponent;
        for (CampaignObjective objective : CampaignObjective.values()) {
            if (!before.complete.contains(objective) && completed(player, objective)) objectives.add(objective.getName());
        }
        breakdown = result.wasResigned() ? "No payout for a concession" :
                result.didPlayerWin() ? "Match victory payout" : "Match consolation payout";
        if (config.isLeagueMatch()) league(game, before.leagueWins);
        else if (config.isTournamentMatch()) tournament(game);
        else {
            masthead = "Campaign Quick Play";
            eventLine = config.getDifficulty() + " difficulty";
            consequence = player.getRecordSummary();
        }
        writeLead();
    }

    MatchEdition(String playerName, String opponentName, String difficulty, boolean localTwoPlayer,
            int playerWins, int opponentWins, ObjectiveMatch match) {
        this.playerName = playerName;
        this.opponentName = opponentName;
        this.playerWins = playerWins;
        this.opponentWins = opponentWins;
        this.localTwoPlayer = localTwoPlayer;
        result = null;
        config = null;
        pc = 0;
        rounds = match == null ? Collections.emptyList() : match.getRounds();
        last = rounds.isEmpty() ? null : rounds.get(rounds.size() - 1);
        decidingCard = last == null ? null : last.won ? last.player : last.opponent;
        masthead = "Exhibition";
        eventLine = localTwoPlayer ? "Local Two-Player" : "One Player - " + difficulty;
        consequence = "";
        breakdown = "";
        writeLead();
    }

    private CampaignCareerRecord.Match archived;

    Map<String,Object> publication() {
        Map<String,Object> copy = new LinkedHashMap<>();
        copy.put("playerName", playerName); copy.put("opponentName", opponentName);
        copy.put("headline", headline); copy.put("subhead", subhead);
        copy.put("masthead", masthead); copy.put("eventLine", eventLine);
        copy.put("distinction", distinction); copy.put("consequence", consequence);
        copy.put("breakdown", breakdown); copy.put("headlineArt", usesHeadlineArt);
        copy.put("awards", awards); copy.put("objectiveNames", objectives);
        return copy;
    }

    /** Only saved round plays and results are used to reprint an edition. */
    MatchEdition(CampaignCareerRecord book, CampaignCareerRecord.Match match) {
        archived = match;
        result = null;
        config = null;
        localTwoPlayer = false;
        Map<String,Object> copy = match.edition;
        playerName = (String)copy.getOrDefault("playerName", book.manager);
        opponentName = (String)copy.getOrDefault("opponentName",
                match.difficulty.isEmpty() ? "Opponent" : match.difficulty + " CPU");
        playerWins = match.score.size() == 2 ? CampaignCareerRecord.number(match.score.get(0)) : 0;
        opponentWins = match.score.size() == 2 ? CampaignCareerRecord.number(match.score.get(1)) : 0;
        pc = CampaignCareerRecord.number(match.data.get("earnedPC"));
        rounds = new ArrayList<>();
        for (Object raw : match.rounds) {
            Map<String,Object> r = HistoryJson.object(raw);
            List<?> a = HistoryJson.list(r.get("playerCards")), b = HistoryJson.list(r.get("opponentCards"));
            List<?> points = HistoryJson.list(r.get("points"));
            if (a.isEmpty() || b.isEmpty() || points.size() != 2) continue;
            Election election = new Election(CampaignCareerRecord.number(r.get("year")), "", "", "", "", "", "");
            rounds.add(new ObjectiveRound(savedCandidate(book, a), savedPolicy(a,1), savedPolicy(a,2),
                    savedCandidate(book,b), savedPolicy(b,1), savedPolicy(b,2), election,
                    Boolean.TRUE.equals(r.get("playerWon")), CampaignCareerRecord.number(points.get(0)),
                    CampaignCareerRecord.number(points.get(1))));
        }
        last = rounds.isEmpty() ? null : rounds.get(rounds.size()-1);
        decidingCard = last == null || wasConceded() ? null : last.won ? last.player : last.opponent;
        headline = match.headline();
        masthead = (String)copy.getOrDefault("masthead", match.event());
        eventLine = (String)copy.getOrDefault("eventLine", match.stage());
        distinction = (String)copy.getOrDefault("distinction", "Archive");
        subhead = (String)copy.getOrDefault("subhead", match.historical ? "From the early campaign record."
                : "interrupted".equals(match.outcome) ? "This match was interrupted before its result was recorded."
                : "Compiled from the saved match returns.");
        consequence = (String)copy.getOrDefault("consequence", match.event() + " · " + match.result());
        breakdown = (String)copy.getOrDefault("breakdown", "Recorded match earnings");
        usesHeadlineArt = Boolean.TRUE.equals(copy.get("headlineArt"));
        for (Object award : HistoryJson.list(copy.get("awards"))) awards.add(CampaignCareerRecord.word(award));
        for (Object goal : HistoryJson.list(copy.get("objectiveNames"))) objectives.add(CampaignCareerRecord.word(goal));
        if (copy.isEmpty()) {
            for (Object pack : HistoryJson.list(match.data.get("packs"))) {
                String name = CampaignCareerRecord.word(HistoryJson.object(pack).get("pack"));
                if (!name.isEmpty()) awards.add(name);
            }
            for (Object id : HistoryJson.list(match.data.get("objectives"))) {
                for (CampaignObjective goal : CampaignObjective.values())
                    if (goal.getId().equals(id)) objectives.add(goal.getName());
            }
        }
    }

    private static President savedCandidate(CampaignCareerRecord book, List<?> names) {
        String name = CampaignCareerRecord.word(names.get(0));
        President known = book.candidates.get(name);
        // A retired edition can still be printed by its saved name.
        return known != null ? known : new President(name, "", 0, 0, 0, 0, "", "");
    }

    private static Policy savedPolicy(List<?> names, int index) {
        return index < names.size() && names.get(index) instanceof String
                ? new Policy((String) names.get(index), "") : null;
    }

    boolean knownEarnings() { return archived == null || archived.data.get("earnedPC") instanceof Number; }
    boolean isClassic() { return config == null && archived == null; }
    boolean isWireEdition() { return config != null && config.isSimulatedExecutionMode(); }
    boolean wasConceded() { return archived != null ? "forfeit".equals(archived.outcome) : result != null && result.wasResigned(); }
    boolean showsCampaignRecord() { return archived != null ? !archived.edition.isEmpty() && CampaignCareerRecord.QUICK.equals(archived.mode)
            : config != null && config.isQuickPlayMatch(); }

    private static boolean completed(CampaignPlayer player, CampaignObjective objective) {
        return player.getObjectiveProgress().get(objective) >= objective.getTarget();
    }

    private void league(CampaignMode game, int previousWins) {
        CampaignLeagueSeason season = game.getActiveLeagueSeason();
        CampaignLeagueDivision division = game.getActiveLeagueSeasonDivision();
        masthead = division.getName();
        eventLine = (season.isTrophyRun() ? "Title Run \u00b7 " : "") + "Game " + season.getGamesPlayed()
                + " of " + season.getSeasonLength();
        int threshold = CampaignLeagueDivision.THIRD_REWARD_WIN_THRESHOLD;
        seasonRecord = season.getRecordText();
        championship = season.isCompleted() && season.getWins() >= threshold;
        previouslyClinched = previousWins >= threshold;
        if (championship) distinction = season.getLosses() == 0 ? "Perfect season" : "League champions";
        consequence = (season.isCompleted() ? "Final record " : "Season record ") + season.getRecordText();
        CampaignLeagueDivision.RewardTier tier = division.getRewardTierForWins(season.getWins());
        if (season.isCompleted()) {
            consequence += championship ? " \u00b7 " + distinction : " \u00b7 Season complete";
            awards.add(tier == null ? "No season pack earned" : "Ready to claim: " + tier.getPackName(division));
        } else {
            int left = season.getGamesRemaining();
            consequence += " \u00b7 " + left + (left == 1 ? " game remaining" : " games remaining");
            if (tier != null) awards.add("Secured: " + tier.getPackName(division));
            else awards.add("First pack at " + CampaignLeagueDivision.FIRST_REWARD_WIN_THRESHOLD + " wins");
        }
    }

    private void tournament(CampaignMode game) {
        CampaignTournament tournament = game.getTournamentById(config.getTournamentId());
        int round = config.getTournamentRound();
        masthead = tournament.getTournamentName();
        eventLine = round == 3 ? "Tournament final" : "Tournament \u00b7 Round " + round + " of 3";
        boolean won = result.didPlayerWin();
        championship = won && round == 3;
        if (!won) {
            consequence = "Run ended in " + roundName() + ".";
            breakdown = "No reward this round";
            return;
        }
        int souvenirs = game.getTournamentRoundSouvenirCardCount(round);
        if (souvenirs > 0) awards.add(award(souvenirs, tournament.getSouvenirPackName()));
        breakdown = round == 3 ? "Final payout" : "Round " + round + " payout";
        if (championship) {
            int titles = game.getTournamentRecord(tournament).getTitles();
            distinction = titles == 1 ? "First championship" : "Title No. " + titles;
            consequence = distinction + " \u00b7 " + masthead;
            if (titles == 1) {
                int champions = game.getAvailableChampionCardCount(tournament);
                breakdown = String.format(Locale.US, "%,d final payout + %,d first-title bonus",
                        tournament.getRoundWinPC(round), CampaignEconomy.getFirstTournamentTitleBonusPC(champions));
                if (champions > 0) awards.add(award(champions,tournament.getChampionPackName()));
            }
        } else {
            String nextStage = round == 2 ? "Through to the final" : "Through to Round 2";
            consequence = nextStage + "   ·   " + game.getTournamentCpuPool(tournament, round + 1).opponentLabel();
        }
    }

    private static String award(int count,String pack) {
        String label = pack.endsWith(" Pack") ? pack.substring(0,pack.length()-5) : pack;
        return count + " " + label + (count == 1 ? " card" : " cards");
    }
    String roundName() { return config.getTournamentRound()==3 ? "the final" : "Round "+config.getTournamentRound(); }
    String score() { return archived == null ? playerWins+"\u2013"+opponentWins : archived.scoreText(); }

    private enum Lead {
        CONCESSION("Campaign Concedes", "{manager} Calls It", "Word From Headquarters"),
        TITLE("Champions!", "Make Room in the Cabinet", "The Honors Go to {manager}"),
        ELIMINATION("The Run Ends Here", "Cup Hopes Dashed", "Last Stop for {manager}"),
        COMEBACK("Down Two, Wins in Five", "Comeback King!", "The Last Three Go to {manager}"),
        LOST_LEAD("Lead Slips Away", "One Win Away, Three Times", "Early Returns Prove Deceiving"),
        SWEEP("A Clean Sweep", "A Dazzling Victory", "All Returns Go One Way"),
        WIN("Victory at the Polls", "The Day Belongs to {manager}", "Put It in the Win Column"),
        LOSS("Campaign Falls Short", "Opposition Carries the Day", "A Rough Edition for {manager}");

        final String[] titles;
        private int previous = -1;
        Lead(String... titles) { this.titles = titles; }

        synchronized int draw() {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            // After the first draw, sample uniformly from the other two editions.
            previous = previous < 0 ? random.nextInt(titles.length)
                    : (previous + 1 + random.nextInt(titles.length - 1)) % titles.length;
            return previous;
        }
    }

    boolean usesHeadlineArt;

    private void publish(Lead lead, String manager, String original, String alternativeOne, String alternativeTwo) {
        int variant = lead.draw();
        usesHeadlineArt = variant == 0;
        headline = lead.titles[variant].replace("{manager}", manager);
        subhead = variant == 0 ? original : variant == 1 ? alternativeOne : alternativeTwo;
    }

    private void writeLead() {
        // Local editions celebrate the winner. Scoreboard columns always retain their seats.
        boolean firstWon = isClassic() ? playerWins > opponentWins : result.didPlayerWin();
        boolean narrateFirst = !localTwoPlayer || firstWon;
        String manager = narrateFirst ? playerName : opponentName;
        boolean won = localTwoPlayer || firstWon;
        String leadScore = narrateFirst ? score() : opponentWins+"–"+playerWins;
        int winnerWins = narrateFirst ? playerWins : opponentWins;
        int loserWins = narrateFirst ? opponentWins : playerWins;
        boolean wonFirstTwo = rounds.size() == 5 && rounds.get(0).won == narrateFirst && rounds.get(1).won == narrateFirst;
        boolean lostFirstTwo = rounds.size() == 5 && rounds.get(0).won != narrateFirst && rounds.get(1).won != narrateFirst;
        String winner = last == null ? "" : (last.won ? last.player : last.opponent).getName();
        String loser = last == null ? "" : (last.won ? last.opponent : last.player).getName();
        String year = last == null ? "" : Integer.toString(last.election.getYear());
        String play = winner + " defeats " + loser + " in " + year;
        String victory = manager + " wins " + leadScore + ".";
        if (wasConceded()) {
            String position = playerWins == opponentWins ? "With the score tied " : playerWins > opponentWins ? "Leading " : "Trailing ";
            publish(Lead.CONCESSION, manager,
                    manager + " concedes at " + score() + "." + (last == null ? "" : " " + winner
                            + " took the last completed election over " + loser + " in " + year + "."),
                    last == null ? manager + " concedes with the score at " + score() + "." :
                            position + score() + " after " + winner + " beat " + loser + " in " + year + ", " + manager + " concedes the match.",
                    manager + "\u2019s campaign confirms the concession at " + score() + "." + (last == null ? "" :
                            " The last return went to " + winner + " over " + loser + " in " + year + "."));
        } else if (championship) {
            boolean league = config.isLeagueMatch();
            boolean seasonLead = league && (!firstWon || previouslyClinched);
            String finish = (last == null ? "" : play + " in the finale. ");
            String season = previouslyClinched ? " finishes a title-winning " + seasonRecord + " season in "
                    : " finishes " + seasonRecord + " to claim the title in ";
            String original = seasonLead ? finish + manager + season + masthead + "." :
                    (last == null ? manager + " captures" : play + " as " + manager + " captures") + " the " + masthead + " title.";
            String trophy = league ? masthead + " cup" : masthead;
            publish(Lead.TITLE, manager, original,
                    league ? finish + manager + "\u2019s " + seasonRecord + " season brings home the " + trophy + "." :
                            "The " + trophy + " belongs to " + manager + "." + (last == null ? "" :
                                    " " + winner + " put it there with " + (year.startsWith("18") ? "an " : "a ") + year + " victory over " + loser + "."),
                    league ? finish + manager + " takes the " + masthead + " honors with a " + seasonRecord + " record." :
                            last == null ? manager + " takes the " + trophy + " title." :
                                    winner + " beats " + loser + " in the " + year + " final, delivering the " + trophy + " to " + manager + ".");
        } else if (!isClassic() && config.isTournamentMatch() && !firstWon) {
            String round = roundName();
            publish(Lead.ELIMINATION, manager, (last == null ? manager + " exits" : play + ", ending " + manager + "\u2019s run in") + " " + round + ".",
                    manager + " bows out of the " + masthead + " in " + round + (last == null ? "." :
                            " after " + winner + " beats " + loser + " in " + year + "."),
                    (last == null ? "" : winner + " settles the " + year + " election against " + loser + ". ")
                            + manager + "\u2019s " + masthead + " bid ends in " + round + ".");
        } else if (lostFirstTwo && won) {
            publish(Lead.COMEBACK, manager,
                    winner + " beats " + loser + " in the " + year + " decider as " + manager + " takes a third straight election.",
                    "Two down and one defeat from home, " + manager + " wins three straight. " + winner + " beats " + loser + " in " + year + " to finish the job.",
                    "The first two elections went to the opposition. " + winner + " takes the fifth from " + loser + " in " + year + " to complete a 3–2 comeback.");
        } else if (wonFirstTwo && !won) {
            publish(Lead.LOST_LEAD, manager,
                    winner + " overtakes " + loser + " in " + year + " to complete the opponent\u2019s comeback.",
                    manager + " had three chances to close it out. " + winner + " beats " + loser + " in " + year + " to take the last one away.",
                    manager + " led 2–0. Three elections later, " + winner + " has beaten " + loser + " in the " + year + " decider and the lead is gone for good.");
        } else if (won && winnerWins == 3 && loserWins == 0) {
            publish(Lead.SWEEP, manager,
                    (last == null ? "" : winner + " finishes the sweep against " + loser + " in " + year + ". ")
                            + (localTwoPlayer ? "Three elections, three wins for " + manager + "." : "Three elections, three wins."),
                    (last == null ? manager + " wraps" : winner + " beats " + loser + " in " + year + ", and " + manager + " wraps") + " up the afternoon in three elections.",
                    (last == null ? "Every result belongs to " : "From the opening election to " + winner + "\u2019s " + year
                            + " win over " + loser + ", every result belongs to ") + manager + ".");
        } else if (won) {
            boolean tiebreak = localTwoPlayer && last != null && last.playerScore == last.opponentScore;
            publish(Lead.WIN, manager,
                    tiebreak ? manager + " takes the match " + leadScore + " as " + winner + " wins the " + year + " tiebreak against " + loser + "." :
                            last == null ? victory : play + " to seal a " + leadScore + " victory" + (localTwoPlayer ? " for " + manager : "") + ".",
                    last == null ? victory : manager + " takes the match " + leadScore + " on the strength of " + winner + "\u2019s "
                            + year + (tiebreak ? " tiebreak win over " : " win over ") + loser + ".",
                    last == null ? victory : winner + " gets the better of " + loser + " in " + year + (tiebreak ? " on a tiebreak" : "")
                            + " and gives " + manager + " the third election needed for a " + leadScore + " win.");
        } else {
            publish(Lead.LOSS, manager,
                    last == null ? manager + " falls " + score() + "." : winner + " gets past " + loser + " in " + year + ", handing " + manager + " a " + score() + " defeat.",
                    (last == null ? "" : winner + " takes the " + year + " election from " + loser + ". ")
                            + manager + " finishes on the short end of a " + score() + " result.",
                    "The final return brings little comfort to headquarters. " + (last == null ? manager + " falls " :
                            winner + " beats " + loser + " in " + year + ", and " + manager + " falls ") + score() + ".");
        }
    }
}
