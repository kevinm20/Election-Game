package org.cis120.electiongame;

import java.util.Locale;

/** Selects the wrapper artwork and printed title for an earned pack. */
final class CampaignRewardPacksView {
    private CampaignRewardPacksView() { }

    static String wrapperName(CampaignMode.OpenedPack pack, CampaignSet set) {
        switch (pack.source) {
            case LEAGUE_REWARD: return "League Reward Pack";
            case TOURNAMENT_SOUVENIR: return "Tournament Souvenir Pack";
            case TOURNAMENT_CHAMPION: return "Tournament Champion Pack";
            case SET_REWARD: return set.isAdministration() ? "Presidential Pack" : "Set Reward Pack";
            default: return pack.name;
        }
    }

    static String wrapperPath(String name) {
        return "files/store/" + name.toLowerCase(Locale.ROOT).replace(' ', '-') + ".png";
    }

    static String packTitle(CampaignMode.OpenedPack pack, CampaignTournament tournament) {
        if (pack.source == CampaignCardRecord.Source.TOURNAMENT_SOUVENIR) return tournament.getSouvenirPackName();
        if (pack.source == CampaignCardRecord.Source.TOURNAMENT_CHAMPION) return tournament.getChampionPackName();
        return pack.name;
    }
}
