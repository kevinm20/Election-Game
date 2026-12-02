package org.cis120.electiongame;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Small file-system helper for Campaign Mode saves.
 *
 * v15.2 goals:
 * - Never write directly over the only copy of a save.
 * - Keep one automatic rollback copy per save slot.
 * - Support timestamped manual backup exports.
 * - Preserve a failed/corrupt primary before restoring an automatic backup.
 *
 * This class intentionally knows nothing about the Campaign save format. The
 * CampaignMode engine supplies the actual writer callback.
 */
public final class CampaignSaveManager {

    /** Callback used to serialize a save into a temporary file. */
    public interface SaveWriter {
        void write(BufferedWriter writer) throws IOException;
    }

    /** Result object so callers can surface useful file paths and errors. */
    public static final class Result {
        private final boolean success;
        private final String message;
        private final File file;

        private Result(boolean success, String message, File file) {
            this.success = success;
            this.message = message == null ? "" : message;
            this.file = file;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        public File getFile() {
            return file;
        }

        private static Result success(String message, File file) {
            return new Result(true, message, file);
        }

        private static Result failure(String message, File file) {
            return new Result(false, message, file);
        }
    }

    private static final String TIMESTAMP_PATTERN = "yyyyMMdd_HHmmss";

    private CampaignSaveManager() {
        // Utility class.
    }

    /**
     * Writes a complete new file beside the target, optionally preserves the
     * old target as an automatic backup, then atomically replaces the target.
     */
    public static Result writeAtomically(
            File target, File automaticBackup, SaveWriter saveWriter
    ) {
        if (target == null || saveWriter == null) {
            return Result.failure("Save target or writer was missing.", target);
        }

        File parent = target.getParentFile();
        if (!ensureDirectory(parent)) {
            return Result.failure("Could not create save directory: " + pathOf(parent), target);
        }

        File temporary = null;
        try {
            temporary = File.createTempFile(target.getName() + ".", ".tmp", parent);

            BufferedWriter writer = null;
            try {
                writer = new BufferedWriter(new FileWriter(temporary));
                saveWriter.write(writer);
                writer.flush();
            } finally {
                if (writer != null) {
                    writer.close();
                }
            }

            if (automaticBackup != null && target.exists()) {
                Result backupResult = copyWithoutBackingUpTarget(target, automaticBackup);
                if (!backupResult.isSuccess()) {
                    return Result.failure(
                            "Could not preserve the previous save: " + backupResult.getMessage(),
                            target
                    );
                }
            }

            moveReplacing(temporary.toPath(), target.toPath());
            temporary = null;
            return Result.success("Save written safely.", target);
        } catch (IOException e) {
            return Result.failure("Save write failed: " + safeMessage(e), target);
        } finally {
            deleteQuietly(temporary);
        }
    }

    /**
     * Copies one save into another using a temporary file. If the destination
     * already exists, its previous contents are preserved first.
     */
    public static Result copyAtomically(
            File source, File destination, File destinationAutomaticBackup
    ) {
        if (source == null || !source.exists() || !source.isFile()) {
            return Result.failure("Source save does not exist: " + pathOf(source), source);
        }
        if (destination == null) {
            return Result.failure("Destination save was missing.", destination);
        }

        File parent = destination.getParentFile();
        if (!ensureDirectory(parent)) {
            return Result.failure("Could not create save directory: " + pathOf(parent), destination);
        }

        File temporary = null;
        try {
            temporary = File.createTempFile(destination.getName() + ".", ".tmp", parent);
            Files.copy(source.toPath(), temporary.toPath(), StandardCopyOption.REPLACE_EXISTING);

            if (destinationAutomaticBackup != null && destination.exists()) {
                Result backupResult = copyWithoutBackingUpTarget(
                        destination, destinationAutomaticBackup
                );
                if (!backupResult.isSuccess()) {
                    return Result.failure(
                            "Could not preserve the destination's previous save: "
                                    + backupResult.getMessage(),
                            destination
                    );
                }
            }

            moveReplacing(temporary.toPath(), destination.toPath());
            temporary = null;
            return Result.success("Save copied safely.", destination);
        } catch (IOException e) {
            return Result.failure("Save copy failed: " + safeMessage(e), destination);
        } finally {
            deleteQuietly(temporary);
        }
    }

    /**
     * Creates a timestamped, user-visible backup copy. Existing backups are
     * never overwritten; a numeric suffix is added if needed.
     */
    public static Result exportTimestampedBackup(
            File source, File backupDirectory, String filePrefix
    ) {
        if (source == null || !source.exists() || !source.isFile()) {
            return Result.failure("There is no save file to back up.", source);
        }
        if (!ensureDirectory(backupDirectory)) {
            return Result.failure(
                    "Could not create backup directory: " + pathOf(backupDirectory),
                    backupDirectory
            );
        }

        String cleanPrefix = sanitizeFilePrefix(filePrefix);
        String timestamp = new SimpleDateFormat(TIMESTAMP_PATTERN).format(new Date());
        File destination = uniqueFile(
                backupDirectory,
                cleanPrefix + "_" + timestamp,
                ".TXT"
        );

        Result result = copyWithoutBackingUpTarget(source, destination);
        if (!result.isSuccess()) {
            return result;
        }
        return Result.success("Backup exported to " + destination.getPath() + ".", destination);
    }

    /**
     * Restores an automatic backup. The failed/current primary is first archived
     * as a timestamped recovery file so recovery itself never destroys evidence.
     */
    public static Result restoreBackup(
            File backup, File target, File recoveryDirectory, String failedPrimaryPrefix
    ) {
        if (backup == null || !backup.exists() || !backup.isFile()) {
            return Result.failure("Automatic backup does not exist.", backup);
        }
        if (target == null) {
            return Result.failure("Restore target was missing.", target);
        }
        if (!ensureDirectory(target.getParentFile())) {
            return Result.failure(
                    "Could not create save directory: " + pathOf(target.getParentFile()),
                    target
            );
        }

        File archivedPrimary = null;
        if (target.exists()) {
            Result archiveResult = exportTimestampedBackup(
                    target,
                    recoveryDirectory,
                    failedPrimaryPrefix
            );
            if (!archiveResult.isSuccess()) {
                return Result.failure(
                        "Could not preserve the current primary before recovery: "
                                + archiveResult.getMessage(),
                        target
                );
            }
            archivedPrimary = archiveResult.getFile();
        }

        Result restoreResult = copyAtomically(backup, target, null);
        if (!restoreResult.isSuccess()) {
            return restoreResult;
        }

        String message = "Automatic backup restored to " + target.getPath() + ".";
        if (archivedPrimary != null) {
            message += " The prior primary was archived at " + archivedPrimary.getPath() + ".";
        }
        return Result.success(message, target);
    }

    /** Deletes a file if present. */
    public static boolean deleteIfExists(File file) {
        if (file == null || !file.exists()) {
            return true;
        }
        try {
            Files.deleteIfExists(file.toPath());
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static Result copyWithoutBackingUpTarget(File source, File destination) {
        if (source == null || !source.exists() || !source.isFile()) {
            return Result.failure("Source file does not exist: " + pathOf(source), source);
        }
        if (destination == null) {
            return Result.failure("Destination file was missing.", destination);
        }

        File parent = destination.getParentFile();
        if (!ensureDirectory(parent)) {
            return Result.failure("Could not create directory: " + pathOf(parent), destination);
        }

        File temporary = null;
        try {
            temporary = File.createTempFile(destination.getName() + ".", ".tmp", parent);
            Files.copy(source.toPath(), temporary.toPath(), StandardCopyOption.REPLACE_EXISTING);
            moveReplacing(temporary.toPath(), destination.toPath());
            temporary = null;
            return Result.success("File copied safely.", destination);
        } catch (IOException e) {
            return Result.failure("File copy failed: " + safeMessage(e), destination);
        } finally {
            deleteQuietly(temporary);
        }
    }

    private static void moveReplacing(Path source, Path destination) throws IOException {
        try {
            Files.move(
                    source,
                    destination,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
            );
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static boolean ensureDirectory(File directory) {
        if (directory == null) {
            return true;
        }
        if (directory.exists()) {
            return directory.isDirectory();
        }
        return directory.mkdirs();
    }

    private static File uniqueFile(
            File directory, String baseNameWithoutExtension, String extension
    ) {
        File candidate = new File(directory, baseNameWithoutExtension + extension);
        int suffix = 2;
        while (candidate.exists()) {
            candidate = new File(
                    directory,
                    baseNameWithoutExtension + "_" + suffix + extension
            );
            suffix++;
        }
        return candidate;
    }

    private static String sanitizeFilePrefix(String prefix) {
        String clean = prefix == null ? "campaign_backup" : prefix.trim();
        if (clean.isEmpty()) {
            clean = "campaign_backup";
        }
        clean = clean.replaceAll("[^A-Za-z0-9._-]+", "_");
        while (clean.startsWith(".")) {
            clean = clean.substring(1);
        }
        return clean.isEmpty() ? "campaign_backup" : clean;
    }

    private static void deleteQuietly(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        try {
            Files.deleteIfExists(file.toPath());
        } catch (IOException e) {
            // Best effort cleanup of temporary files.
        }
    }

    private static String pathOf(File file) {
        return file == null ? "(unknown path)" : file.getPath();
    }

    private static String safeMessage(Exception e) {
        if (e == null || e.getMessage() == null || e.getMessage().trim().isEmpty()) {
            return e == null ? "unknown error" : e.getClass().getSimpleName();
        }
        return e.getMessage().trim();
    }
}
