package org.cis120.electiongame;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** A Classic battle is credited to the campaign selected when its first round was played. */
final class CampaignObjectiveSession {
    private static final String FIELD = CampaignObjectiveProgress.SAVE_FIELD + "=";
    private final File slot;
    private final File backup;

    CampaignObjectiveSession(File slot, File backup) {
        this.slot = slot;
        this.backup = backup;
    }

    static boolean apply(CampaignObjectiveProgress progress, ObjectiveMatch match) {
        if (match == null || progress.hasRecordedMatch(match.getId()) || !CampaignObjective.record(progress, match)) {
            return false;
        }
        progress.markMatch(match.getId());
        return true;
    }

    private static File firstCampaignProgress() {
        return new File(CampaignMode.getSaveDirectoryPath(), "before_first_campaign_objectives.TXT");
    }

    static CampaignObjectiveProgress readFirstCampaignProgress() throws IOException {
        File file = firstCampaignProgress();
        if (!file.exists()) return new CampaignObjectiveProgress();
        return CampaignObjectiveProgress.fromSaveString(
                new String(Files.readAllBytes(file.toPath()), Charset.defaultCharset()).trim());
    }

    static void finishFirstCampaignTransfer() {
        try {
            Files.deleteIfExists(firstCampaignProgress().toPath());
        } catch (IOException e) {
            System.err.println("The first campaign was saved, but its temporary objective history could not be cleared: " + e);
        }
    }

    boolean record(ObjectiveMatch match) {
        return record(match, false, goals -> {});
    }

    boolean record(ObjectiveMatch match, boolean roundOnly,
            java.util.function.Consumer<java.util.Set<CampaignObjective>> notify) {
        if (match == null || match.getRounds().isEmpty()) return true;
        try {
            if (slot == null) {
                CampaignObjectiveProgress progress = readFirstCampaignProgress();
                java.util.Set<CampaignObjective> before = progress.completed();
                if (!(roundOnly ? progress.finishRoundObjectives(match) : apply(progress, match))) return true;
                if (!write(firstCampaignProgress(), null, writer -> writer.write(progress.toSaveString()))) return false;
                announce(progress, before, notify);
                return true;
            }
            // Reading only this field leaves campaign clocks and pending tournament/league matches alone.
            List<String> lines = new ArrayList<>(Files.readAllLines(slot.toPath(), Charset.defaultCharset()));
            if (lines.isEmpty() || !CampaignMode.acceptsObjectiveSaveVersion(lines.get(0))) {
                throw new IOException("Unrecognized campaign save in " + slot);
            }
            boolean positional = lines.get(0).endsWith("_V1");
            int firstField = positional ? 4 : 1;
            int index = -1;
            for (int i = firstField; i < lines.size(); i++) {
                if (lines.get(i).regionMatches(true, 0, FIELD, 0, FIELD.length())) index = i;
            }
            CampaignObjectiveProgress progress = CampaignObjectiveProgress.fromSaveString(
                    index < 0 ? null : lines.get(index).substring(FIELD.length()));
            java.util.Set<CampaignObjective> before = progress.completed();
            if (!(roundOnly ? progress.finishRoundObjectives(match) : apply(progress, match))) return true;
            String value = FIELD + progress.toSaveString();
            while (lines.size() < firstField) lines.add("");
            if (index < 0) lines.add(value);
            else lines.set(index, value);
            boolean saved = write(slot, backup, writer -> {
                for (String line : lines) {
                    writer.write(line);
                    writer.newLine();
                }
            });
            if (saved) announce(progress, before, notify);
            return saved;
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Could not record Classic objectives: " + e.getMessage());
            return false;
        }
    }

    private static void announce(CampaignObjectiveProgress ledger, java.util.Set<CampaignObjective> before,
            java.util.function.Consumer<java.util.Set<CampaignObjective>> notify) {
        java.util.Set<CampaignObjective> earned = ledger.completed();
        earned.removeAll(before);
        if (!earned.isEmpty()) notify.accept(earned);
    }

    private static boolean write(File destination, File backup, CampaignSaveManager.SaveWriter writer) {
        CampaignSaveManager.Result result = CampaignSaveManager.writeAtomically(destination, backup, writer);
        if (!result.isSuccess()) System.err.println(result.getMessage());
        return result.isSuccess();
    }
}
