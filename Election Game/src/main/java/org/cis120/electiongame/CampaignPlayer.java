package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Stores the player's persistent Campaign Mode progress.
 * v15.3 adds one unified CampaignCardRecord map for acquisition history.
 * v15.5 applies compact playable-match usage summaries to those records.
 *
 * This class should stay UI-free: no Swing, no console input, no pack logic.
 * CampaignMode can use this object to ask, "what does the player have?" and
 * to make controlled changes like adding PC or adding a President card.
 */
public class CampaignPlayer {

    public static final String ACTIVE_DECK_MODE_AUTO = "AUTO";
    public static final String ACTIVE_DECK_MODE_CUSTOM = "CUSTOM";

    private static final int ACTIVE_DECK_SIZE = 10;
    private static final int STARTING_HAND_SIZE = 5;

    CampaignMatchHistory matchHistory = new CampaignMatchHistory();
    private String name;
    private int pc;
    private int wins;
    private int losses;
    private List<President> presidentCollection;
    private List<President> activeDeck;
    private List<President> customActiveDeck;
    private String activeDeckMode;
    private long totalPlayTimeMillis;
    private Map<String, CampaignTournamentRecord> tournamentRecords;
    private CampaignLeagueSeason activeLeagueSeason;
    private Map<String, CampaignLeagueRecord> leagueRecords;
    private Map<String, CampaignCardRecord> cardRecords;
    // These counts exclude the permanent first copy in presidentCollection.
    private final Map<String, Integer> duplicateCounts = new HashMap<>();
    private final Map<String, Integer> setCompletions = new HashMap<>();
    private final CampaignObjectiveProgress objectiveProgress = new CampaignObjectiveProgress();

    public CampaignObjectiveProgress getObjectiveProgress() {
        return objectiveProgress;
    }

    /**
     * Creates a campaign player with 0 starting PC.
     */
    public CampaignPlayer(String name) {
        this(name, 0);
    }

    /**
     * Creates a campaign player with the requested starting PC.
     */
    public CampaignPlayer(String name, int startingPC) {
        this.name = cleanName(name);
        this.pc = Math.max(0, startingPC);
        this.wins = 0;
        this.losses = 0;
        this.presidentCollection = new ArrayList<President>();
        this.activeDeck = new ArrayList<President>();
        this.customActiveDeck = new ArrayList<President>();
        this.activeDeckMode = ACTIVE_DECK_MODE_AUTO;
        this.totalPlayTimeMillis = 0L;
        this.tournamentRecords = new HashMap<String, CampaignTournamentRecord>();
        this.activeLeagueSeason = null;
        this.leagueRecords = new HashMap<String, CampaignLeagueRecord>();
        this.cardRecords = new HashMap<String, CampaignCardRecord>();
    }

    /*** BASIC GETTERS / SETTERS ***/

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = cleanName(name);
    }

    public int getPC() {
        return pc;
    }

    /**
     * Backward-compatible alias for older CampaignMode versions.
     */
    public int getMoney() {
        return getPC();
    }

    /**
     * Returns a defensive copy so outside classes cannot accidentally mutate the
     * collection without going through CampaignPlayer methods.
     */
    public List<President> getPresidentCollection() {
        return new ArrayList<President>(presidentCollection);
    }

    public int getCollectionSize() {
        return presidentCollection.size();
    }

    /*** PC METHODS ***/

    public void addPC(int amount) {
        if (amount <= 0) {
            return;
        }
        pc += amount;
    }

    /**
     * Backward-compatible alias for older CampaignMode versions.
     */
    public void addMoney(int amount) {
        addPC(amount);
    }

    /**
     * Attempts to spend PC. Returns true if successful and false if the player
     * cannot afford it.
     */
    public boolean spendPC(int amount) {
        if (amount < 0) {
            return false;
        }
        if (pc < amount) {
            return false;
        }
        pc -= amount;
        return true;
    }

    /**
     * Backward-compatible alias for older CampaignMode versions.
     */
    public boolean spendMoney(int amount) {
        return spendPC(amount);
    }

    /**
     * Useful for loading save files or test setup.
     */
    public void setPC(int pc) {
        this.pc = Math.max(0, pc);
    }

    /**
     * Backward-compatible alias for older CampaignMode versions.
     */
    public void setMoney(int money) {
        setPC(money);
    }


    /*** RECORD / MATCH HISTORY METHODS ***/

    public int getWins() {
        return wins;
    }

    public int getLosses() {
        return losses;
    }

    public int getTotalMatches() {
        return wins + losses;
    }

    public double getWinPercentage() {
        int totalMatches = getTotalMatches();
        if (totalMatches == 0) {
            return 0.0;
        }
        return (wins * 100.0) / totalMatches;
    }

    public void recordWin() {
        wins++;
    }

    public void recordLoss() {
        losses++;
    }

    public void recordMatch(boolean won) {
        if (won) {
            recordWin();
        } else {
            recordLoss();
        }
    }

    /**
     * Useful for loading save files or resetting campaign test state.
     */
    public void setRecord(int wins, int losses) {
        this.wins = Math.max(0, wins);
        this.losses = Math.max(0, losses);
    }

    public String getRecordSummary() {
        return wins + "-" + losses + " (" + String.format("%.1f", getWinPercentage()) + "%)";
    }

    /*** PLAY TIME METHODS ***/

    public long getTotalPlayTimeMillis() {
        return Math.max(0L, totalPlayTimeMillis);
    }

    public long getTotalPlayTimeMinutes() {
        return getTotalPlayTimeMillis() / 60000L;
    }

    public void setTotalPlayTimeMillis(long totalPlayTimeMillis) {
        this.totalPlayTimeMillis = Math.max(0L, totalPlayTimeMillis);
    }

    public void addPlayTimeMillis(long additionalMillis) {
        if (additionalMillis <= 0L) {
            return;
        }
        totalPlayTimeMillis = Math.max(0L, totalPlayTimeMillis + additionalMillis);
    }

    public String getFormattedPlayTime() {
        return formatPlayTime(totalPlayTimeMillis);
    }

    public static String formatPlayTime(long millis) {
        long totalMinutes = Math.max(0L, millis) / 60000L;
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        if (hours <= 0L) {
            return totalMinutes + " min";
        }
        return hours + "h " + minutes + "m";
    }


    /*** TOURNAMENT RECORD METHODS ***/

    public CampaignTournamentRecord getTournamentRecord(String tournamentId) {
        String cleanId = cleanTournamentId(tournamentId);
        if (cleanId.isEmpty()) {
            return new CampaignTournamentRecord("");
        }

        CampaignTournamentRecord record = tournamentRecords.get(cleanId);
        if (record == null) {
            record = new CampaignTournamentRecord(cleanId);
            tournamentRecords.put(cleanId, record);
        }
        return record;
    }

    public List<CampaignTournamentRecord> getTournamentRecords() {
        return new ArrayList<CampaignTournamentRecord>(tournamentRecords.values());
    }

    public void setTournamentRecords(List<CampaignTournamentRecord> records) {
        tournamentRecords.clear();
        if (records == null) {
            return;
        }
        for (CampaignTournamentRecord record : records) {
            if (record == null || record.getTournamentId() == null
                    || record.getTournamentId().trim().isEmpty()) {
                continue;
            }
            tournamentRecords.put(cleanTournamentId(record.getTournamentId()), record);
        }
    }

    public void recordTournamentAttemptStarted(String tournamentId) {
        getTournamentRecord(tournamentId).recordAttemptStarted();
    }

    public void recordTournamentRoundWin(String tournamentId, int roundNumber) {
        getTournamentRecord(tournamentId).recordRoundWin(roundNumber);
    }

    public void recordTournamentRoundLoss(String tournamentId, int roundNumber, boolean forfeited) {
        getTournamentRecord(tournamentId).recordRoundLoss(roundNumber, forfeited);
    }

    public boolean hasTournamentTitle(String tournamentId) {
        return getTournamentRecord(tournamentId).hasWonTitle();
    }

    public int getTournamentTitleCount() {
        int titles = 0;
        for (CampaignTournamentRecord record : tournamentRecords.values()) {
            if (record != null && record.getTitles() > 0) {
                titles++;
            }
        }
        return titles;
    }

    public int getTotalTournamentAttempts() {
        int attempts = 0;
        for (CampaignTournamentRecord record : tournamentRecords.values()) {
            if (record != null) {
                attempts += record.getAttempts();
            }
        }
        return attempts;
    }

    public int getTotalTournamentTitles() {
        int titles = 0;
        for (CampaignTournamentRecord record : tournamentRecords.values()) {
            if (record != null) {
                titles += record.getTitles();
            }
        }
        return titles;
    }

    public String getTournamentRecordsSaveString() {
        StringBuilder builder = new StringBuilder();
        boolean first = true;
        ArrayList<String> ids = new ArrayList<String>(tournamentRecords.keySet());
        Collections.sort(ids);
        for (String id : ids) {
            CampaignTournamentRecord record = tournamentRecords.get(id);
            if (record == null) {
                continue;
            }
            if (!first) {
                builder.append(";");
            }
            builder.append(record.toSaveString());
            first = false;
        }
        return builder.toString();
    }

    public void loadTournamentRecordsFromSaveString(String saveString) {
        tournamentRecords.clear();
        if (saveString == null || saveString.trim().isEmpty()) {
            return;
        }

        String[] rows = saveString.split(";");
        for (String row : rows) {
            CampaignTournamentRecord record = CampaignTournamentRecord.fromSaveString(row);
            if (record != null && record.getTournamentId() != null
                    && !record.getTournamentId().trim().isEmpty()) {
                tournamentRecords.put(cleanTournamentId(record.getTournamentId()), record);
            }
        }
    }

    private String cleanTournamentId(String tournamentId) {
        return tournamentId == null ? "" : tournamentId.trim().toUpperCase();
    }

    /*** LEAGUE MODE METHODS ***/

    public CampaignLeagueSeason getActiveLeagueSeason() {
        return activeLeagueSeason;
    }

    public boolean hasActiveLeagueSeason() {
        return activeLeagueSeason != null && !activeLeagueSeason.isRewardClaimed();
    }

    public void setActiveLeagueSeason(CampaignLeagueSeason season) {
        activeLeagueSeason = season;
    }

    public void clearActiveLeagueSeason() {
        activeLeagueSeason = null;
    }

    public CampaignLeagueRecord getLeagueRecord(String divisionId) {
        String cleanId = cleanLeagueDivisionId(divisionId);
        if (cleanId.isEmpty()) {
            return new CampaignLeagueRecord("");
        }

        CampaignLeagueRecord record = leagueRecords.get(cleanId);
        if (record == null) {
            record = new CampaignLeagueRecord(cleanId);
            leagueRecords.put(cleanId, record);
        }
        return record;
    }

    public List<CampaignLeagueRecord> getLeagueRecords() {
        return new ArrayList<CampaignLeagueRecord>(leagueRecords.values());
    }

    public void setLeagueRecords(List<CampaignLeagueRecord> records) {
        leagueRecords.clear();
        if (records == null) {
            return;
        }
        for (CampaignLeagueRecord record : records) {
            if (record == null || record.getDivisionId() == null
                    || record.getDivisionId().trim().isEmpty()) {
                continue;
            }
            leagueRecords.put(cleanLeagueDivisionId(record.getDivisionId()), record);
        }
    }

    public void recordCompletedLeagueSeason(CampaignLeagueSeason season) {
        if (season == null || !season.isCompleted() || season.isHistoryRecorded()) {
            return;
        }
        getLeagueRecord(season.getDivisionId()).recordCompletedSeason(season);
        season.setHistoryRecorded(true);
    }

    public String getActiveLeagueSeasonSaveString() {
        if (activeLeagueSeason == null || activeLeagueSeason.isRewardClaimed()) {
            return "";
        }
        return activeLeagueSeason.toSaveString();
    }

    public void loadActiveLeagueSeasonFromSaveString(String saveString) {
        activeLeagueSeason = CampaignLeagueSeason.fromSaveString(saveString);
        if (activeLeagueSeason != null && activeLeagueSeason.isRewardClaimed()) {
            activeLeagueSeason = null;
        }
    }

    public String getLeagueRecordsSaveString() {
        StringBuilder builder = new StringBuilder();
        boolean first = true;
        ArrayList<String> ids = new ArrayList<String>(leagueRecords.keySet());
        Collections.sort(ids);
        for (String id : ids) {
            CampaignLeagueRecord record = leagueRecords.get(id);
            if (record == null) {
                continue;
            }
            if (!first) {
                builder.append(";");
            }
            builder.append(record.toSaveString());
            first = false;
        }
        return builder.toString();
    }

    public void loadLeagueRecordsFromSaveString(String saveString) {
        leagueRecords.clear();
        if (saveString == null || saveString.trim().isEmpty()) {
            return;
        }

        String[] rows = saveString.split(";");
        for (String row : rows) {
            CampaignLeagueRecord record = CampaignLeagueRecord.fromSaveString(row);
            if (record != null && record.getDivisionId() != null
                    && !record.getDivisionId().trim().isEmpty()) {
                leagueRecords.put(cleanLeagueDivisionId(record.getDivisionId()), record);
            }
        }
    }

    private String cleanLeagueDivisionId(String divisionId) {
        return CampaignLeagueDivision.cleanId(divisionId);
    }

    /*** PRESIDENT COLLECTION METHODS ***/

    /**
     * Compatibility overload for tests, simulators, and old callers that do not
     * know how the card was acquired.
     */
    public boolean addPresident(President president) {
        return addPresident(
                president,
                CampaignCardRecord.Source.UNKNOWN,
                CampaignCardRecord.UNKNOWN_TIME,
                CampaignCardRecord.UNKNOWN_TIME
        );
    }

    /**
     * Adds a new card and records its first acquisition for this Campaign save.
     * A duplicate attempt never changes the original first-acquisition history.
     */
    public boolean addPresident(
            President president,
            CampaignCardRecord.Source source,
            long acquiredAtCampaignMillis,
            long acquiredAtEpochMillis
    ) {
        if (president == null) {
            return false;
        }
        if (ownsPresident(president)) {
            return false;
        }

        recordNewPresident(president, source, acquiredAtCampaignMillis, acquiredAtEpochMillis);
        sortPresidentCollectionByAverage();
        updateActiveDeck();
        return true;
    }

    private void recordNewPresident(President president, CampaignCardRecord.Source source,
            long acquiredAtCampaignMillis, long acquiredAtEpochMillis) {
        presidentCollection.add(president);
        CampaignCardRecord record = getOrCreateCardRecordInternal(president.getName());
        record.recordFirstAcquisition(
                source,
                acquiredAtCampaignMillis,
                acquiredAtEpochMillis
        );
    }

    /**
     * Adds several Presidents and returns how many were actually new.
     */
    public int addPresidents(List<President> presidents) {
        if (presidents == null || presidents.isEmpty()) {
            return 0;
        }

        Set<String> ownedNames = new TreeSet<>(Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER));
        for (President owned : presidentCollection) {
            ownedNames.add(owned.getName());
        }
        int newCards = 0;
        for (President president : presidents) {
            if (president != null && ownedNames.add(president.getName())) {
                recordNewPresident(president, CampaignCardRecord.Source.UNKNOWN,
                        CampaignCardRecord.UNKNOWN_TIME, CampaignCardRecord.UNKNOWN_TIME);
                newCards++;
            }
        }
        if (newCards > 0) {
            sortPresidentCollectionByAverage();
            updateActiveDeck();
        }
        return newCards;
    }

    public int getDuplicateCount(President president) {
        return president == null ? 0 : getDuplicateCount(president.getName());
    }

    public int getDuplicateCount(String cardName) {
        return duplicateCounts.getOrDefault(cardRecordKey(cardName), 0);
    }

    public boolean addDuplicate(President president) {
        if (!ownsPresident(president)) {
            return false;
        }
        return incrementCount(duplicateCounts, cardRecordKey(president.getName()));
    }

    /** Validates all quantities before spending any copies. The first copy is never available here. */
    public boolean removeDuplicates(Map<String, Integer> requested) {
        if (requested == null) {
            return false;
        }
        Map<String, Integer> remaining = new HashMap<>();
        for (Map.Entry<String, Integer> entry : requested.entrySet()) {
            String key = cardRecordKey(entry.getKey());
            Integer quantity = entry.getValue();
            int available = duplicateCounts.getOrDefault(key, 0);
            if (key.isEmpty() || remaining.containsKey(key) || quantity == null
                    || quantity <= 0 || quantity > available) {
                return false;
            }
            remaining.put(key, available - quantity);
        }
        for (Map.Entry<String, Integer> entry : remaining.entrySet()) {
            if (entry.getValue() == 0) {
                duplicateCounts.remove(entry.getKey());
            } else {
                duplicateCounts.put(entry.getKey(), entry.getValue());
            }
        }
        return true;
    }

    public int getSetCompletionCount(String setId) {
        return setCompletions.getOrDefault(cardRecordKey(setId), 0);
    }

    public boolean recordSetCompletion(String setId) {
        return incrementCount(setCompletions, cardRecordKey(setId));
    }

    private static boolean incrementCount(Map<String, Integer> counts, String key) {
        int current = counts.getOrDefault(key, 0);
        if (key.isEmpty() || current == Integer.MAX_VALUE) {
            return false;
        }
        counts.put(key, current + 1);
        return true;
    }

    String getDuplicateCountsSaveString() {
        return encodeCounts(duplicateCounts);
    }

    String getSetCompletionsSaveString() {
        return encodeCounts(setCompletions);
    }

    private static String encodeCounts(Map<String, Integer> counts) {
        StringBuilder encoded = new StringBuilder();
        for (Map.Entry<String, Integer> entry : new TreeMap<>(counts).entrySet()) {
            if (encoded.length() > 0) {
                encoded.append(';');
            }
            encoded.append(CampaignCardRecord.encodeText(entry.getKey())).append(':').append(entry.getValue());
        }
        return encoded.toString();
    }

    static Map<String, Integer> decodeCounts(String encoded) {
        Map<String, Integer> result = new HashMap<>();
        if (encoded == null || encoded.isEmpty()) {
            return result;
        }
        for (String row : encoded.split(";", -1)) {
            int split = row.indexOf(':');
            if (split <= 0 || split == row.length() - 1) {
                throw new IllegalArgumentException("invalid Set inventory entry");
            }
            String key = CampaignCardRecord.normalizeCardName(CampaignCardRecord.decodeText(row.substring(0, split)));
            int count = Integer.parseInt(row.substring(split + 1));
            if (key.isEmpty() || count <= 0 || result.put(key, count) != null) {
                throw new IllegalArgumentException("invalid or repeated Set inventory count");
            }
        }
        return result;
    }

    /** Called after ownership is restored. Cards removed from the catalog cannot supply duplicates. */
    void loadSetInventory(Map<String, Integer> loadedDuplicates, Map<String, Integer> loadedCompletions) {
        duplicateCounts.clear();
        for (President owned : presidentCollection) {
            String key = cardRecordKey(owned.getName());
            Integer quantity = loadedDuplicates.get(key);
            if (quantity != null) {
                duplicateCounts.put(key, quantity);
            }
        }
        setCompletions.clear();
        setCompletions.putAll(loadedCompletions);
    }

    /** Inventory state affected by a pack opening, quicksell or Set redemption. */
    static final class InventorySnapshot {
        private final int pc;
        private final List<President> owned;
        private final Map<String, CampaignCardRecord> records;
        private final Map<String, Integer> duplicates;
        private final Map<String, Integer> completions;

        private InventorySnapshot(CampaignPlayer player) {
            pc = player.pc;
            owned = new ArrayList<>(player.presidentCollection);
            records = new HashMap<>();
            for (Map.Entry<String, CampaignCardRecord> entry : player.cardRecords.entrySet()) {
                records.put(entry.getKey(), entry.getValue().copy());
            }
            duplicates = new HashMap<>(player.duplicateCounts);
            completions = new HashMap<>(player.setCompletions);
        }
    }

    InventorySnapshot snapshotInventory() {
        return new InventorySnapshot(this);
    }

    void restoreInventory(InventorySnapshot snapshot) {
        pc = snapshot.pc;
        presidentCollection.clear();
        presidentCollection.addAll(snapshot.owned);
        cardRecords.clear();
        cardRecords.putAll(snapshot.records);
        duplicateCounts.clear();
        duplicateCounts.putAll(snapshot.duplicates);
        setCompletions.clear();
        setCompletions.putAll(snapshot.completions);
        updateActiveDeck();
    }

    /*** V15.3 CAMPAIGN CARD RECORD METHODS ***/

    public CampaignCardRecord getCardRecord(President president) {
        return president == null ? null : getCardRecord(president.getName());
    }

    public CampaignCardRecord getCardRecord(String presidentName) {
        CampaignCardRecord record = cardRecords.get(cardRecordKey(presidentName));
        return record == null ? null : record.copy();
    }

    public List<CampaignCardRecord> getCardRecords() {
        ArrayList<CampaignCardRecord> records = new ArrayList<CampaignCardRecord>();
        for (CampaignCardRecord record : cardRecords.values()) {
            if (record != null) {
                records.add(record.copy());
            }
        }
        Collections.sort(records, new Comparator<CampaignCardRecord>() {
            @Override
            public int compare(CampaignCardRecord r1, CampaignCardRecord r2) {
                String name1 = r1 == null ? "" : r1.getCardName();
                String name2 = r2 == null ? "" : r2.getCardName();
                return name1.compareToIgnoreCase(name2);
            }
        });
        return records;
    }

    public boolean isCardFavorite(President president) {
        return president != null && isCardFavorite(president.getName());
    }

    public boolean isCardFavorite(String presidentName) {
        CampaignCardRecord record = cardRecords.get(cardRecordKey(presidentName));
        return record != null && record.isFavorite();
    }

    /**
     * Backend support for the v15.4 favorite UI. The record can outlive current
     * ownership so history remains intact if Sets later consume and return cards.
     */
    public boolean setCardFavorite(String presidentName, boolean favorite) {
        CampaignCardRecord record = cardRecords.get(cardRecordKey(presidentName));
        if (record == null) {
            return false;
        }
        record.setFavorite(favorite);
        return true;
    }

    public boolean setCardFavorite(President president, boolean favorite) {
        return president != null && setCardFavorite(president.getName(), favorite);
    }

    public List<President> getFavoritePresidents() {
        ArrayList<President> favorites = new ArrayList<President>();
        for (President president : presidentCollection) {
            if (president != null && isCardFavorite(president)) {
                favorites.add(president);
            }
        }
        return favorites;
    }

    /**
     * Saves every historical record, not only currently owned cards. That keeps
     * the format ready for future Sets/card-removal systems without changing the
     * meaning of "first acquired".
     */
    public String getCardRecordsSaveString() {
        ArrayList<String> keys = new ArrayList<String>(cardRecords.keySet());
        Collections.sort(keys);

        StringBuilder builder = new StringBuilder();
        boolean first = true;
        for (String key : keys) {
            CampaignCardRecord record = cardRecords.get(key);
            if (record == null || record.getCardName().trim().isEmpty()) {
                continue;
            }
            if (!first) {
                builder.append(";");
            }
            builder.append(record.toSaveString());
            first = false;
        }
        return builder.toString();
    }

    /**
     * Loads v15.3+ records. Bad individual rows are skipped rather than blocking
     * the whole campaign. Any owned card missing a valid row receives a Legacy
     * Save fallback record.
     */
    public void loadCardRecordsFromSaveString(String saveString) {
        HashMap<String, CampaignCardRecord> loaded =
                new HashMap<String, CampaignCardRecord>();

        if (saveString != null && !saveString.trim().isEmpty()) {
            String[] rows = saveString.split(";");
            for (String row : rows) {
                CampaignCardRecord record = CampaignCardRecord.fromSaveString(row);
                if (record == null || record.getCardName().trim().isEmpty()) {
                    continue;
                }
                loaded.put(cardRecordKey(record.getCardName()), record);
            }
        }

        cardRecords.clear();
        cardRecords.putAll(loaded);
        ensureOwnedCardRecordsHaveLegacyFallback();
    }

    public void clearAllCardRecords() {
        cardRecords.clear();
    }

    /**
     * Applies v15.5 statistics from one completed playable Campaign match.
     * Sim/Test Mode results are intentionally ignored so developer simulations
     * cannot contaminate the player's personal card history.
     *
     * @return number of distinct card records updated
     */
    public int applyPlayableCardUsage(
            CampaignMatchResult result,
            long usedAtCampaignMillis,
            long usedAtEpochMillis,
            boolean tournamentTitleWon
    ) {
        return applyPlayableCardUsage(
                result, usedAtCampaignMillis, usedAtEpochMillis,
                tournamentTitleWon, ""
        );
    }

    public int applyPlayableCardUsage(
            CampaignMatchResult result,
            long usedAtCampaignMillis,
            long usedAtEpochMillis,
            boolean tournamentTitleWon,
            String leagueSeasonKey
    ) {
        if (result == null || !result.shouldApplyCampaignResult()) {
            return 0;
        }

        CampaignMatchConfig config = result.getConfig();
        if (config == null || !config.isPlayableExecutionMode()) {
            return 0;
        }

        int updatedRecords = 0;
        for (CampaignMatchResult.CardUsageSummary summary : result.getCardUsageSummaries()) {
            if (summary == null || summary.getCardName() == null
                    || summary.getCardName().trim().isEmpty()
                    || summary.getTimesPlayed() <= 0) {
                continue;
            }

            CampaignCardRecord record = getOrCreateCardRecordInternal(summary.getCardName());
            record.recordPlayableMatchUsage(
                    config.getMatchType(),
                    result.didPlayerWin(),
                    summary.getTimesPlayed(),
                    summary.getTimesWon(),
                    summary.getTimesLost(),
                    summary.getMarqueePlays(),
                    summary.getTotalScore(),
                    summary.getHighestScore(),
                    summary.getElectionYearWins(),
                    summary.getPolicyPlayCounts(),
                    usedAtCampaignMillis,
                    usedAtEpochMillis,
                    tournamentTitleWon,
                    leagueSeasonKey
            );
            updatedRecords++;
        }
        return updatedRecords;
    }

    private CampaignCardRecord getOrCreateCardRecordInternal(String presidentName) {
        String key = cardRecordKey(presidentName);
        CampaignCardRecord record = cardRecords.get(key);
        if (record == null) {
            record = CampaignCardRecord.unknown(presidentName);
            cardRecords.put(key, record);
        }
        return record;
    }

    private void ensureOwnedCardRecordsHaveLegacyFallback() {
        for (President president : presidentCollection) {
            if (president == null) {
                continue;
            }
            String key = cardRecordKey(president.getName());
            if (!cardRecords.containsKey(key)) {
                cardRecords.put(key, CampaignCardRecord.legacy(president.getName()));
            }
        }
    }

    private String cardRecordKey(String presidentName) {
        return CampaignCardRecord.normalizeCardName(presidentName);
    }

    public boolean ownsPresident(President president) {
        if (president == null) {
            return false;
        }

        for (President owned : presidentCollection) {
            if (samePresident(owned, president)) {
                return true;
            }
        }
        return false;
    }

    public boolean ownsPresident(String presidentName) {
        return findOwnedPresident(presidentName) != null;
    }

    int countOwnedForTournament(CampaignTournament tournament) {
        int count = 0;
        for (President owned : presidentCollection) {
            if (tournament.matchesPresident(owned)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Default Campaign Mode collection order: strongest weighted-average cards first.
     *
     * This mutates the internal collection order on purpose. That way every later
     * collection display, save file, or deck-building screen sees the same stable
     * rating-sorted order without needing to re-sort every time.
     */
    public void sortPresidentCollectionByAverage() {
        Collections.sort(presidentCollection, presidentAverageComparator());
    }

    /**
     * Backward-compatible alias. PC value is currently a monotonic function of
     * weighted average, but the gameplay-facing default sort is now weighted average.
     */
    public void sortPresidentCollectionByValue() {
        sortPresidentCollectionByAverage();
    }

    public void sortPresidentCollectionByName() {
        Collections.sort(presidentCollection, new Comparator<President>() {
            @Override
            public int compare(President p1, President p2) {
                String name1 = p1 == null ? "" : p1.getName();
                String name2 = p2 == null ? "" : p2.getName();
                return name1.compareToIgnoreCase(name2);
            }
        });
        updateActiveDeck();
    }

    /**
     * Simple console-friendly collection display for CampaignMode.main testing.
     */
    public String getCollectionSummary() {
        StringBuilder summary = new StringBuilder();
        summary.append(name).append("'s Card Collection (")
                .append(presidentCollection.size()).append(" cards):");

        if (presidentCollection.isEmpty()) {
            summary.append("\n  [empty]");
            return summary.toString();
        }

        for (President president : presidentCollection) {
            summary.append("\n  - ").append(president.toString())
                    .append(" | Avg: ")
                    .append(String.format("%.2f", president.getAv()));
        }
        return summary.toString();
    }

    public void printCollection() {
        System.out.println(getCollectionSummary());
    }

    /**
     * Clears current ownership while preserving lifetime card records. A truly
     * new campaign creates a new CampaignPlayer; future Sets can remove cards
     * without erasing their acquisition history.
     */
    public void clearPresidentCollection() {
        presidentCollection.clear();
        duplicateCounts.clear();
        updateActiveDeck();
    }

    /*** ACTIVE DECK METHODS ***/

    /**
     * Rebuilds the current active deck from the selected deck mode. Auto mode
     * always uses the player's best 10 owned Presidents. Custom mode uses the
     * saved custom deck and only falls back to a smaller/incomplete deck if the
     * custom list itself is incomplete.
     */
    private void updateActiveDeck() {
        activeDeck.clear();

        if (isCustomActiveDeckMode()) {
            syncCustomActiveDeckWithCollection();
            activeDeck.addAll(customActiveDeck);
            return;
        }

        List<President> bestPresidents = getBestPresidents(ACTIVE_DECK_SIZE);
        activeDeck.addAll(bestPresidents);
    }

    /**
     * Returns a defensive copy of the current active deck.
     */
    public List<President> getActiveDeck() {
        updateActiveDeck();
        return new ArrayList<President>(activeDeck);
    }

    public int getActiveDeckSize() {
        updateActiveDeck();
        return activeDeck.size();
    }

    public int getActiveDeckMaxSize() {
        return ACTIVE_DECK_SIZE;
    }

    public String getActiveDeckMode() {
        return activeDeckMode;
    }

    public String getActiveDeckModeLabel() {
        return isCustomActiveDeckMode() ? "Custom" : "Auto-Best";
    }

    public boolean isAutoActiveDeckMode() {
        return ACTIVE_DECK_MODE_AUTO.equals(activeDeckMode);
    }

    public boolean isCustomActiveDeckMode() {
        return ACTIVE_DECK_MODE_CUSTOM.equals(activeDeckMode);
    }

    public void setActiveDeckAutoMode() {
        activeDeckMode = ACTIVE_DECK_MODE_AUTO;
        updateActiveDeck();
    }

    public boolean setActiveDeckMode(String mode) {
        if (mode == null || mode.trim().isEmpty()
                || ACTIVE_DECK_MODE_AUTO.equalsIgnoreCase(mode.trim())) {
            setActiveDeckAutoMode();
            return true;
        }

        if (ACTIVE_DECK_MODE_CUSTOM.equalsIgnoreCase(mode.trim())) {
            if (customActiveDeck.size() != ACTIVE_DECK_SIZE) {
                return false;
            }
            activeDeckMode = ACTIVE_DECK_MODE_CUSTOM;
            updateActiveDeck();
            return true;
        }

        return false;
    }

    /**
     * Saves an exact custom active deck. The deck must contain 10 unique owned
     * Presidents. This protects quick matches from accidentally launching with
     * invalid cards or duplicates.
     */
    public boolean setCustomActiveDeck(List<President> presidents) {
        if (presidents == null || presidents.size() != ACTIVE_DECK_SIZE) {
            return false;
        }

        ArrayList<President> cleanedDeck = new ArrayList<President>();
        for (President president : presidents) {
            if (president == null || !ownsPresident(president) || containsPresident(cleanedDeck, president)) {
                return false;
            }
            cleanedDeck.add(president);
        }

        customActiveDeck.clear();
        customActiveDeck.addAll(cleanedDeck);
        activeDeckMode = ACTIVE_DECK_MODE_CUSTOM;
        updateActiveDeck();
        return true;
    }

    public List<President> getCustomActiveDeck() {
        syncCustomActiveDeckWithCollection();
        return new ArrayList<President>(customActiveDeck);
    }

    public String getCustomActiveDeckCsv() {
        syncCustomActiveDeckWithCollection();
        StringBuilder builder = new StringBuilder();
        for (President president : customActiveDeck) {
            if (president == null) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(",");
            }
            builder.append(president.getName());
        }
        return builder.toString();
    }

    private void syncCustomActiveDeckWithCollection() {
        if (customActiveDeck == null) {
            customActiveDeck = new ArrayList<President>();
        }

        ArrayList<President> syncedDeck = new ArrayList<President>();
        for (President customCard : customActiveDeck) {
            President ownedCard = findOwnedPresident(customCard == null ? null : customCard.getName());
            if (ownedCard != null && !containsPresident(syncedDeck, ownedCard)) {
                syncedDeck.add(ownedCard);
            }
        }
        customActiveDeck = syncedDeck;
    }

    President findOwnedPresident(String presidentName) {
        if (presidentName == null) {
            return null;
        }

        for (President owned : presidentCollection) {
            if (owned != null && presidentName.equalsIgnoreCase(owned.getName())) {
                return owned;
            }
        }
        return null;
    }

    private boolean containsPresident(List<President> presidents, President target) {
        if (presidents == null || target == null) {
            return false;
        }
        for (President president : presidents) {
            if (samePresident(president, target)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the best N Presidents owned, sorted by weighted average descending.
     */
    public List<President> getBestPresidents(int count) {
        List<President> sorted = new ArrayList<President>(presidentCollection);
        Collections.sort(sorted, presidentAverageComparator());

        int resultSize = Math.min(Math.max(0, count), sorted.size());
        return new ArrayList<President>(sorted.subList(0, resultSize));
    }

    /**
     * Campaign Mode Active Deck strength.
     *
     * This rewards full 10-card roster depth while still giving extra weight to
     * the cards most likely to decide rounds:
     *   30% = average of best 5 cards
     *   70% = average of full active deck, up to 10 cards
     */
    public double getActiveDeckStrength() {
        updateActiveDeck();
        if (activeDeck.isEmpty()) {
            return 0.0;
        }

        List<President> strengthDeck = new ArrayList<President>(activeDeck);
        Collections.sort(strengthDeck, presidentAverageComparator());

        double topFiveAverage = averagePresidentRating(strengthDeck, Math.min(STARTING_HAND_SIZE, strengthDeck.size()));
        double fullDeckAverage = averagePresidentRating(strengthDeck, strengthDeck.size());

        return (0.30 * topFiveAverage) + (0.70 * fullDeckAverage);
    }

    /**
     * Shorter alias for future CampaignMode W/L code.
     */
    public double getDeckStrength() {
        return getActiveDeckStrength();
    }

    public String getActiveDeckSummary() {
        updateActiveDeck();
        StringBuilder summary = new StringBuilder();
        summary.append(name).append("'s Active Deck (")
                .append(getActiveDeckModeLabel()).append(", ")
                .append(activeDeck.size()).append("/")
                .append(ACTIVE_DECK_SIZE).append("):");

        if (activeDeck.isEmpty()) {
            summary.append("\n  [empty]");
            return summary.toString();
        }

        for (President president : activeDeck) {
            summary.append("\n  - ").append(president.toString())
                    .append(" | Avg: ")
                    .append(String.format("%.2f", president.getAv()));
        }

        summary.append("\nDeck Strength: ")
                .append(String.format("%.2f", getActiveDeckStrength()));

        return summary.toString();
    }

    public void printActiveDeck() {
        System.out.println(getActiveDeckSummary());
    }

    @Override
    public String toString() {
        return "CampaignPlayer{" +
                "name='" + name + '\'' +
                ", pc=" + pc +
                ", presidentCollection=" + presidentCollection.size() + " cards" +
                ", activeDeckMode=" + getActiveDeckModeLabel() +
                ", activeDeck=" + getActiveDeckSize() + "/" + ACTIVE_DECK_SIZE +
                ", record=" + wins + "-" + losses +
                ", playTime=" + getFormattedPlayTime() +
                '}';
    }

    /*** PRIVATE HELPERS ***/

    private String cleanName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "Player";
        }
        return name.trim();
    }

    /**
     * Avoid relying on object identity. This will still work later if cards are
     * rebuilt from CSV/save files as fresh President objects.
     */
    private boolean samePresident(President p1, President p2) {
        if (p1 == null || p2 == null) {
            return false;
        }
        return p1.getName().equalsIgnoreCase(p2.getName());
    }

    private Comparator<President> presidentAverageComparator() {
        return new Comparator<President>() {
            @Override
            public int compare(President p1, President p2) {
                if (p1 == null && p2 == null) {
                    return 0;
                }
                if (p1 == null) {
                    return 1;
                }
                if (p2 == null) {
                    return -1;
                }

                int averageCompare = Double.compare(p2.getAv(), p1.getAv());
                if (averageCompare != 0) {
                    return averageCompare;
                }

                int valueCompare = Double.compare(p2.getValue(), p1.getValue());
                if (valueCompare != 0) {
                    return valueCompare;
                }

                return p1.getName().compareToIgnoreCase(p2.getName());
            }
        };
    }

    private double averagePresidentRating(List<President> presidents, int count) {
        if (presidents == null || presidents.isEmpty() || count <= 0) {
            return 0.0;
        }

        int usableCount = Math.min(count, presidents.size());
        double total = 0.0;

        for (int i = 0; i < usableCount; i++) {
            total += presidents.get(i).getAv();
        }

        return total / usableCount;
    }
}
