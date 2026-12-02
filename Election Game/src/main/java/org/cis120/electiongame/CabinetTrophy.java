package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One cabinet entry per catalog ID, including recorded titles retired from the catalog. */
final class CabinetTrophy {
    final String id, name, qualifier;
    int wins;
    boolean minimum, ambiguous;

    private CabinetTrophy(String id, String name, String qualifier) {
        this.id = id;
        this.name = name;
        this.qualifier = qualifier;
    }

    private static String key(String id) {
        return id.toUpperCase(Locale.ROOT);
    }

    private static CabinetTrophy retired(String id) {
        return new CabinetTrophy(id, id.replaceFirst("^TAG_", "").replace('_', ' '), "");
    }

    static List<CabinetTrophy> catalog(CampaignMode campaign) {
        Map<String, CabinetTrophy> tournaments = new HashMap<>(), leagues = new HashMap<>();
        for (CampaignTournament t : campaign.getAllTournaments()) {
            tournaments.put(key(t.getId()), new CabinetTrophy(t.getId(), t.getTournamentName(),
                    t.getPrimaryScopeTag() + (t.isTagTournament() ? " tag" : "")));
        }
        for (CampaignLeagueDivision d : campaign.getLeagueDivisions()) {
            leagues.put(key(d.getId()), new CabinetTrophy(d.getId(), d.getDisplayName(), "League"));
        }
        for (CampaignTournamentRecord record : campaign.getPlayer().getTournamentRecords()) {
            if (record.getTitles() > 0) tournaments.computeIfAbsent(key(record.getTournamentId()),
                    CabinetTrophy::retired).wins = record.getTitles();
        }
        for (CampaignLeagueRecord record : campaign.getLeagueRecords()) {
            if (record.getTitles() == 0) continue;
            CabinetTrophy t = leagues.computeIfAbsent(key(record.getDivisionId()), CabinetTrophy::retired);
            t.wins = record.getTitles();
            t.minimum = record.isTitleCountLowerBound();
        }
        List<CabinetTrophy> all = new ArrayList<>(leagues.values());
        all.addAll(tournaments.values());
        all.sort(Comparator.comparing((CabinetTrophy t) -> t.name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(t -> t.id));
        for (int i = 1; i < all.size(); i++) {
            if (all.get(i).name.equalsIgnoreCase(all.get(i - 1).name)) {
                all.get(i).ambiguous = all.get(i - 1).ambiguous = true;
            }
        }
        return all;
    }

    String result() {
        String count = wins == 0 ? "Unwon" : minimum ? wins + "+ wins" : wins + (wins == 1 ? " win" : " wins");
        return ambiguous && !qualifier.isEmpty() ? qualifier + " · " + count : count;
    }
}
