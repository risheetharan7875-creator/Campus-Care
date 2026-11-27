package campuscare.manager;

import campuscare.exception.StorageException;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Reads, writes, appends and backs up UTF-8 text files under the data folder.
 *
 * <p>All field escaping is implemented with character loops and String methods.
 * No external CSV/JSON library and no Collections Framework object store is
 * used.</p>
 */
public class FileManager {

    /** Users store file name. */
    public static final String USERS_FILE = "users.txt";

    /** Issues store file name. */
    public static final String ISSUES_FILE = "issues.txt";

    /** History store file name. */
    public static final String HISTORY_FILE = "history.txt";

    /** Assignments store file name. */
    public static final String ASSIGNMENTS_FILE = "assignments.txt";

    /** Feedback store file name. */
    public static final String FEEDBACK_FILE = "feedback.txt";

    /** AI analyses store file name. */
    public static final String AI_ANALYSIS_FILE = "ai_analysis.txt";

    /** AI audit log file name. */
    public static final String AI_LOG_FILE = "ai_log.txt";

    /** Server warning/information log file name. */
    public static final String SERVER_LOG_FILE = "server.log";

    private static final String BACKUP_DIR = "backup";
    private static final String TMP_SUFFIX = ".tmp";
    private static final int MAX_BACKUPS = 5;
    private static final int INITIAL_BUFFER = 16;

    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter BACKUP_STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final Path dataRoot;

    /**
     * Prepares the configured data folder and its backup folder.
     *
     * @param dataDir configured data directory
     * @throws StorageException when the folders cannot be created
     */
    public FileManager(String dataDir) throws StorageException {
        this.dataRoot = Paths.get(dataDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(dataRoot);
            Files.createDirectories(dataRoot.resolve(BACKUP_DIR));
        } catch (IOException exception) {
            throw new StorageException("Could not prepare data folders.", exception);
        }
    }

    /**
     * Reads a store file into a plain String array buffer.
     *
     * @param fileName simple file name inside the data folder
     * @return lines, or an empty array when the file is missing
     * @throws StorageException when an existing file cannot be read
     */
    public String[] readLines(String fileName) throws StorageException {
        Path target = resolveSafe(fileName);
        if (!Files.exists(target)) {
            log("INFO", "Missing " + fileName + "; starting with an empty store.");
            return new String[0];
        }

        String[] buffer = new String[INITIAL_BUFFER];
        int count = 0;
        try (BufferedReader reader = Files.newBufferedReader(target, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (count == buffer.length) {
                    buffer = grow(buffer);
                }
                buffer[count] = line;
                count++;
            }
        } catch (IOException exception) {
            throw new StorageException("Could not read " + fileName + ".", exception);
        }
        return copyOf(buffer, count);
    }

    /**
     * Writes a complete store file using a temporary file and backup.
     *
     * @param fileName simple file name inside the data folder
     * @param lines lines to write
     * @throws StorageException when backup or replacement fails
     */
    public void saveLines(String fileName, String[] lines) throws StorageException {
        Path target = resolveSafe(fileName);
        Path temporary = Paths.get(target.toString() + TMP_SUFFIX);

        try (BufferedWriter writer = Files.newBufferedWriter(temporary,
                StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            for (int i = 0; i < lines.length; i++) {
                writer.write(lines[i]);
                writer.newLine();
            }
        } catch (IOException exception) {
            throw new StorageException("Could not prepare the new " + fileName + ".", exception);
        }

        if (Files.exists(target)) {
            backup(target, fileName);
        }
        try {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new StorageException("Could not replace " + fileName + ".", exception);
        }
    }

    /**
     * Appends one line to an audit or log file.
     *
     * @param fileName simple file name inside the data folder
     * @param line line to append
     * @throws StorageException when the append fails
     */
    public void appendLine(String fileName, String line) throws StorageException {
        Path target = resolveSafe(fileName);
        try (BufferedWriter writer = Files.newBufferedWriter(target,
                StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            writer.write(line);
            writer.newLine();
        } catch (IOException exception) {
            throw new StorageException("Could not append to " + fileName + ".", exception);
        }
    }

    /**
     * Appends one AI log entry in the documented pipe-delimited format.
     *
     * @param timestamp event timestamp
     * @param userId requesting user ID
     * @param feature AI feature name
     * @param status {@code OK} or {@code FALLBACK}
     * @param replyOrError reply text or safe fallback reason
     * @throws StorageException when the append fails
     */
    public void appendAiLog(String timestamp, String userId, String feature, String status,
            String replyOrError) throws StorageException {
        StringBuilder line = new StringBuilder();
        line.append(escapeField(timestamp)).append('|');
        line.append(escapeField(userId)).append('|');
        line.append(escapeField(feature)).append('|');
        line.append(escapeField(status)).append('|');
        line.append(escapeField(replyOrError));
        appendLine(AI_LOG_FILE, line.toString());
    }

    /**
     * Appends a server log entry. Logging failures never stop the application.
     *
     * @param level INFO, WARN or ERROR
     * @param message safe log message
     */
    public void log(String level, String message) {
        try {
            appendLine(SERVER_LOG_FILE, now() + "|" + level + "|" + escapeField(message));
        } catch (StorageException exception) {
            System.err.println("CampusCare could not write server.log.");
        }
    }

    /**
     * Escapes one field using the documented order: backslash, pipe, newline, CR.
     *
     * @param value raw value, may be null
     * @return escaped field text
     */
    public static String escapeField(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current == '\\') {
                result.append("\\\\");
            } else if (current == '|') {
                result.append("\\|");
            } else if (current == '\n') {
                result.append("\\n");
            } else if (current == '\r') {
                result.append("\\r");
            } else {
                result.append(current);
            }
        }
        return result.toString();
    }

    /**
     * Reverses field escaping.
     *
     * @param value escaped field text
     * @return original text
     */
    public static String unescapeField(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(value.length());
        boolean escaped = false;
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (escaped) {
                if (current == 'n') {
                    result.append('\n');
                } else if (current == 'r') {
                    result.append('\r');
                } else {
                    result.append(current);
                }
                escaped = false;
            } else if (current == '\\') {
                escaped = true;
            } else {
                result.append(current);
            }
        }
        return result.toString();
    }

    /**
     * Splits a line on unescaped pipes and unescapes every field.
     *
     * @param line raw file line
     * @return plain field values
     */
    public static String[] splitFields(String line) {
        if (line == null) {
            return new String[0];
        }
        String[] fields = new String[INITIAL_BUFFER];
        int fieldCount = 0;
        StringBuilder current = new StringBuilder();
        boolean escaped = false;

        for (int i = 0; i < line.length(); i++) {
            char character = line.charAt(i);
            if (escaped) {
                current.append(character);
                escaped = false;
            } else if (character == '\\') {
                current.append(character);
                escaped = true;
            } else if (character == '|') {
                fields = appendField(fields, fieldCount, unescapeField(current.toString()));
                fieldCount++;
                current.setLength(0);
            } else {
                current.append(character);
            }
        }
        fields = appendField(fields, fieldCount, unescapeField(current.toString()));
        fieldCount++;
        return copyOf(fields, fieldCount);
    }

    /**
     * Returns the current timestamp in the documented format.
     *
     * @return timestamp string
     */
    public static String now() {
        return LocalDateTime.now().format(TIMESTAMP);
    }

    /**
     * Resolves and validates a simple file name inside the data folder.
     *
     * @param fileName simple file name
     * @return safe absolute path
     * @throws StorageException when the name is invalid
     */
    private Path resolveSafe(String fileName) throws StorageException {
        if (fileName == null || fileName.trim().isEmpty() || fileName.contains("..")
                || fileName.contains("/") || fileName.contains("\\")) {
            throw new StorageException("Invalid file name.");
        }
        Path target = dataRoot.resolve(fileName).normalize();
        if (!target.startsWith(dataRoot)) {
            throw new StorageException("Invalid file path.");
        }
        return target;
    }

    /**
     * Copies the current file into the backup folder and prunes old backups.
     *
     * @param target existing file
     * @param fileName simple file name
     * @throws StorageException when the backup fails
     */
    private void backup(Path target, String fileName) throws StorageException {
        Path backupFolder = dataRoot.resolve(BACKUP_DIR);
        String backupName = LocalDateTime.now().format(BACKUP_STAMP) + "_" + fileName;
        try {
            Files.copy(target, backupFolder.resolve(backupName),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new StorageException("Could not back up " + fileName + ".", exception);
        }
        pruneBackups(fileName);
    }

    /**
     * Keeps only the newest five backups for one file using a manual sort.
     *
     * @param fileName simple file name
     */
    private void pruneBackups(String fileName) {
        File folder = dataRoot.resolve(BACKUP_DIR).toFile();
        String[] names = folder.list();
        if (names == null) {
            return;
        }

        String[] matches = new String[names.length];
        int matchCount = 0;
        String suffix = "_" + fileName;
        for (int i = 0; i < names.length; i++) {
            if (names[i].endsWith(suffix)) {
                matches[matchCount] = names[i];
                matchCount++;
            }
        }

        for (int i = 0; i < matchCount - 1; i++) {
            for (int j = i + 1; j < matchCount; j++) {
                if (matches[j].compareTo(matches[i]) > 0) {
                    String swap = matches[i];
                    matches[i] = matches[j];
                    matches[j] = swap;
                }
            }
        }

        for (int i = MAX_BACKUPS; i < matchCount; i++) {
            File old = new File(folder, matches[i]);
            if (!old.delete()) {
                log("WARN", "Could not remove an old backup for " + fileName + ".");
            }
        }
    }

    /**
     * Appends a value to a growing String array buffer.
     *
     * @param buffer current buffer
     * @param count current valid count
     * @param value value to append
     * @return buffer with the value stored at {@code count}
     */
    private static String[] appendField(String[] buffer, int count, String value) {
        String[] result = buffer;
        if (count == result.length) {
            result = grow(result);
        }
        result[count] = value;
        return result;
    }

    /**
     * Doubles the capacity of a String array buffer.
     *
     * @param buffer current buffer
     * @return larger buffer
     */
    private static String[] grow(String[] buffer) {
        String[] result = new String[buffer.length * 2];
        for (int i = 0; i < buffer.length; i++) {
            result[i] = buffer[i];
        }
        return result;
    }

    /**
     * Copies the valid part of a String array buffer.
     *
     * @param buffer current buffer
     * @param count valid element count
     * @return exact-size array
     */
    private static String[] copyOf(String[] buffer, int count) {
        String[] result = new String[count];
        for (int i = 0; i < count; i++) {
            result[i] = buffer[i];
        }
        return result;
    }
}
