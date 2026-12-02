package org.cis120.electiongame;

import static org.cis120.electiongame.CampaignObjective.*;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Campaign achievements whose progress can be proven from a slot's ordinary saved records. */
final class CampaignMilestones {
    // The Grand Tour keeps its original finish line when further eras join the rotation.
    private static final Set<String> ORIGINAL_ERAS = new HashSet<>(Arrays.asList(
            "FOUNDERS_GAUNTLET", "OLD_HICKORY_OPEN", "HOUSE_DIVIDED_CUP", "GILDED_AGE_INVITATIONAL",
            "BULL_MOOSE_CUP", "FIRESIDE_CLASSIC", "CONTAINMENT_CLASSIC", "MORNING_IN_AMERICA_BOWL",
            "NEW_MILLENNIUM_CUP", "TODAYS_TROPHY"));

    private final CampaignObjectiveProgress ledger;
    private final Map<CampaignObjective, Integer> increases = new EnumMap<>(CampaignObjective.class);

    CampaignMilestones(CampaignPlayer player, List<CampaignSet> sets) {
        ledger = player.getObjectiveProgress();
        raise(FIRST_ON_THE_BOARD, player.getWins());
        if (player.isCustomActiveDeckMode()) raise(FILL_THE_TICKET, 1); // Only a valid ten-card deck enables this mode.
        raise(GRASSROOTS_ORGANIZATION, player.getCollectionSize());
        raise(PRESIDENTIAL_MATERIAL, player.getCollectionSize());

        int administrations = 0;
        for (CampaignSet set : sets) {
            if (player.getSetCompletionCount(set.getId()) == 0) continue;
            if (set.isAdministration()) administrations++;
            else raise(HOUSE_EXCHANGE, 1);
        }
        raise(ONE_MORE_FOR_THE_CABINET, administrations);
        raise(CABINET_MEETING, administrations);

        int eras = 0;
        for (CampaignTournamentRecord record : player.getTournamentRecords()) {
            if (!record.hasWonTitle()) continue;
            raise(CUP_OF_THE_PEOPLE, 1);
            String id = record.getTournamentId();
            if (ORIGINAL_ERAS.contains(id)) eras++;
            if (id.startsWith("TAG_")) raise(SINGLE_ISSUE_VOTER, 1);
        }
        raise(THE_GRAND_TOUR, eras);

        for (CampaignLeagueRecord record : player.getLeagueRecords()) {
            if (record.getSeasonsPlayed() == 0) continue;
            raise(COUNTY_RETURNS, 1);
            if (record.getBestWins() == 10) raise(STRAIGHT_TICKET, 1);
            if (CampaignEconomy.LEAGUE_D1_ID.equals(record.getDivisionId()) && record.getBestWins() >= 9) {
                raise(NATIONAL_MANDATE, 1);
            }
        }
        // Older saves may still hold a finished, unclaimed season without a history entry.
        CampaignLeagueSeason season = player.getActiveLeagueSeason();
        if (season != null && season.isCompleted() && season.getSeasonLength() == 10) {
            raise(COUNTY_RETURNS, 1);
            if (season.getWins() == 10) raise(STRAIGHT_TICKET, 1);
            if (CampaignEconomy.LEAGUE_D1_ID.equals(season.getDivisionId()) && season.getWins() >= 9) {
                raise(NATIONAL_MANDATE, 1);
            }
        }
    }

    private void raise(CampaignObjective objective, int evidence) {
        int value = Math.min(evidence, objective.getTarget());
        if (value > ledger.get(objective)) increases.put(objective, value);
    }

    /** Stage new milestones with the save; a rejected write must not grant them in memory. */
    CampaignObjectiveProgress forSave() {
        if (increases.isEmpty()) return ledger;
        CampaignObjectiveProgress copy = ledger.copy();
        applyTo(copy);
        return copy;
    }

    void commit() {
        applyTo(ledger);
    }

    private void applyTo(CampaignObjectiveProgress progress) {
        for (Map.Entry<CampaignObjective, Integer> entry : increases.entrySet()) {
            CampaignObjective objective = entry.getKey();
            progress.add(objective.getId(), entry.getValue() - progress.get(objective), objective.getTarget());
        }
    }
}
