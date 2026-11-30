package campuscare.service;

import campuscare.AIHelper;
import campuscare.exception.AIServiceException;
import campuscare.exception.NotFoundException;
import campuscare.exception.StorageException;
import campuscare.exception.ValidationException;
import campuscare.manager.FileManager;
import campuscare.manager.IssueManager;
import campuscare.model.CampusIssue;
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
 * Computes administrator analytics and writes plain-text reports.
 *
 * <p>All counts are produced by loops over the arrays owned by
 * {@link IssueManager}. Report names follow D-14 and the listing uses the
 * {@code String[]} buffer returned by {@link File#list()} rather than a
 * Collections Framework object. The advisory summary reuses the documented
 * {@code CAMPUS_SUMMARY} AI feature, so no seventh AI endpoint is introduced.</p>
 */
public class ReportGenerator {

    /** Folder that holds generated reports. */
    public static final String REPORTS_DIR = "reports";

    /** Issue-list report type. */
    public static final String TYPE_ISSUES = "issues";

    /** Analytics report type. */
    public static final String TYPE_ANALYTICS = "analytics";

    /** Advisory AI summary report type. */
    public static final String TYPE_AI_SUMMARY = "ai-summary";

    /** Index of the total-issues value returned by {@link #computeAnalytics()}. */
    public static final int ANALYTICS_TOTAL = 0;

    /** Index of the by-status value returned by {@link #computeAnalytics()}. */
    public static final int ANALYTICS_BY_STATUS = 1;

    /** Index of the by-category value returned by {@link #computeAnalytics()}. */
    public static final int ANALYTICS_BY_CATEGORY = 2;

    /** Index of the by-priority value returned by {@link #computeAnalytics()}. */
    public static final int ANALYTICS_BY_PRIORITY = 3;

    private static final String[] REPORT_TYPES = {TYPE_ISSUES, TYPE_ANALYTICS, TYPE_AI_SUMMARY};
    private static final String FEATURE_CAMPUS_SUMMARY = "CAMPUS_SUMMARY";
    private static final String FALLBACK_NARRATIVE =
            "AI summary unavailable. Use the analytics sections for an objective view.";
    private static final String TMP_SUFFIX = ".tmp";
    private static final int MAX_SUMMARY_ISSUES = 20;
    private static final int MAX_PROMPT_CHARS = 4000;
    private static final int INITIAL_BUFFER = 16;

    private static final DateTimeFormatter FILE_STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter DISPLAY_STAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final FileManager fileManager;
    private final IssueManager issueManager;
    private final AIHelper aiHelper;

    /**
     * Creates the generator over loaded stores and the existing AI gateway.
     *
     * @param fileManager text-file helper for the AI audit log
     * @param issueManager loaded issue store used for every count
     * @param aiHelper sole gateway used by the optional advisory narrative
     */
    public ReportGenerator(FileManager fileManager, IssueManager issueManager, AIHelper aiHelper) {
        this.fileManager = fileManager;
        this.issueManager = issueManager;
        this.aiHelper = aiHelper;
    }

    /**
     * Computes the documented analytics values from the current arrays.
     *
     * <p>The returned positions are {@link #ANALYTICS_TOTAL},
     * {@link #ANALYTICS_BY_STATUS}, {@link #ANALYTICS_BY_CATEGORY} and
     * {@link #ANALYTICS_BY_PRIORITY}. Count strings always include every fixed
     * value, including values with zero issues.</p>
     *
     * @return flat analytics fields in fixed order
     */
    public String[] computeAnalytics() {
        CampusIssue[] issues = issueManager.findAll();
        return new String[] {
            String.valueOf(issues.length),
            countString(InputValidator.STATUSES, issues, "status", ";"),
            countString(InputValidator.CATEGORIES, issues, "category", ";"),
            countString(InputValidator.PRIORITIES, issues, "priority", ";")
        };
    }

    /**
     * Generates one report and saves it under {@code reports/}.
     *
     * @param reportType one of {@code issues}, {@code analytics} or {@code ai-summary}
     * @param requestedBy administrator user ID, used only for AI audit logging
     * @return generated report file name
     * @throws ValidationException when the report type is missing or not allowed
     * @throws StorageException when the directory or report file cannot be written
     */
    public String generate(String reportType, String requestedBy)
            throws ValidationException, StorageException {
        String type = requireReportType(reportType);
        LocalDateTime stamp = uniqueStamp(type);
        String generatedAt = stamp.format(DISPLAY_STAMP);
        String fileName = type + "_" + stamp.format(FILE_STAMP) + ".txt";
        String[] analytics = computeAnalytics();

        String advisory = "";
        if (TYPE_AI_SUMMARY.equals(type)) {
            advisory = buildAdvisory(requestedBy, analytics);
        }
        String content = buildContent(type, generatedAt, analytics, advisory,
                issueManager.findAll());
        writeReport(fileName, content);
        return fileName;
    }

    /**
     * Lists saved report file names using a plain file-listing array.
     *
     * <p>Names are filtered to {@code .txt} files and sorted so the administrator
     * report list has a stable order. No user-supplied path is accepted.</p>
     *
     * @return sorted report file names, or an empty array when none exist
     * @throws StorageException when the reports folder cannot be resolved
     */
    public String[] listReports() throws StorageException {
        Path folder = Paths.get(REPORTS_DIR).toAbsolutePath().normalize();
        if (!Files.exists(folder)) {
            return new String[0];
        }
        String[] names = folder.toFile().list();
        if (names == null) {
            throw new StorageException("Could not list saved reports.");
        }

        String[] reports = new String[names.length];
        int count = 0;
        for (int i = 0; i < names.length; i++) {
            String name = names[i];
            if (name.endsWith(".txt") && !name.contains("..") && !name.contains("/")
                    && !name.contains("\\") && Files.isRegularFile(folder.resolve(name))) {
                reports[count] = name;
                count++;
            }
        }
        sort(reports, count);
        return copyOf(reports, count);
    }

    /**
     * Reads one saved report for the authenticated download endpoint.
     *
     * <p>Only a name already present in {@link #listReports()} is accepted, so a
     * caller cannot escape {@code reports/} with traversal or separators.</p>
     *
     * @param fileName report file name supplied in the URL
     * @return UTF-8 report text
     * @throws ValidationException when the name is empty or contains a path
     * @throws NotFoundException when the name is not a generated report
     * @throws StorageException when the folder or file cannot be read
     */
    public String readReport(String fileName) throws ValidationException, NotFoundException,
            StorageException {
        String name = fileName == null ? "" : fileName.trim();
        if (name.isEmpty() || name.contains("..") || name.contains("/")
                || name.contains("\\")) {
            throw new ValidationException("Invalid report file name.", "fileName");
        }
        String[] reports = listReports();
        boolean found = false;
        for (int i = 0; i < reports.length; i++) {
            if (reports[i].equals(name)) {
                found = true;
                break;
            }
        }
        if (!found) {
            throw new NotFoundException("Report not found.");
        }
        Path path = Paths.get(REPORTS_DIR).toAbsolutePath().normalize().resolve(name);
        try {
            return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new StorageException("Report could not be read.");
        }
    }

    /**
     * Finds a free timestamp so rapid repeat reports keep the D-14 name format.
     *
     * @param type validated report type
     * @return timestamp whose file name does not yet exist
     */
    private static LocalDateTime uniqueStamp(String type) {
        Path folder = Paths.get(REPORTS_DIR).toAbsolutePath().normalize();
        LocalDateTime candidate = LocalDateTime.now();
        String fileName = type + "_" + candidate.format(FILE_STAMP) + ".txt";
        while (Files.exists(folder.resolve(fileName))) {
            candidate = candidate.plusSeconds(1);
            fileName = type + "_" + candidate.format(FILE_STAMP) + ".txt";
        }
        return candidate;
    }

    /**
     * Validates a user-supplied report type against the fixed whitelist.
     *
     * @param reportType raw value from the request body
     * @return validated type
     * @throws ValidationException when the value is invalid or contains a path
     */
    private static String requireReportType(String reportType) throws ValidationException {
        String type = reportType == null ? "" : reportType.trim();
        if (type.contains("..") || type.contains("/") || type.contains("\\")) {
            throw new ValidationException("Invalid report type.", "reportType");
        }
        for (int i = 0; i < REPORT_TYPES.length; i++) {
            if (REPORT_TYPES[i].equals(type)) {
                return type;
            }
        }
        throw new ValidationException("Report type must be issues, analytics or ai-summary.",
                "reportType");
    }

    /**
     * Builds the advisory narrative through the existing campus-summary feature.
     *
     * <p>The reply, or a safe fallback, is logged exactly once and stored as an
     * {@code AIAnalysis} on success. An AI failure never prevents the report
     * from being written.</p>
     *
     * @param requestedBy administrator user ID
     * @param analytics computed analytics fields
     * @return advisory narrative for the report
     */
    private String buildAdvisory(String requestedBy, String[] analytics) {
        String prompt = buildAiPrompt(analytics);
        try {
            String reply = aiHelper.ask(prompt);
            try {
                issueManager.addAnalysis("", requestedBy, FEATURE_CAMPUS_SUMMARY,
                        prompt, reply, true);
            } catch (ValidationException | StorageException exception) {
                fileManager.log("WARN", "Could not store the generated campus summary analysis.");
            }
            fileManager.appendAiLog(FileManager.now(), requestedBy, FEATURE_CAMPUS_SUMMARY,
                    "OK", reply);
            return reply;
        } catch (AIServiceException exception) {
            try {
                fileManager.appendAiLog(FileManager.now(), requestedBy, FEATURE_CAMPUS_SUMMARY,
                        "FALLBACK", exception.getMessage());
            } catch (StorageException logException) {
                fileManager.log("WARN", "Could not write the campus summary fallback audit log.");
            }
            return FALLBACK_NARRATIVE;
        } catch (StorageException exception) {
            fileManager.log("WARN", "Could not write the campus summary audit log.");
            return FALLBACK_NARRATIVE;
        }
    }

    /**
     * Builds a bounded prompt from analytics and at most 20 issue summaries.
     *
     * @param analytics computed analytics fields
     * @return prompt no longer than the documented AI limit
     */
    private String buildAiPrompt(String[] analytics) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Write a neutral campus maintenance summary under 200 characters. ");
        prompt.append("Use only the counts and issue summaries below. Counts: ")
                .append(analytics[ANALYTICS_BY_STATUS]).append("; ")
                .append(analytics[ANALYTICS_BY_CATEGORY]).append("; ")
                .append(analytics[ANALYTICS_BY_PRIORITY]).append(". Issues: ");
        CampusIssue[] issues = issueManager.findAll();
        int shown = 0;
        for (int i = 0; i < issues.length && shown < MAX_SUMMARY_ISSUES; i++) {
            if (shown > 0) {
                prompt.append("; ");
            }
            prompt.append(issues[i].getIssueId()).append('|')
                    .append(issues[i].getTitle()).append('|')
                    .append(issues[i].getCategory());
            shown++;
        }
        return limitText(prompt.toString(), MAX_PROMPT_CHARS);
    }

    /**
     * Builds the plain-text body for one report type.
     *
     * @param type validated report type
     * @param generatedAt display timestamp
     * @param analytics computed analytics fields
     * @param advisory advisory narrative, empty for non-AI reports
     * @return complete report text
     */
    private static String buildContent(String type, String generatedAt, String[] analytics,
            String advisory, CampusIssue[] issues) {
        StringBuilder report = new StringBuilder();
        if (TYPE_ISSUES.equals(type)) {
            report.append("CAMPUSCARE ISSUE REPORT\n");
        } else if (TYPE_ANALYTICS.equals(type)) {
            report.append("CAMPUSCARE ANALYTICS REPORT\n");
        } else {
            report.append("CAMPUSCARE AI SUMMARY REPORT\n");
        }
        report.append("Generated: ").append(generatedAt).append('\n');
        report.append("Total issues: ").append(analytics[ANALYTICS_TOTAL]).append('\n');

        if (!TYPE_AI_SUMMARY.equals(type)) {
            appendCountLines(report, "By status", InputValidator.STATUSES, analytics,
                    ANALYTICS_BY_STATUS);
            appendCountLines(report, "By category", InputValidator.CATEGORIES, analytics,
                    ANALYTICS_BY_CATEGORY);
            appendCountLines(report, "By priority", InputValidator.PRIORITIES, analytics,
                    ANALYTICS_BY_PRIORITY);
        } else {
            report.append("--- Advisory narrative (information only) ---\n")
                    .append(advisory).append('\n');
            report.append("--- Analytics snapshot ---\n")
                    .append("By status: ").append(analytics[ANALYTICS_BY_STATUS]).append('\n')
                    .append("By category: ").append(analytics[ANALYTICS_BY_CATEGORY]).append('\n')
                    .append("By priority: ").append(analytics[ANALYTICS_BY_PRIORITY]).append('\n');
        }

        if (TYPE_ISSUES.equals(type)) {
            report.append("--- Issue list ---\n");
            for (int i = 0; i < issues.length; i++) {
                report.append(FileManager.escapeField(issues[i].getIssueId()))
                        .append(" | ").append(FileManager.escapeField(issues[i].getCategory()))
                        .append(" | ").append(FileManager.escapeField(issues[i].getPriority()))
                        .append(" | ").append(FileManager.escapeField(issues[i].getStatus()))
                        .append(" | ").append(FileManager.escapeField(issues[i].getLocation()))
                        .append(" | ")
                        .append(FileManager.escapeField(issues[i].getAssignedStaffId()))
                        .append('\n');
            }
        }
        return report.toString();
    }

    /**
     * Appends one labelled count section to a report.
     *
     * @param report report builder
     * @param label section label
     * @param values fixed values in the documented order
     * @param analytics computed analytics fields
     * @param fieldIndex index of the matching delimited count string
     */
    private static void appendCountLines(StringBuilder report, String label, String[] values,
            String[] analytics, int fieldIndex) {
        report.append("--- ").append(label).append(" ---\n");
        String[] counts = analytics[fieldIndex].split(";");
        for (int i = 0; i < values.length && i < counts.length; i++) {
            report.append(counts[i]).append('\n');
        }
    }

    /**
     * Writes one report through a temporary file and atomic replacement.
     *
     * @param fileName simple report file name
     * @param content complete report text
     * @throws StorageException when the write or move fails
     */
    private static void writeReport(String fileName, String content) throws StorageException {
        Path folder = Paths.get(REPORTS_DIR).toAbsolutePath().normalize();
        Path target = folder.resolve(fileName);
        Path temporary = Paths.get(target.toString() + TMP_SUFFIX);
        try {
            Files.createDirectories(folder);
            try (BufferedWriter writer = Files.newBufferedWriter(temporary,
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING)) {
                writer.write(content);
            }
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new StorageException("Could not save the report.", exception);
        }
    }

    /**
     * Builds a delimited count string for one fixed value set.
     *
     * @param values fixed values in documented order
     * @param issues current issue copy
     * @param field issue field to count
     * @param delimiter separator between values
     * @return delimited {@code value:count} text
     */
    private static String countString(String[] values, CampusIssue[] issues, String field,
            String delimiter) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                result.append(delimiter);
            }
            result.append(values[i]).append(':').append(countValue(values[i], issues, field));
        }
        return result.toString();
    }

    /**
     * Counts issues matching one fixed value.
     *
     * @param value fixed value to match
     * @param issues current issue copy
     * @param field issue field to inspect
     * @return number of matching issues
     */
    private static int countValue(String value, CampusIssue[] issues, String field) {
        int count = 0;
        for (int i = 0; i < issues.length; i++) {
            String candidate;
            if ("status".equals(field)) {
                candidate = issues[i].getStatus();
            } else if ("category".equals(field)) {
                candidate = issues[i].getCategory();
            } else {
                candidate = issues[i].getPriority();
            }
            if (value.equals(candidate)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Sorts the valid part of a report-name array with a simple selection sort.
     *
     * @param names report-name buffer
     * @param count number of valid names
     */
    private static void sort(String[] names, int count) {
        for (int i = 0; i < count - 1; i++) {
            int smallest = i;
            for (int j = i + 1; j < count; j++) {
                if (names[j].compareTo(names[smallest]) < 0) {
                    smallest = j;
                }
            }
            if (smallest != i) {
                String swap = names[i];
                names[i] = names[smallest];
                names[smallest] = swap;
            }
        }
    }

    /**
     * Copies the valid part of a String buffer into a right-sized array.
     *
     * @param buffer source buffer
     * @param count number of valid elements
     * @return right-sized array
     */
    private static String[] copyOf(String[] buffer, int count) {
        String[] result = new String[count];
        for (int i = 0; i < count; i++) {
            result[i] = buffer[i];
        }
        return result;
    }

    /**
     * Bounds prompt text before it is sent to the AI provider.
     *
     * @param value raw prompt text
     * @param maximum maximum character count
     * @return bounded prompt text
     */
    private static String limitText(String value, int maximum) {
        String text = value == null ? "" : value;
        return text.length() > maximum ? text.substring(0, maximum) : text;
    }

}
