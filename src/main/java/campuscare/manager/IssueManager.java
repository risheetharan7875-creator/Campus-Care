package campuscare.manager;

import campuscare.exception.NotFoundException;
import campuscare.exception.StorageException;
import campuscare.exception.ValidationException;
import campuscare.model.AIAnalysis;
import campuscare.model.CampusIssue;
import campuscare.model.Feedback;
import campuscare.model.IssueHistory;
import campuscare.model.User;
import campuscare.service.InputValidator;
import java.util.Locale;

/**
 * Owns the issue, history, feedback and AI-analysis arrays and counters.
 *
 * <p>Every mutation saves the affected store immediately. All searches use
 * plain loops over the valid part of each array, and withdrawal uses shift-left
 * deletion on the issue and child-record arrays.</p>
 */
public class IssueManager {

    /** Maximum number of issues (D-05). */
    public static final int ISSUE_CAPACITY = 500;

    /** Maximum number of history entries (D-05). */
    public static final int HISTORY_CAPACITY = 2000;

    /** Maximum number of feedback records (D-05). */
    public static final int FEEDBACK_CAPACITY = 500;

    /** Maximum number of AI analyses (D-05). */
    public static final int ANALYSIS_CAPACITY = 1000;

    private final FileManager fileManager;
    private final UserManager userManager;

    private final CampusIssue[] issues = new CampusIssue[ISSUE_CAPACITY];
    private final IssueHistory[] histories = new IssueHistory[HISTORY_CAPACITY];
    private final Feedback[] feedbacks = new Feedback[FEEDBACK_CAPACITY];
    private final AIAnalysis[] analyses = new AIAnalysis[ANALYSIS_CAPACITY];

    private int issueCount = 0;
    private int historyCount = 0;
    private int feedbackCount = 0;
    private int analysisCount = 0;

    /**
     * @param fileManager file persistence helper
     * @param userManager loaded user store for referential checks
     */
    public IssueManager(FileManager fileManager, UserManager userManager) {
        this.fileManager = fileManager;
        this.userManager = userManager;
    }

    /**
     * Loads all four stores. Orphaned child records are skipped.
     *
     * @throws StorageException when a file cannot be read
     */
    public void loadAll() throws StorageException {
        loadIssues();
        loadHistories();
        loadFeedback();
        loadAnalyses();
    }

    /**
     * Submits a new issue with SUBMITTED status and MEDIUM priority.
     *
     * @param reporterId student user ID
     * @param title issue title
     * @param description detailed description
     * @param category one of the eight fixed categories
     * @param location campus location
     * @return created issue
     * @throws ValidationException when a field or reporter is invalid
     * @throws StorageException when storage is full or fails
     */
    public CampusIssue submitIssue(String reporterId, String title, String description,
            String category, String location) throws ValidationException, StorageException {
        User reporter = userManager.findByUserId(reporterId);
        if (reporter == null || !User.ROLE_STUDENT.equals(reporter.getRole())) {
            throw new ValidationException("Reporter must be an active student.", "reporterId");
        }
        String checkedTitle = InputValidator.requireTitle(title);
        String checkedDescription = InputValidator.requireDescription(description);
        String checkedCategory = InputValidator.requireCategory(category);
        String checkedLocation = InputValidator.requireLocation(location);

        String id = generateIssueId();
        String now = FileManager.now();
        CampusIssue issue = new CampusIssue(id, reporterId, checkedTitle, checkedDescription,
                checkedCategory, checkedLocation, now, "MEDIUM", "SUBMITTED");
        addIssue(issue);
        addHistory(new IssueHistory(generateHistoryId(), id, reporterId, "SUBMIT",
                "", "SUBMITTED", "Issue created", now));
        saveIssues();
        saveHistory();
        return issue;
    }

    /**
     * Edits the four reporter-owned fields of an issue that is still SUBMITTED.
     *
     * @param issueId issue ID
     * @param reporterId signed-in student ID
     * @param title replacement title
     * @param description replacement description
     * @param category replacement fixed category
     * @param location replacement campus location
     * @return updated issue
     * @throws ValidationException when the reporter, field or status is invalid
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    public CampusIssue editOwnIssue(String issueId, String reporterId, String title,
            String description, String category, String location)
            throws ValidationException, NotFoundException, StorageException {
        CampusIssue issue = requireOwnSubmittedIssue(issueId, reporterId);
        String checkedTitle = InputValidator.requireTitle(title);
        String checkedDescription = InputValidator.requireDescription(description);
        String checkedCategory = InputValidator.requireCategory(category);
        String checkedLocation = InputValidator.requireLocation(location);

        String now = FileManager.now();
        issue.setTitle(checkedTitle);
        issue.setDescription(checkedDescription);
        issue.setCategory(checkedCategory);
        issue.setLocation(checkedLocation);
        issue.setUpdatedAt(now);
        addHistory(new IssueHistory(generateHistoryId(), issueId, reporterId, "EDIT",
                issue.getStatus(), issue.getStatus(), "Reporter updated report details", now));
        saveIssues();
        saveHistory();
        return issue;
    }

    /**
     * Withdraws a SUBMITTED issue and its related child records.
     *
     * <p>The issue and every history, feedback and AI row for that ID are removed
     * with shift-left loops. The ID may be reused because no related record
     * remains; fixed statuses are unchanged because withdrawal is a deletion,
     * not an invented status transition.</p>
     *
     * @param issueId issue ID
     * @param reporterId signed-in student ID
     * @throws ValidationException when the reporter or status is invalid
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    public void withdrawOwnIssue(String issueId, String reporterId)
            throws ValidationException, NotFoundException, StorageException {
        requireOwnSubmittedIssue(issueId, reporterId);
        removeIssueById(issueId);
        removeHistoriesByIssue(issueId);
        removeFeedbackByIssue(issueId);
        removeAnalysesByIssue(issueId);
        fileManager.log("INFO", "Issue " + issueId + " withdrawn by " + reporterId + ".");
        saveAll();
    }

    /**
     * Finds an issue by ID.
     *
     * @param issueId issue ID
     * @return issue or null
     */
    public CampusIssue findById(String issueId) {
        for (int i = 0; i < issueCount; i++) {
            if (issues[i].getIssueId().equals(issueId)) {
                return issues[i];
            }
        }
        return null;
    }

    /**
     * Returns all issues submitted by one student.
     *
     * @param reporterId student user ID
     * @return matching issue copy
     */
    public CampusIssue[] findByReporter(String reporterId) {
        int matches = 0;
        for (int i = 0; i < issueCount; i++) {
            if (issues[i].getReporterId().equals(reporterId)) {
                matches++;
            }
        }
        CampusIssue[] result = new CampusIssue[matches];
        int index = 0;
        for (int i = 0; i < issueCount; i++) {
            if (issues[i].getReporterId().equals(reporterId)) {
                result[index] = issues[i];
                index++;
            }
        }
        return result;
    }

    /**
     * Returns a copy of all issues.
     *
     * @return issue copy
     */
    public CampusIssue[] findAll() {
        CampusIssue[] result = new CampusIssue[issueCount];
        for (int i = 0; i < issueCount; i++) {
            result[i] = issues[i];
        }
        return result;
    }

    /**
     * Applies a validated status transition and records history.
     *
     * @param issueId issue ID
     * @param newStatus requested status
     * @param actorId acting user ID
     * @param note short note
     * @throws ValidationException when status or transition is invalid
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    public void transition(String issueId, String newStatus, String actorId, String note)
            throws ValidationException, NotFoundException, StorageException {
        CampusIssue issue = requireIssue(issueId);
        if (!InputValidator.isValidStatus(newStatus)) {
            throw new ValidationException("Unknown status.", "status");
        }
        if (!InputValidator.isValidTransition(issue.getStatus(), newStatus)) {
            throw new ValidationException("That status transition is not allowed.", "status");
        }
        String from = issue.getStatus();
        String now = FileManager.now();
        issue.setStatus(newStatus);
        issue.setUpdatedAt(now);
        addHistory(new IssueHistory(generateHistoryId(), issueId, actorId, "STATUS",
                from, newStatus, note, now));
        saveIssues();
        saveHistory();
    }

    /**
     * Sets the administrator-approved priority.
     *
     * @param issueId issue ID
     * @param priority fixed priority value
     * @param actorId acting administrator ID
     * @throws ValidationException when priority is invalid
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    public void setPriority(String issueId, String priority, String actorId)
            throws ValidationException, NotFoundException, StorageException {
        CampusIssue issue = requireIssue(issueId);
        String checked = InputValidator.requirePriority(priority);
        String now = FileManager.now();
        issue.setPriority(checked);
        issue.setUpdatedAt(now);
        addHistory(new IssueHistory(generateHistoryId(), issueId, actorId, "PRIORITY",
                issue.getStatus(), issue.getStatus(), "Priority set to " + checked, now));
        saveIssues();
        saveHistory();
    }

    /**
     * Applies an assignment to an issue and records history.
     *
     * @param issueId issue ID
     * @param staffId assigned staff ID
     * @param actorId acting administrator ID
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    public void applyAssignment(String issueId, String staffId, String actorId)
            throws NotFoundException, StorageException {
        CampusIssue issue = requireIssue(issueId);
        String from = issue.getStatus();
        String now = FileManager.now();
        issue.setStatus("ASSIGNED");
        issue.setAssignedStaffId(staffId);
        issue.setUpdatedAt(now);
        addHistory(new IssueHistory(generateHistoryId(), issueId, actorId, "ASSIGN",
                from, "ASSIGNED", "Assigned to " + staffId, now));
        saveIssues();
        saveHistory();
    }

    /**
     * Returns an issue to UNDER_REVIEW after unassignment or decline.
     *
     * @param issueId issue ID
     * @param actorId acting user ID
     * @param action history action code
     * @param note short note
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    public void applyUnassign(String issueId, String actorId, String action, String note)
            throws NotFoundException, StorageException {
        CampusIssue issue = requireIssue(issueId);
        String now = FileManager.now();
        issue.setStatus("UNDER_REVIEW");
        issue.setAssignedStaffId("");
        issue.setUpdatedAt(now);
        addHistory(new IssueHistory(generateHistoryId(), issueId, actorId, action,
                "ASSIGNED", "UNDER_REVIEW", note, now));
        saveIssues();
        saveHistory();
    }

    /**
     * Marks an assigned issue as in progress after staff acceptance.
     *
     * @param issueId issue ID
     * @param actorId staff user ID
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    public void applyProgress(String issueId, String actorId)
            throws NotFoundException, StorageException {
        CampusIssue issue = requireIssue(issueId);
        String now = FileManager.now();
        issue.setStatus("IN_PROGRESS");
        issue.setUpdatedAt(now);
        addHistory(new IssueHistory(generateHistoryId(), issueId, actorId, "ACCEPT",
                "ASSIGNED", "IN_PROGRESS", "Assignment accepted", now));
        saveIssues();
        saveHistory();
    }

    /**
     * Marks an issue resolved with final remarks.
     *
     * @param issueId issue ID
     * @param remarks resolution remarks
     * @param actorId staff user ID
     * @throws ValidationException when remarks are invalid
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    public void applyResolution(String issueId, String remarks, String actorId)
            throws ValidationException, NotFoundException, StorageException {
        CampusIssue issue = requireIssue(issueId);
        String checked = InputValidator.requireRemarks(remarks);
        String now = FileManager.now();
        issue.setStatus("RESOLVED");
        issue.setResolutionRemarks(checked);
        issue.setUpdatedAt(now);
        addHistory(new IssueHistory(generateHistoryId(), issueId, actorId, "RESOLVE",
                "IN_PROGRESS", "RESOLVED", checked, now));
        saveIssues();
        saveHistory();
    }

    /**
     * Adds student feedback for a resolved issue.
     *
     * @param issueId linked issue ID
     * @param studentId student user ID
     * @param rating rating from 1 to 5
     * @param comment optional comment
     * @return created feedback
     * @throws ValidationException when input or precondition is invalid
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when storage fails
     */
    public Feedback addFeedback(String issueId, String studentId, int rating, String comment)
            throws ValidationException, NotFoundException, StorageException {
        CampusIssue issue = requireIssue(issueId);
        if (!issue.getReporterId().equals(studentId)) {
            throw new ValidationException("Only the reporter may give feedback.", "studentId");
        }
        if (!"RESOLVED".equals(issue.getStatus()) && !"CLOSED".equals(issue.getStatus())) {
            throw new ValidationException("Feedback is available after resolution.", "issueId");
        }
        for (int i = 0; i < feedbackCount; i++) {
            if (feedbacks[i].getIssueId().equals(issueId)) {
                throw new ValidationException("Feedback was already submitted.", "issueId");
            }
        }
        int checkedRating = InputValidator.requireRating(rating);
        String checkedComment = InputValidator.requireComment(comment);
        Feedback feedback = new Feedback(generateFeedbackId(), issueId, studentId,
                checkedRating, checkedComment, FileManager.now());
        addFeedbackRecord(feedback);
        saveFeedback();
        return feedback;
    }

    /**
     * Stores an AI analysis record.
     *
     * @param issueId issue ID, or empty for campus-wide analysis
     * @param requestedBy requesting user ID
     * @param feature AI feature name
     * @param prompt bounded prompt
     * @param reply reply or fallback text
     * @param aiAvailable true when the provider replied
     * @return created analysis
     * @throws ValidationException when required fields are empty
     * @throws StorageException when the array is full or saving fails
     */
    public AIAnalysis addAnalysis(String issueId, String requestedBy, String feature,
            String prompt, String reply, boolean aiAvailable)
            throws ValidationException, StorageException {
        if (feature == null || feature.trim().isEmpty()
                || requestedBy == null || requestedBy.trim().isEmpty()) {
            throw new ValidationException("AI feature and requester are required.", "feature");
        }
        AIAnalysis analysis = new AIAnalysis(generateAnalysisId(),
                issueId == null ? "" : issueId, requestedBy, feature,
                prompt == null ? "" : prompt, reply == null ? "" : reply,
                FileManager.now(), aiAvailable);
        addAnalysisRecord(analysis);
        saveAnalyses();
        return analysis;
    }

    /**
     * Returns history entries for one issue.
     *
     * @param issueId issue ID
     * @return history copy
     */
    public IssueHistory[] findHistoryByIssue(String issueId) {
        int matches = 0;
        for (int i = 0; i < historyCount; i++) {
            if (histories[i].getIssueId().equals(issueId)) {
                matches++;
            }
        }
        IssueHistory[] result = new IssueHistory[matches];
        int index = 0;
        for (int i = 0; i < historyCount; i++) {
            if (histories[i].getIssueId().equals(issueId)) {
                result[index] = histories[i];
                index++;
            }
        }
        return result;
    }

    /**
     * Finds feedback for one issue.
     *
     * @param issueId issue ID
     * @return feedback or null
     */
    public Feedback findFeedbackByIssue(String issueId) {
        for (int i = 0; i < feedbackCount; i++) {
            if (feedbacks[i].getIssueId().equals(issueId)) {
                return feedbacks[i];
            }
        }
        return null;
    }

    /**
     * Returns all feedback for administrator review.
     *
     * @return feedback copy
     */
    public Feedback[] findAllFeedback() {
        Feedback[] result = new Feedback[feedbackCount];
        for (int i = 0; i < feedbackCount; i++) {
            result[i] = feedbacks[i];
        }
        return result;
    }

    /**
     * Returns AI analyses for one issue.
     *
     * @param issueId issue ID
     * @return analysis copy
     */
    public AIAnalysis[] findAnalysesByIssue(String issueId) {
        int matches = 0;
        for (int i = 0; i < analysisCount; i++) {
            if (analyses[i].getIssueId().equals(issueId)) {
                matches++;
            }
        }
        AIAnalysis[] result = new AIAnalysis[matches];
        int index = 0;
        for (int i = 0; i < analysisCount; i++) {
            if (analyses[i].getIssueId().equals(issueId)) {
                result[index] = analyses[i];
                index++;
            }
        }
        return result;
    }

    /**
     * Returns all AI analyses for administrator review.
     *
     * @return analysis copy
     */
    public AIAnalysis[] findAllAnalyses() {
        AIAnalysis[] result = new AIAnalysis[analysisCount];
        for (int i = 0; i < analysisCount; i++) {
            result[i] = analyses[i];
        }
        return result;
    }

    /** @return current issue count */
    public int getIssueCount() {
        return issueCount;
    }

    /** @return current history count */
    public int getHistoryCount() {
        return historyCount;
    }

    /** @return current feedback count */
    public int getFeedbackCount() {
        return feedbackCount;
    }

    /** @return current analysis count */
    public int getAnalysisCount() {
        return analysisCount;
    }

    /**
     * Writes all four stores back to disk.
     *
     * @throws StorageException when saving fails
     */
    public void saveAll() throws StorageException {
        saveIssues();
        saveHistory();
        saveFeedback();
        saveAnalyses();
    }

    /**
     * Finds an issue or throws a safe not-found exception.
     *
     * @param issueId issue ID
     * @return issue
     * @throws NotFoundException when absent
     */
    private CampusIssue requireIssue(String issueId) throws NotFoundException {
        CampusIssue issue = findById(issueId);
        if (issue == null) {
            throw new NotFoundException("Issue not found.");
        }
        return issue;
    }

    /**
     * Requires that an issue belongs to the caller and is still editable.
     *
     * @param issueId issue ID
     * @param reporterId signed-in student ID
     * @return matching issue
     * @throws ValidationException when ownership or status blocks the action
     * @throws NotFoundException when the issue is missing
     */
    private CampusIssue requireOwnSubmittedIssue(String issueId, String reporterId)
            throws ValidationException, NotFoundException {
        CampusIssue issue = requireIssue(issueId);
        if (!issue.getReporterId().equals(reporterId)) {
            throw new ValidationException("This report belongs to another student.", "issueId");
        }
        if (!"SUBMITTED".equals(issue.getStatus())) {
            throw new ValidationException(
                    "Only a report that is still SUBMITTED can be changed.", "status");
        }
        return issue;
    }

    /**
     * Loads issues whose reporter exists.
     *
     * @throws StorageException when reading fails
     */
    private void loadIssues() throws StorageException {
        String[] lines = fileManager.readLines(FileManager.ISSUES_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] fields = FileManager.splitFields(lines[i]);
            if (fields.length != 12) {
                fileManager.log("WARN", "Skipped corrupt issues.txt line " + (i + 1) + ".");
                continue;
            }
            try {
                if (!InputValidator.isValidId(fields[0], "ISS")
                        || !InputValidator.isValidCategory(fields[4])
                        || !InputValidator.isValidPriority(fields[7])
                        || !InputValidator.isValidStatus(fields[8])
                        || userManager.findByUserId(fields[1]) == null
                        || findById(fields[0]) != null) {
                    fileManager.log("WARN", "Skipped invalid issues.txt line " + (i + 1) + ".");
                    continue;
                }
                CampusIssue issue = new CampusIssue(fields[0], fields[1], fields[2],
                        fields[3], fields[4], fields[5], fields[6], fields[7], fields[8]);
                issue.setAssignedStaffId(fields[9]);
                issue.setResolutionRemarks(fields[10]);
                issue.setUpdatedAt(fields[11]);
                addIssue(issue);
            } catch (StorageException exception) {
                fileManager.log("WARN", "Skipped issues.txt line " + (i + 1) + " at capacity.");
            }
        }
    }

    /**
     * Loads history entries whose issue exists.
     *
     * @throws StorageException when reading fails
     */
    private void loadHistories() throws StorageException {
        String[] lines = fileManager.readLines(FileManager.HISTORY_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] fields = FileManager.splitFields(lines[i]);
            if (fields.length != 8 || findById(fields[1]) == null
                    || !InputValidator.isValidId(fields[0], "HIS")) {
                fileManager.log("WARN", "Skipped corrupt history.txt line " + (i + 1) + ".");
                continue;
            }
            try {
                addHistory(new IssueHistory(fields[0], fields[1], fields[2], fields[3],
                        fields[4], fields[5], fields[6], fields[7]));
            } catch (StorageException exception) {
                fileManager.log("WARN", "Skipped history.txt line " + (i + 1) + " at capacity.");
            }
        }
    }

    /**
     * Loads feedback whose issue and student exist.
     *
     * @throws StorageException when reading fails
     */
    private void loadFeedback() throws StorageException {
        String[] lines = fileManager.readLines(FileManager.FEEDBACK_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] fields = FileManager.splitFields(lines[i]);
            boolean valid = fields.length == 6
                    && InputValidator.isValidId(fields[0], "FBK")
                    && findById(fields[1]) != null
                    && userManager.findByUserId(fields[2]) != null;
            int rating = -1;
            if (valid) {
                try {
                    rating = Integer.parseInt(fields[3]);
                } catch (NumberFormatException exception) {
                    valid = false;
                }
            }
            if (!valid || rating < 1 || rating > 5 || findFeedbackByIssue(fields[1]) != null) {
                fileManager.log("WARN", "Skipped corrupt feedback.txt line " + (i + 1) + ".");
                continue;
            }
            try {
                addFeedbackRecord(new Feedback(fields[0], fields[1], fields[2], rating,
                        fields[4], fields[5]));
            } catch (StorageException exception) {
                fileManager.log("WARN", "Skipped feedback.txt line " + (i + 1) + " at capacity.");
            }
        }
    }

    /**
     * Loads AI analyses whose issue reference is valid.
     *
     * @throws StorageException when reading fails
     */
    private void loadAnalyses() throws StorageException {
        String[] lines = fileManager.readLines(FileManager.AI_ANALYSIS_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] fields = FileManager.splitFields(lines[i]);
            boolean valid = fields.length == 8
                    && InputValidator.isValidId(fields[0], "AI")
                    && (fields[1].isEmpty() || findById(fields[1]) != null)
                    && userManager.findByUserId(fields[2]) != null
                    && !fields[3].isEmpty();
            boolean available = valid && Boolean.parseBoolean(fields[7]);
            if (!valid) {
                fileManager.log("WARN", "Skipped corrupt ai_analysis.txt line " + (i + 1) + ".");
                continue;
            }
            try {
                addAnalysisRecord(new AIAnalysis(fields[0], fields[1], fields[2], fields[3],
                        fields[4], fields[5], fields[6], available));
            } catch (StorageException exception) {
                fileManager.log("WARN", "Skipped analysis line " + (i + 1) + " at capacity.");
            }
        }
    }

    /**
     * Inserts an issue after duplicate-ID and capacity checks.
     *
     * @param issue issue to insert
     * @throws StorageException when full
     */
    private void addIssue(CampusIssue issue) throws StorageException {
        for (int i = 0; i < issueCount; i++) {
            if (issues[i].getIssueId().equals(issue.getIssueId())) {
                return;
            }
        }
        if (issueCount == ISSUE_CAPACITY) {
            throw new StorageException("Issue capacity is full.");
        }
        issues[issueCount] = issue;
        issueCount++;
    }

    /**
     * Inserts a history entry after duplicate-ID and capacity checks.
     *
     * @param history entry to insert
     * @throws StorageException when full
     */
    private void addHistory(IssueHistory history) throws StorageException {
        for (int i = 0; i < historyCount; i++) {
            if (histories[i].getHistoryId().equals(history.getHistoryId())) {
                return;
            }
        }
        if (historyCount == HISTORY_CAPACITY) {
            throw new StorageException("History capacity is full.");
        }
        histories[historyCount] = history;
        historyCount++;
    }

    /**
     * Inserts feedback after duplicate-ID and capacity checks.
     *
     * @param feedback feedback to insert
     * @throws StorageException when full
     */
    private void addFeedbackRecord(Feedback feedback) throws StorageException {
        for (int i = 0; i < feedbackCount; i++) {
            if (feedbacks[i].getFeedbackId().equals(feedback.getFeedbackId())) {
                return;
            }
        }
        if (feedbackCount == FEEDBACK_CAPACITY) {
            throw new StorageException("Feedback capacity is full.");
        }
        feedbacks[feedbackCount] = feedback;
        feedbackCount++;
    }

    /**
     * Inserts an analysis after duplicate-ID and capacity checks.
     *
     * @param analysis analysis to insert
     * @throws StorageException when full
     */
    private void addAnalysisRecord(AIAnalysis analysis) throws StorageException {
        for (int i = 0; i < analysisCount; i++) {
            if (analyses[i].getAnalysisId().equals(analysis.getAnalysisId())) {
                return;
            }
        }
        if (analysisCount == ANALYSIS_CAPACITY) {
            throw new StorageException("Analysis capacity is full.");
        }
        analyses[analysisCount] = analysis;
        analysisCount++;
    }

    /**
     * Removes one issue with a plain shift-left loop.
     *
     * @param issueId issue ID to remove
     */
    private void removeIssueById(String issueId) {
        for (int i = 0; i < issueCount; i++) {
            if (issues[i].getIssueId().equals(issueId)) {
                shiftLeft(issues, i, issueCount);
                issueCount--;
                issues[issueCount] = null;
                return;
            }
        }
    }

    /**
     * Removes every history entry for one issue with a plain shift-left loop.
     *
     * @param issueId issue ID whose history is removed
     */
    private void removeHistoriesByIssue(String issueId) {
        for (int i = 0; i < historyCount; i++) {
            if (histories[i].getIssueId().equals(issueId)) {
                shiftLeft(histories, i, historyCount);
                historyCount--;
                histories[historyCount] = null;
                i--;
            }
        }
    }

    /**
     * Removes the feedback record for one issue with a plain shift-left loop.
     *
     * @param issueId issue ID whose feedback is removed
     */
    private void removeFeedbackByIssue(String issueId) {
        for (int i = 0; i < feedbackCount; i++) {
            if (feedbacks[i].getIssueId().equals(issueId)) {
                shiftLeft(feedbacks, i, feedbackCount);
                feedbackCount--;
                feedbacks[feedbackCount] = null;
                i--;
            }
        }
    }

    /**
     * Removes every AI analysis for one issue with a plain shift-left loop.
     *
     * @param issueId issue ID whose analyses are removed
     */
    private void removeAnalysesByIssue(String issueId) {
        for (int i = 0; i < analysisCount; i++) {
            if (analyses[i].getIssueId().equals(issueId)) {
                shiftLeft(analyses, i, analysisCount);
                analysisCount--;
                analyses[analysisCount] = null;
                i--;
            }
        }
    }

    /**
     * Shifts one object array left from the removed index to the last valid slot.
     *
     * @param array object array owned by this manager
     * @param from index that was removed
     * @param count count before removal
     */
    private static void shiftLeft(Object[] array, int from, int count) {
        for (int i = from; i < count - 1; i++) {
            array[i] = array[i + 1];
        }
    }

    /**
     * Generates an unused issue ID.
     *
     * @return issue ID
     * @throws StorageException when full
     */
    private String generateIssueId() throws StorageException {
        for (int number = 1; number <= ISSUE_CAPACITY; number++) {
            String candidate = "ISS" + padded(number);
            if (findById(candidate) == null) {
                return candidate;
            }
        }
        throw new StorageException("Issue capacity is full.");
    }

    /**
     * Generates an unused history ID.
     *
     * @return history ID
     * @throws StorageException when full
     */
    private String generateHistoryId() throws StorageException {
        for (int number = 1; number <= HISTORY_CAPACITY; number++) {
            String candidate = "HIS" + padded(number);
            boolean used = false;
            for (int i = 0; i < historyCount; i++) {
                if (candidate.equals(histories[i].getHistoryId())) {
                    used = true;
                    break;
                }
            }
            if (!used) {
                return candidate;
            }
        }
        throw new StorageException("History capacity is full.");
    }

    /**
     * Generates an unused feedback ID.
     *
     * @return feedback ID
     * @throws StorageException when full
     */
    private String generateFeedbackId() throws StorageException {
        for (int number = 1; number <= FEEDBACK_CAPACITY; number++) {
            String candidate = "FBK" + padded(number);
            boolean used = false;
            for (int i = 0; i < feedbackCount; i++) {
                if (candidate.equals(feedbacks[i].getFeedbackId())) {
                    used = true;
                    break;
                }
            }
            if (!used) {
                return candidate;
            }
        }
        throw new StorageException("Feedback capacity is full.");
    }

    /**
     * Generates an unused analysis ID.
     *
     * @return analysis ID
     * @throws StorageException when full
     */
    private String generateAnalysisId() throws StorageException {
        for (int number = 1; number <= ANALYSIS_CAPACITY; number++) {
            String candidate = "AI" + padded(number);
            boolean used = false;
            for (int i = 0; i < analysisCount; i++) {
                if (candidate.equals(analyses[i].getAnalysisId())) {
                    used = true;
                    break;
                }
            }
            if (!used) {
                return candidate;
            }
        }
        throw new StorageException("Analysis capacity is full.");
    }

    /**
     * Pads an ID number to four digits.
     *
     * @param number positive number
     * @return four-character suffix
     */
    private String padded(int number) {
        return String.format(Locale.ROOT, "%04d", number);
    }

    /** @throws StorageException when saving fails */
    private void saveIssues() throws StorageException {
        String[] lines = new String[issueCount];
        for (int i = 0; i < issueCount; i++) {
            CampusIssue issue = issues[i];
            StringBuilder line = new StringBuilder();
            appendField(line, issue.getIssueId());
            appendField(line, issue.getReporterId());
            appendField(line, issue.getTitle());
            appendField(line, issue.getDescription());
            appendField(line, issue.getCategory());
            appendField(line, issue.getLocation());
            appendField(line, issue.getCreatedAt());
            appendField(line, issue.getPriority());
            appendField(line, issue.getStatus());
            appendField(line, issue.getAssignedStaffId());
            appendField(line, issue.getResolutionRemarks());
            line.append(FileManager.escapeField(issue.getUpdatedAt()));
            lines[i] = line.toString();
        }
        fileManager.saveLines(FileManager.ISSUES_FILE, lines);
    }

    /** @throws StorageException when saving fails */
    private void saveHistory() throws StorageException {
        String[] lines = new String[historyCount];
        for (int i = 0; i < historyCount; i++) {
            IssueHistory entry = histories[i];
            StringBuilder line = new StringBuilder();
            appendField(line, entry.getHistoryId());
            appendField(line, entry.getIssueId());
            appendField(line, entry.getActorId());
            appendField(line, entry.getAction());
            appendField(line, entry.getFromStatus());
            appendField(line, entry.getToStatus());
            appendField(line, entry.getNote());
            line.append(FileManager.escapeField(entry.getTimestamp()));
            lines[i] = line.toString();
        }
        fileManager.saveLines(FileManager.HISTORY_FILE, lines);
    }

    /** @throws StorageException when saving fails */
    private void saveFeedback() throws StorageException {
        String[] lines = new String[feedbackCount];
        for (int i = 0; i < feedbackCount; i++) {
            Feedback entry = feedbacks[i];
            StringBuilder line = new StringBuilder();
            appendField(line, entry.getFeedbackId());
            appendField(line, entry.getIssueId());
            appendField(line, entry.getStudentId());
            line.append(entry.getRating()).append('|');
            appendField(line, entry.getComment());
            line.append(FileManager.escapeField(entry.getSubmittedAt()));
            lines[i] = line.toString();
        }
        fileManager.saveLines(FileManager.FEEDBACK_FILE, lines);
    }

    /** @throws StorageException when saving fails */
    private void saveAnalyses() throws StorageException {
        String[] lines = new String[analysisCount];
        for (int i = 0; i < analysisCount; i++) {
            AIAnalysis entry = analyses[i];
            StringBuilder line = new StringBuilder();
            appendField(line, entry.getAnalysisId());
            appendField(line, entry.getIssueId());
            appendField(line, entry.getRequestedBy());
            appendField(line, entry.getFeature());
            appendField(line, entry.getPrompt());
            appendField(line, entry.getReply());
            appendField(line, entry.getCreatedAt());
            line.append(entry.isAiAvailable());
            lines[i] = line.toString();
        }
        fileManager.saveLines(FileManager.AI_ANALYSIS_FILE, lines);
    }

    /**
     * Appends one escaped field and a pipe separator.
     *
     * @param line line builder
     * @param value field value
     */
    private void appendField(StringBuilder line, String value) {
        line.append(FileManager.escapeField(value)).append('|');
    }
}
