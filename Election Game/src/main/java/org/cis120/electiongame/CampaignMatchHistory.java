package org.cis120.electiongame;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

/** One self-contained JSON record per played campaign match, kept inside the slot's atomic save. */
final class CampaignMatchHistory {
    static final String PREFIX = "MATCH_HISTORY=";
    // Historical aggregates and partial evidence cover games before the first full match row.
    static final String BASELINE_FIELD = "MATCH_HISTORY_BASELINE";
    private String reconstructedBaseline;

    void loadBaseline(String baseline) { reconstructedBaseline = baseline; }

    private final List<String> entries = new ArrayList<>();

    int size() { return entries.size(); }

    List<String> savedRows() { return java.util.Collections.unmodifiableList(entries); }

    Map<String,Object> baselineData() {
        if (reconstructedBaseline != null) {
            try { return HistoryJson.read(reconstructedBaseline); }
            catch (IllegalArgumentException ex) { System.err.println("Invalid historical baseline: " + ex.getMessage()); }
        }
        return java.util.Collections.emptyMap();
    }

    void restoreSize(int size) {
        entries.subList(size, entries.size()).clear();
    }

    void readLine(String line) { entries.add(line.substring(PREFIX.length())); }

    void write(BufferedWriter writer) throws IOException {
        if (reconstructedBaseline != null) {
            writer.write(BASELINE_FIELD + "=" + reconstructedBaseline);
            writer.newLine();
        }
        for (String entry : entries) {
            writer.write(PREFIX);
            writer.write(entry);
            writer.newLine();
        }
    }

    void record(CampaignMatchResult result, long started, String season, double accuracy,
                int earnedPC, int bonusPC, List<CampaignMode.OpenedPack> packs, Set<CampaignObjective> objectives,
                MatchEdition edition) {
        CampaignMatchConfig config = result.getConfig();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("version", 2);
        row.put("edition", edition.publication());
        row.put("mode", config.getMatchType());
        row.put("difficulty", config.getDifficulty());
        row.put("cpuAccuracy", accuracy);
        row.put("division", config.getLeagueDivisionId());
        row.put("leagueSeason", season);
        row.put("leagueGame", config.getLeagueGameNumber());
        row.put("cup", config.getTournamentId());
        row.put("cupRound", config.getTournamentRound());
        row.put("started", started > 0 ? started : null);
        row.put("finished", result.getCompletedAtMillis());
        row.put("outcome", result.wasResigned() || CampaignMatchResult.RESULT_RESIGNED.equals(result.getResultType())
                ? "forfeit" : result.didPlayerWin() ? "win" : "loss");
        row.put("roundScore", Arrays.asList(result.getPlayerRoundsWon(), result.getCpuRoundsWon()));
        row.put("earnedPC", earnedPC);
        row.put("firstTitleBonusPC", bonusPC); // Included in earnedPC.
        row.put("playerDeck", names(config.getPlayerPresidentDeck()));
        List<Object> awards = new ArrayList<>();
        for (CampaignMode.OpenedPack pack : packs) {
            Map<String,Object> award = new LinkedHashMap<>();
            award.put("pack", pack.name);
            award.put("cards", names(pack.cards));
            award.put("duplicates", pack.duplicates);
            awards.add(award);
        }
        row.put("packs", awards);
        List<String> goals = new ArrayList<>();
        for (CampaignObjective goal : objectives) goals.add(goal.getId());
        row.put("objectives", goals);
        ObjectiveMatch match = result.getObjectiveMatch();
        List<Object> rounds = new ArrayList<>();
        if (match != null) {
            for (ObjectiveRound round : match.getRounds()) rounds.add(roundData(round));
        }
        row.put("rounds", rounds);
        entries.add(json(row));
    }

    private static Map<String,Object> roundData(ObjectiveRound r) {
        Map<String,Object> round = new LinkedHashMap<>();
        Election e = r.election;
        round.put("year", e.getYear());
        round.put("attributes", Arrays.asList(e.getAttrOne(), e.getAttrTwo()));
        round.put("region", e.getRegion());
        round.put("issues", Arrays.asList(e.getMain(), e.getSide1(), e.getSide2()));
        round.put("playerCards", names(Arrays.asList(r.player, r.firstPolicy, r.secondPolicy)));
        round.put("opponentCards", names(Arrays.asList(r.opponent, r.firstOpponentPolicy, r.secondOpponentPolicy)));
        round.put("points", Arrays.asList(r.playerScore, r.opponentScore));
        round.put("playerWon", r.won);
        RoundScoreBreakdown tally = new RoundScoreBreakdown(e, r.player, Arrays.asList(r.firstPolicy, r.secondPolicy),
                r.opponent, Arrays.asList(r.firstOpponentPolicy, r.secondOpponentPolicy));
        Map<String,Object> components = new LinkedHashMap<>();
        for (RoundScoreBreakdown.Beat beat : RoundScoreBreakdown.Beat.values()) {
            if (beat != RoundScoreBreakdown.Beat.TIEBREAKER)
                components.put(beat.name(), Arrays.asList(tally.first.points(beat), tally.second.points(beat)));
        }
        round.put("components", components);
        if (tally.tied()) round.put("tiebreakTotals", Arrays.asList(tally.first.tiebreakTotal, tally.second.tiebreakTotal));
        return round;
    }

    void interrupted(Map<String,String> pending, String season) {
        Map<String,Object> row = new LinkedHashMap<>();
        row.put("version", 1);
        row.put("mode", pending.get("PENDING_MATCH_TYPE"));
        row.put("difficulty", pending.get("PENDING_DIFFICULTY"));
        row.put("division", pending.get("PENDING_LEAGUE_DIVISION_ID"));
        row.put("leagueSeason", season);
        row.put("leagueGame", number(pending.get("PENDING_LEAGUE_GAME_NUMBER")));
        row.put("cup", pending.get("PENDING_TOURNAMENT_ID"));
        row.put("cupRound", number(pending.get("PENDING_TOURNAMENT_ROUND")));
        row.put("started", number(pending.get("PENDING_STARTED_AT")));
        row.put("recovered", System.currentTimeMillis());
        row.put("outcome", "interrupted");
        row.put("earnedPC", 0);
        row.put("roundScore", null);
        row.put("rounds", null);
        entries.add(json(row));
    }

    private static Long number(String value) {
        try { return Long.valueOf(value); } catch (NumberFormatException missing) { return null; }
    }

    private static List<String> names(List<? extends Card> cards) {
        List<String> result = new ArrayList<>();
        for (Card card : cards) result.add(card.getName());
        return result;
    }

    // Keep the payload ASCII so the existing platform-encoded saves round-trip every card name.
    private static String json(Object value) {
        if (value == null || value instanceof Number || value instanceof Boolean) return String.valueOf(value);
        if (value instanceof Map) {
            StringJoiner fields = new StringJoiner(",", "{", "}");
            ((Map<?,?>) value).forEach((key, item) -> fields.add(json(key) + ":" + json(item)));
            return fields.toString();
        }
        if (value instanceof List) {
            StringJoiner items = new StringJoiner(",", "[", "]");
            for (Object item : (List<?>) value) items.add(json(item));
            return items.toString();
        }
        String text = (String) value;
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch < 32 || ch > 126) out.append(String.format("\\u%04x", (int) ch));
            else {
                if (ch == '"' || ch == '\\') out.append('\\');
                out.append(ch);
            }
        }
        return out.append('"').toString();
    }
}
