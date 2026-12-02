package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/** A bracket's scorecard and a receipt for rewards already credited to its owner. */
final class CampaignTournamentFinish {
    private final CampaignTournament tournament;
    private final List<String> scores;
    private final int totalPC;
    private final int finalRoundPC;
    private final int firstTitlePC;
    private final boolean firstTitle;
    private final int priorSouvenirCount;
    private final List<President> priorSouvenirCards;
    private final List<CampaignMode.OpenedPack> finalPacks;

    private CampaignTournamentFinish(CampaignTournament tournament, List<String> scores,
            int totalPC, int finalRoundPC, int firstTitlePC, boolean firstTitle,
            int priorSouvenirCount, List<President> priorCards, List<CampaignMode.OpenedPack> packs) {
        this.tournament = tournament;
        this.scores = copy(scores);
        this.totalPC = totalPC;
        this.finalRoundPC = finalRoundPC;
        this.firstTitlePC = firstTitlePC;
        this.firstTitle = firstTitle;
        this.priorSouvenirCount = priorSouvenirCount;
        this.priorSouvenirCards = copy(priorCards);
        this.finalPacks = copy(packs);
    }

    private static <T> List<T> copy(List<T> values) {
        return Collections.unmodifiableList(new ArrayList<>(values));
    }

    static CampaignTournamentFinish start(CampaignTournament tournament, int round) {
        // Older saves retain the stage reached, but no scores, credited amounts or card names.
        List<String> previousWins = new ArrayList<>();
        int previousCards = 0;
        for (int i = 1; i < round; i++) {
            previousWins.add("|Win");
            previousCards += CampaignEconomy.getTournamentRoundSouvenirCardCount(i);
        }
        return new CampaignTournamentFinish(tournament, previousWins, round == 1 ? 0 : -1,
                0, 0, false, previousCards, Collections.emptyList(), Collections.emptyList());
    }

    CampaignTournamentFinish record(String score, boolean won, boolean forfeited, int roundPC,
            boolean first, int bonusPC, List<CampaignMode.OpenedPack> packs) {
        List<String> results = new ArrayList<>(scores);
        results.add(score + "|" + (won ? "Win" : forfeited ? "Forfeit" : "Loss"));
        List<President> souvenirs = new ArrayList<>(priorSouvenirCards);
        boolean last = !won || results.size() == 3;
        if (!last) {
            for (CampaignMode.OpenedPack pack : packs) souvenirs.addAll(pack.cards);
        }
        return new CampaignTournamentFinish(tournament, results,
                totalPC < 0 ? -1 : totalPC + roundPC + bonusPC, roundPC, bonusPC, first,
                priorSouvenirCount + souvenirs.size() - priorSouvenirCards.size(), souvenirs,
                last ? packs : Collections.emptyList());
    }

    boolean isFinished() { return scores.size() == 3 || getWins() < scores.size(); }
    CampaignTournament getTournament() { return tournament; }
    boolean isFirstTitle() { return firstTitle; }
    int getWins() {
        int wins = 0;
        for (String score : scores) if (score.endsWith("|Win")) wins++;
        return wins;
    }
    List<String> getScores() { return scores; }
    int getTotalPC() { return totalPC; }
    int getFinalRoundPC() { return finalRoundPC; }
    int getFirstTitlePC() { return firstTitlePC; }
    int getPriorSouvenirCount() { return priorSouvenirCount; }
    List<President> getPriorSouvenirCards() { return priorSouvenirCards; }
    List<CampaignMode.OpenedPack> getFinalPacks() { return finalPacks; }

    // Card identities use the same URL-safe encoding as other edition-specific save fields.
    String toSaveString() {
        List<String> fields = new ArrayList<>();
        fields.add(String.join(",", scores).replace('–', '-'));
        fields.add(String.valueOf(totalPC));
        fields.add(String.valueOf(finalRoundPC));
        fields.add(String.valueOf(firstTitlePC));
        fields.add(String.valueOf(firstTitle));
        fields.add(String.valueOf(priorSouvenirCount));
        List<String> prior = new ArrayList<>();
        for (President card : priorSouvenirCards) prior.add(CampaignCardRecord.encodeText(card.getName()));
        fields.add(String.join(",", prior));
        for (CampaignMode.OpenedPack pack : finalPacks) {
            List<String> pulls = new ArrayList<>();
            for (int i = 0; i < pack.cards.size(); i++) {
                pulls.add((pack.duplicates.get(i) ? "1" : "0")
                        + CampaignCardRecord.encodeText(pack.cards.get(i).getName()));
            }
            fields.add(pack.source.name() + ":" + CampaignCardRecord.encodeText(pack.name)
                    + ":" + String.join(",", pulls));
        }
        return String.join(";", fields);
    }

    static CampaignTournamentFinish fromSaveString(CampaignTournament tournament, String text,
            Function<String, President> findCard) {
        String[] fields = text.split(";", -1);
        if (fields.length < 7 || fields.length > 9) throw new IllegalArgumentException("invalid tournament receipt");
        List<String> scores = new ArrayList<>();
        if (!fields[0].isEmpty()) {
            for (String score : fields[0].split(",", -1)) {
                if (!score.matches("([0-9]+-[0-9]+)?\\|(Win|Loss|Forfeit)") || scores.size() >= 3) {
                    throw new IllegalArgumentException("invalid tournament score");
                }
                scores.add(score.replace('-', '–'));
            }
        }
        List<President> prior = new ArrayList<>();
        if (!fields[6].isEmpty()) {
            for (String name : fields[6].split(",")) {
                President card = findCard.apply(CampaignCardRecord.decodeText(name));
                if (card != null) prior.add(card);
            }
        }
        List<CampaignMode.OpenedPack> packs = new ArrayList<>();
        for (int i = 7; i < fields.length; i++) {
            String[] pack = fields[i].split(":", -1);
            if (pack.length != 3) throw new IllegalArgumentException("invalid tournament pack");
            List<President> cards = new ArrayList<>();
            List<Boolean> duplicates = new ArrayList<>();
            for (String pull : pack[2].split(",")) {
                if (pull.length() < 2) throw new IllegalArgumentException("invalid tournament pull");
                President card = findCard.apply(CampaignCardRecord.decodeText(pull.substring(1)));
                if (card != null) {
                    cards.add(card);
                    duplicates.add(pull.charAt(0) == '1');
                }
            }
            if (!cards.isEmpty()) {
                packs.add(new CampaignMode.OpenedPack(CampaignCardRecord.decodeText(pack[1]),
                        CampaignCardRecord.Source.valueOf(pack[0]), cards, duplicates));
            }
        }
        return new CampaignTournamentFinish(tournament, scores, Integer.parseInt(fields[1]),
                Integer.parseInt(fields[2]), Integer.parseInt(fields[3]), Boolean.parseBoolean(fields[4]),
                Integer.parseInt(fields[5]), prior, packs);
    }
}
