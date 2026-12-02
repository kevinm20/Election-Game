package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/** Read-only view of one slot. Historical groups overlap its identified early matches. */
final class CampaignCareerRecord {
    static final String ALL = "All modes", QUICK = "Quick Play", LEAGUE = "League", CUP = "Tournament";
    static final String[] FILTERS = {ALL, QUICK, "Easy Quick Play", "Medium Quick Play", "Hard Quick Play", LEAGUE, "Tournaments"};
    static final String[] MODES = {QUICK, LEAGUE, CUP};
    static final String[] FACTORS = {"Won key attributes","Swing region","Marquee policy","Ideology match",
            "Main issue","Side-issue slots","Any election issue"};
    final List<Match> matches = new ArrayList<>();
    private final List<?> groups;
    final Map<String,President> candidates = new HashMap<>();
    final CampaignMode game;
    final String manager;
    final int streak;
    final int bestStreak;

    CampaignCareerRecord(CampaignMode game) {
        this.game = game;
        CampaignPlayer player = game.getPlayer();
        manager = player.getName();
        for (President card : game.getAllPresidents()) candidates.put(card.getName(), card);
        CampaignMatchHistory history = player.matchHistory;
        Map<String,Object> baseline = history.baselineData();
        groups = HistoryJson.list(baseline.get("byModeAndDifficulty"));
        for (Object item : HistoryJson.list(baseline.get("identifiedMatches"))) {
            Match match = new Match(HistoryJson.object(item), true);
            if (match.time > 0) matches.add(match);
        }
        for (String line : history.savedRows()) {
            try { matches.add(new Match(HistoryJson.read(line), false)); }
            catch (IllegalArgumentException ex) { System.err.println("Skipping unreadable Career Record entry: " + ex.getMessage()); }
        }
        matches.sort(Comparator.comparingLong(m -> m.time));
        int run = 0, longest = 0;
        // Incomplete early ordering cannot establish a continuous streak.
        for (Match match : matches) if (!match.historical) {
            run = match.won() ? run + 1 : 0;
            longest = Math.max(longest, run);
        }
        streak = run;
        bestStreak = longest;
        Collections.reverse(matches);
    }

    static String word(Object value) { return value instanceof String ? (String)value : ""; }
    static int number(Object value) { return value instanceof Number ? ((Number)value).intValue() : 0; }
    static String percent(long numerator, long denominator) {
        return denominator == 0 ? "—" : String.format(Locale.US, "%.1f%%", 100.0 * numerator / denominator);
    }
    static boolean includes(String filter, String mode, String difficulty) {
        if (ALL.equals(filter)) return true;
        if ("Tournaments".equals(filter)) return CUP.equals(mode);
        return filter.equals(mode) || (QUICK.equals(mode) && filter.equals(difficulty + " Quick Play"));
    }

    final class Match {
        final Map<String,Object> data, edition;
        final String mode, difficulty, outcome;
        final boolean historical;
        final long time;
        final List<?> rounds, score;
        Match(Map<String,Object> data, boolean historical) {
            this.data = data;
            this.historical = historical;
            mode = word(data.get("mode"));
            difficulty = word(data.get("difficulty"));
            outcome = word(data.get("outcome"));
            edition = HistoryJson.object(data.get("edition"));
            rounds = HistoryJson.list(data.get("rounds"));
            score = HistoryJson.list(data.get("roundScore"));
            Object stamp = data.get("finished");
            if (!(stamp instanceof Number)) stamp = data.get("recovered");
            time = stamp instanceof Number ? ((Number)stamp).longValue() : 0;
        }
        boolean won() { return "win".equals(outcome); }
        String result() {
            if (won()) return "Win";
            if ("loss".equals(outcome)) return "Loss";
            if ("forfeit".equals(outcome) || "interrupted".equals(outcome)) return "Forfeit";
            return "—";
        }
        String scoreText() {
            if (score.size() != 2 || !(score.get(0) instanceof Number) || !(score.get(1) instanceof Number)) return "—";
            return score.get(0) + "–" + score.get(1);
        }
        String event() {
            String saved = word(edition.get("masthead"));
            if (QUICK.equals(mode)) return difficulty + " Quick Play";
            if (!saved.isEmpty()) return saved;
            if (LEAGUE.equals(mode)) {
                CampaignLeagueDivision division = game.getLeagueDivisionById(word(data.get("division")));
                return division == null ? "League" : division.getName();
            }
            if (CUP.equals(mode)) {
                CampaignTournament cup = game.getTournamentById(word(data.get("cup")));
                return cup == null ? "Tournament" : cup.getTournamentName();
            }
            return mode.isEmpty() ? "Historical match" : mode;
        }
        String stage() {
            if (historical) return "Limited details";
            if ("interrupted".equals(outcome)) return "Interrupted match";
            if (LEAGUE.equals(mode)) return "Game " + number(data.get("leagueGame"));
            if (CUP.equals(mode)) {
                int round = number(data.get("cupRound"));
                return round == 3 ? "Final" : "Round " + round;
            }
            return "";
        }
        String headline() {
            String saved = word(edition.get("headline"));
            if (!saved.isEmpty()) return saved;
            if (historical) return "Historical match · Limited details";
            if ("interrupted".equals(outcome)) return "Interrupted match";
            return event() + " · " + result();
        }
    }

    static final class Standing {
        int wins, losses;
        long earnings;
        boolean unknownPC;
        int played() { return wins + losses; }
        void add(int w, int l, Object pc) {
            wins += w; losses += l;
            if (pc instanceof Number) earnings += ((Number)pc).longValue();
            else unknownPC = true;
        }
    }

    static final class Sample {
        final List<Match> rows = new ArrayList<>();
        final Map<String,Standing> byMode = new LinkedHashMap<>();
        final Standing overall = new Standing();
        final int[] hits = new int[FACTORS.length];
        final Map<String,int[]> rivals = new LinkedHashMap<>();
        private final Map<String,Integer> policyPlays = new HashMap<>();
        final List<Map.Entry<String,Integer>> topPolicies = new ArrayList<>();
        int coveredMatches, roundCount, ties;
        boolean limitedOrder;
        String nemesis;
        Sample() { for (String mode : MODES) byMode.put(mode, new Standing()); }

        private void add(String mode, int wins, int losses, Object pc) {
            Standing line = byMode.get(mode);
            if (line != null) line.add(wins, losses, pc);
            overall.add(wins, losses, pc);
        }
        private void round(Map<String,Object> r) {
            List<?> cards = HistoryJson.list(r.get("playerCards"));
            // Slot zero is the candidate. Each subsequent policy slot is one play.
            for (int slot = 1; slot < Math.min(3, cards.size()); slot++) {
                String policy = word(cards.get(slot)).trim();
                if (!policy.isEmpty()) policyPlays.merge(policy, 1, Integer::sum);
            }
            Map<String,Object> c = HistoryJson.object(r.get("components"));
            for (RoundScoreBreakdown.Beat beat : RoundScoreBreakdown.Beat.values()) {
                if (beat != RoundScoreBreakdown.Beat.TIEBREAKER && HistoryJson.list(c.get(beat.name())).size() != 2) return;
            }
            roundCount++;
            int first = points(c,"ATTRIBUTE_ONE",0) + points(c,"ATTRIBUTE_TWO",0);
            int second = points(c,"ATTRIBUTE_ONE",1) + points(c,"ATTRIBUTE_TWO",1);
            if (first == second) ties++;
            else if (first > second) hits[0]++;
            if (points(c,"REGION",0) > 0) hits[1]++;
            if (points(c,"MARQUEE",0) > 0) hits[2]++;
            if (points(c,"IDEOLOGY",0) >= 2) hits[3]++;
            boolean main = points(c,"MAIN",0) > 0;
            int sides = (points(c,"SIDE_ONE",0) > 0 ? 1 : 0) + (points(c,"SIDE_TWO",0) > 0 ? 1 : 0);
            if (main) hits[4]++;
            hits[5] += sides;
            if (main || sides > 0) hits[6]++;
            List<?> opponent = HistoryJson.list(r.get("opponentCards"));
            if (!opponent.isEmpty() && r.get("playerWon") instanceof Boolean) {
                String name = word(opponent.get(0));
                if (!name.isEmpty()) {
                    int[] rival = rivals.computeIfAbsent(name, key -> new int[2]);
                    rival[0]++;
                    if (Boolean.FALSE.equals(r.get("playerWon"))) rival[1]++;
                }
            }
        }
        private static int points(Map<String,Object> c, String key, int side) {
            return number(HistoryJson.list(c.get(key)).get(side));
        }
    }

    Sample select(String filter, int limit) {
        Sample sample = new Sample();
        if (limit == 0) for (Object group : groups) {
            Map<String,Object> g = HistoryJson.object(group);
            String mode = word(g.get("mode"));
            if (includes(filter, mode, word(g.get("difficulty"))))
                sample.add(mode, number(g.get("wins")), number(g.get("losses")), g.get("earnedPC"));
        }
        for (Match match : matches) {
            if (!includes(filter, match.mode, match.difficulty)) continue;
            if (limit > 0 && sample.rows.size() >= limit) break;
            sample.rows.add(match);
            if (match.historical && limit > 0) sample.limitedOrder = true;
            if (!match.historical || limit > 0) {
                if (!"—".equals(match.result())) sample.add(match.mode, match.won()?1:0, match.won()?0:1, match.data.get("earnedPC"));
            }
            int before = sample.roundCount;
            for (Object r : match.rounds) sample.round(HistoryJson.object(r));
            if (sample.roundCount > before) sample.coveredMatches++;
        }
        for (Map.Entry<String,int[]> entry : sample.rivals.entrySet()) {
            int[] rival = entry.getValue();
            if (rival[1] < 3) continue;
            int[] leader = sample.rivals.get(sample.nemesis);
            if (leader == null || rival[1] > leader[1] || (rival[1] == leader[1] && rival[0] < leader[0]))
                sample.nemesis = entry.getKey();
        }
        sample.policyPlays.entrySet().stream()
                .sorted(Map.Entry.<String,Integer>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(3).forEachOrdered(sample.topPolicies::add);
        return sample;
    }
}
