package org.cis120.electiongame;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;

/** Permanent objective progress for one campaign slot, including evidence for distinct-member goals. */
public final class CampaignObjectiveProgress {
    static final String SAVE_FIELD = "OBJECTIVE_PROGRESS";
    private final Map<String, Counter> counters = new TreeMap<>();
    private final Set<String> recordedMatches = new TreeSet<>();
    // A zero receipt records a claim made before objective payouts existed.
    private final Map<String, Integer> rewardReceipts = new TreeMap<>();

    boolean isRewardClaimed(CampaignObjective objective) {
        return rewardReceipts.getOrDefault(objective.getId(), 0) > 0;
    }

    boolean rewardReady(CampaignObjective objective) {
        return get(objective) >= objective.getTarget() && !isRewardClaimed(objective);
    }

    int readyRewardCount() {
        int count = 0;
        for (CampaignObjective o : CampaignObjective.values()) if (rewardReady(o)) count++;
        return count;
    }

    boolean hasPlaceholderClaim(CampaignObjective objective) {
        return Integer.valueOf(0).equals(rewardReceipts.get(objective.getId()));
    }

    boolean markRewardClaimed(CampaignObjective objective) {
        if (!rewardReady(objective)) return false;
        rewardReceipts.put(objective.getId(), objective.getRewardPC());
        return true;
    }

    void undoRewardClaim(CampaignObjective objective, boolean previouslyClaimedAtZero) {
        if (previouslyClaimedAtZero) rewardReceipts.put(objective.getId(), 0);
        else rewardReceipts.remove(objective.getId());
    }

    private static final class Counter {
        int value;
        final Set<String> members = new TreeSet<>();

        Counter copy() {
            Counter result = new Counter();
            result.value = value;
            result.members.addAll(members);
            return result;
        }
    }

    public int get(String id) {
        Counter counter = counters.get(id);
        return counter == null ? 0 : counter.value;
    }

    public int get(CampaignObjective objective) {
        return Math.min(get(objective.getId()), objective.getTarget());
    }

    public Set<String> getMembers(String id) {
        Counter counter = counters.get(id);
        return counter == null ? Collections.emptySet()
                : Collections.unmodifiableSet(new TreeSet<>(counter.members));
    }

    boolean advance(CampaignObjective objective) {
        return add(objective.getId(), 1, objective.getTarget());
    }

    boolean add(String id, int amount, int target) {
        if (amount <= 0 || get(id) >= target) {
            return false;
        }
        Counter counter = counters.computeIfAbsent(id, key -> new Counter());
        counter.value += Math.min(amount, target - counter.value);
        return true;
    }

    /** A new member can matter later even when it does not increase today's total (Albany Math). */
    boolean collect(CampaignObjective objective, String member) {
        if (member == null || member.isEmpty() || get(objective) >= objective.getTarget()) {
            return false;
        }
        Counter counter = counters.computeIfAbsent(objective.getId(), key -> new Counter());
        if (!counter.members.add(member)) {
            return false;
        }
        counter.value = Math.max(counter.value, Math.min(objective.getTarget(),
                objective.distinctProgress(Collections.unmodifiableSet(counter.members))));
        return true;
    }

    Set<CampaignObjective> completed() {
        Set<CampaignObjective> result = java.util.EnumSet.noneOf(CampaignObjective.class);
        for (CampaignObjective goal : CampaignObjective.values()) {
            if (get(goal) >= goal.getTarget()) result.add(goal);
        }
        return result;
    }

    /** Commit newly finished goals now. Settlement still counts every unfinished goal once. */
    boolean finishRoundObjectives(ObjectiveMatch match) {
        return finishRoundObjectives(match, () -> true);
    }

    boolean finishRoundObjectives(ObjectiveMatch match, BooleanSupplier save) {
        if (match == null || hasRecordedMatch(match.getId())) return false;
        // Evaluating a round needs counters and member evidence only. Match and payout receipts
        // can span years of play and remain owned by the live ledger.
        CampaignObjectiveProgress preview = new CampaignObjectiveProgress();
        preview.copyCountersFrom(this);
        if (!CampaignObjective.record(preview, match)) return false;
        Set<CampaignObjective> newlyComplete = preview.completed();
        newlyComplete.removeAll(completed());
        if (newlyComplete.isEmpty()) return false;

        Map<String, Counter> previous = new TreeMap<>();
        for (CampaignObjective goal : newlyComplete) {
            String id = goal.getId();
            previous.put(id, counters.put(id, preview.counters.get(id)));
        }
        boolean saved = false;
        try {
            saved = save.getAsBoolean();
            return saved;
        } finally {
            if (!saved) {
                previous.forEach((id, counter) -> {
                    if (counter == null) counters.remove(id);
                    else counters.put(id, counter);
                });
            }
        }
    }

    boolean hasRecordedMatch(String matchId) {
        return matchId != null && recordedMatches.contains(matchId);
    }

    boolean markMatch(String matchId) {
        return matchId != null && !matchId.isEmpty() && recordedMatches.add(matchId);
    }

    CampaignObjectiveProgress copy() {
        CampaignObjectiveProgress copy = new CampaignObjectiveProgress();
        copy.restore(this);
        return copy;
    }

    void restore(CampaignObjectiveProgress source) {
        if (source == this) {
            return;
        }
        copyCountersFrom(source);
        recordedMatches.clear();
        recordedMatches.addAll(source.recordedMatches);
        rewardReceipts.clear();
        rewardReceipts.putAll(source.rewardReceipts);
    }

    private void copyCountersFrom(CampaignObjectiveProgress source) {
        counters.clear();
        source.counters.forEach((id, counter) -> counters.put(id, counter.copy()));
    }

    /**
     * A keyed V7 extension. Text is URL-safe Base64, so names, tags and receipt IDs can contain
     * any punctuation. Unknown objective IDs survive a load/save by this version.
     */
    String toSaveString() {
        StringBuilder data = new StringBuilder(rewardReceipts.isEmpty() ? "1|" : "3|");
        boolean first = true;
        for (Map.Entry<String, Counter> entry : counters.entrySet()) {
            if (!first) {
                data.append(';');
            }
            first = false;
            data.append(CampaignCardRecord.encodeText(entry.getKey())).append(':').append(entry.getValue().value);
            for (String member : entry.getValue().members) {
                data.append(':').append(CampaignCardRecord.encodeText(member));
            }
        }
        data.append('|');
        first = true;
        for (String id : recordedMatches) {
            if (!first) {
                data.append(',');
            }
            first = false;
            data.append(CampaignCardRecord.encodeText(id));
        }
        if (!rewardReceipts.isEmpty()) {
            java.util.StringJoiner claims = new java.util.StringJoiner(",");
            for (Map.Entry<String, Integer> receipt : rewardReceipts.entrySet()) {
                claims.add(CampaignCardRecord.encodeText(receipt.getKey()) + ":" + receipt.getValue());
            }
            data.append('|').append(claims);
        }
        return data.toString();
    }

    static CampaignObjectiveProgress fromSaveString(String data) {
        CampaignObjectiveProgress result = new CampaignObjectiveProgress();
        if (data == null) {
            return result;
        }
        String[] sections = data.split("\\|", -1);
        boolean oldClaims = sections.length == 4 && "2".equals(sections[0]);
        boolean withClaims = oldClaims || (sections.length == 4 && "3".equals(sections[0]));
        if (!withClaims && !(sections.length == 3 && "1".equals(sections[0]))) {
            throw new IllegalArgumentException("unrecognized objective progress format");
        }
        if (!sections[1].isEmpty()) {
            for (String row : sections[1].split(";", -1)) {
                String[] fields = row.split(":", -1);
                if (fields.length < 2) {
                    throw new IllegalArgumentException("incomplete objective progress entry");
                }
                String id = decodeNonempty(fields[0]);
                Counter counter = new Counter();
                counter.value = Integer.parseInt(fields[1]);
                if (counter.value < 0 || result.counters.put(id, counter) != null) {
                    throw new IllegalArgumentException("invalid or repeated objective count");
                }
                for (int i = 2; i < fields.length; i++) {
                    if (!counter.members.add(decodeNonempty(fields[i]))) {
                        throw new IllegalArgumentException("duplicate objective member");
                    }
                }
            }
        }
        if (!sections[2].isEmpty()) {
            for (String id : sections[2].split(",", -1)) {
                if (!result.markMatch(decodeNonempty(id))) {
                    throw new IllegalArgumentException("duplicate objective match");
                }
            }
        }
        if (withClaims && !sections[3].isEmpty()) {
            for (String claim : sections[3].split(",", -1)) {
                String[] receipt = claim.split(":", -1);
                if (receipt.length != (oldClaims ? 1 : 2)) throw new IllegalArgumentException("invalid reward receipt");
                int amount = oldClaims ? 0 : Integer.parseInt(receipt[1]);
                if (amount < 0) throw new IllegalArgumentException("negative reward receipt");
                if (result.rewardReceipts.put(decodeNonempty(receipt[0]), amount) != null) {
                    throw new IllegalArgumentException("duplicate objective reward");
                }
            }
        }
        return result;
    }

    private static String decodeNonempty(String encoded) {
        String value = CampaignCardRecord.decodeText(encoded);
        if (value.isEmpty()) {
            throw new IllegalArgumentException("empty objective identifier");
        }
        return value;
    }
}
