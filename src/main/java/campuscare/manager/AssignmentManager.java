package campuscare.manager;

import campuscare.exception.NotFoundException;
import campuscare.exception.StorageException;
import campuscare.exception.ValidationException;
import campuscare.model.CampusIssue;
import campuscare.model.MaintenanceRecord;
import campuscare.model.MaintenanceStaff;
import campuscare.model.User;
import campuscare.service.InputValidator;
import java.util.Locale;

/**
 * Owns the maintenance-assignment array and its explicit counter.
 *
 * <p>Assignment, acceptance, decline and resolution update the linked issue and
 * history through {@link IssueManager}, then save the affected stores.</p>
 */
public class AssignmentManager {

    /** Maximum number of assignment records (D-05). */
    public static final int RECORD_CAPACITY = 500;

    private static final String STATE_PENDING = "PENDING";
    private static final String STATE_ACCEPTED = "ACCEPTED";
    private static final String STATE_DECLINED = "DECLINED";
    private static final String STATE_UNASSIGNED = "UNASSIGNED";
    private static final String STATE_REASSIGNED = "REASSIGNED";
    private static final String STATE_COMPLETED = "COMPLETED";

    private final FileManager fileManager;
    private final UserManager userManager;
    private final IssueManager issueManager;

    private final MaintenanceRecord[] records = new MaintenanceRecord[RECORD_CAPACITY];
    private int recordCount = 0;

    /**
     * @param fileManager file persistence helper
     * @param userManager loaded user store
     * @param issueManager loaded issue store
     */
    public AssignmentManager(FileManager fileManager, UserManager userManager,
            IssueManager issueManager) {
        this.fileManager = fileManager;
        this.userManager = userManager;
        this.issueManager = issueManager;
    }

    /**
     * Loads assignment records whose issue and staff still exist.
     *
     * @throws StorageException when reading fails
     */
    public void loadAll() throws StorageException {
        String[] lines = fileManager.readLines(FileManager.ASSIGNMENTS_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] fields = FileManager.splitFields(lines[i]);
            boolean valid = fields.length == 11
                    && InputValidator.isValidId(fields[0], "REC")
                    && issueManager.findById(fields[1]) != null
                    && userManager.findByUserId(fields[2]) != null
                    && isKnownState(fields[10]);
            if (!valid) {
                fileManager.log("WARN", "Skipped corrupt assignments.txt line " + (i + 1) + ".");
                continue;
            }
            try {
                MaintenanceRecord record = new MaintenanceRecord(fields[0], fields[1], fields[2],
                        fields[3], fields[10]);
                record.setAccepted(Boolean.parseBoolean(fields[4]));
                record.setDeclineReason(fields[5]);
                record.setProgressNote(fields[6]);
                record.setActions(fields[7]);
                record.setResolutionRemarks(fields[8]);
                record.setCompletedAt(fields[9]);
                addRecord(record);
            } catch (StorageException exception) {
                fileManager.log("WARN", "Skipped assignment line " + (i + 1) + " at capacity.");
            }
        }
    }

    /**
     * Assigns or reassigns an active staff member to an issue.
     *
     * <p>A first assignment requires UNDER_REVIEW. Reassignment from
     * IN_PROGRESS marks the old record REASSIGNED before creating a new
     * PENDING record, as required by D-19.</p>
     *
     * @param issueId issue ID
     * @param staffId target staff ID
     * @param actorId administrator ID
     * @return created assignment record
     * @throws ValidationException when staff or precondition is invalid
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when storage fails
     */
    public MaintenanceRecord assign(String issueId, String staffId, String actorId)
            throws ValidationException, NotFoundException, StorageException {
        MaintenanceStaff staff = requireActiveStaff(staffId);
        CampusIssue issue = issueManager.findById(issueId);
        if (issue == null) {
            throw new NotFoundException("Issue not found.");
        }
        MaintenanceRecord active = findActiveByIssue(issueId);
        if ("ASSIGNED".equals(issue.getStatus()) && active != null) {
            throw new ValidationException("Issue already has an active assignment.", "issueId");
        }
        if (!"UNDER_REVIEW".equals(issue.getStatus())
                && !"IN_PROGRESS".equals(issue.getStatus())) {
            throw new ValidationException("Issue cannot be assigned from its current status.",
                    "status");
        }

        int staffActive = countActiveForStaff(staffId);
        if (staffActive >= staff.getMaxConcurrent()) {
            throw new ValidationException("Staff member has reached the assignment limit.",
                    "staffId");
        }

        if ("IN_PROGRESS".equals(issue.getStatus())) {
            if (active == null) {
                throw new ValidationException("No active assignment to reassign.", "issueId");
            }
            active.setState(STATE_REASSIGNED);
        } else if (active != null) {
            throw new ValidationException("Issue already has an active assignment.", "issueId");
        }

        MaintenanceRecord record = new MaintenanceRecord(generateRecordId(), issueId, staffId,
                FileManager.now(), STATE_PENDING);
        addRecord(record);
        issueManager.applyAssignment(issueId, staffId, actorId);
        saveAll();
        return record;
    }

    /**
     * Accepts a pending assignment.
     *
     * @param issueId issue ID
     * @param staffId assigned staff ID
     * @throws ValidationException when no pending assignment belongs to the staff member
     * @throws StorageException when saving fails
     */
    public void accept(String issueId, String staffId)
            throws ValidationException, NotFoundException, StorageException {
        MaintenanceRecord record = requireAssignedRecord(issueId, staffId);
        if (!STATE_PENDING.equals(record.getState())) {
            throw new ValidationException("Only a pending assignment can be accepted.", "issueId");
        }
        record.setAccepted(true);
        record.setState(STATE_ACCEPTED);
        issueManager.applyProgress(issueId, staffId);
        saveAll();
    }

    /**
     * Declines a pending assignment with a reason.
     *
     * @param issueId issue ID
     * @param staffId assigned staff ID
     * @param reason decline reason
     * @throws ValidationException when input or state is invalid
     * @throws StorageException when saving fails
     */
    public void decline(String issueId, String staffId, String reason)
            throws ValidationException, NotFoundException, StorageException {
        MaintenanceRecord record = requireAssignedRecord(issueId, staffId);
        if (!STATE_PENDING.equals(record.getState())) {
            throw new ValidationException("Only a pending assignment can be declined.", "issueId");
        }
        String checked = InputValidator.requireReason(reason);
        record.setState(STATE_DECLINED);
        record.setDeclineReason(checked);
        issueManager.applyUnassign(issueId, staffId, "DECLINE", checked);
        saveAll();
    }

    /**
     * Records a maintenance action on an accepted assignment.
     *
     * @param issueId issue ID
     * @param staffId assigned staff ID
     * @param action action text
     * @throws ValidationException when input or state is invalid
     * @throws StorageException when saving fails
     */
    public void addAction(String issueId, String staffId, String action)
            throws ValidationException, StorageException {
        MaintenanceRecord record = requireAssignedRecord(issueId, staffId);
        if (!STATE_ACCEPTED.equals(record.getState())) {
            throw new ValidationException("Accept the assignment before adding actions.",
                    "issueId");
        }
        String checked = InputValidator.requireMediumText(action, "action");
        String existing = record.getActions();
        record.setActions(existing.isEmpty() ? checked : existing + "\n" + checked);
        saveAll();
    }

    /**
     * Stores a progress note on an accepted assignment.
     *
     * @param issueId issue ID
     * @param staffId assigned staff ID
     * @param note progress note of 10 to 1000 characters
     * @throws ValidationException when input or state is invalid
     * @throws NotFoundException when the linked issue is missing
     * @throws StorageException when saving fails
     */
    public void updateProgress(String issueId, String staffId, String note)
            throws ValidationException, NotFoundException, StorageException {
        MaintenanceRecord record = requireAssignedRecord(issueId, staffId);
        if (!STATE_ACCEPTED.equals(record.getState())) {
            throw new ValidationException("Accept the assignment before updating progress.",
                    "issueId");
        }
        record.setProgressNote(InputValidator.requireMediumText(note, "progressNote"));
        saveAll();
    }

    /**
     * Resolves an accepted assignment with final remarks.
     *
     * @param issueId issue ID
     * @param staffId assigned staff ID
     * @param remarks resolution remarks
     * @throws ValidationException when input or state is invalid
     * @throws StorageException when saving fails
     */
    public void resolve(String issueId, String staffId, String remarks)
            throws ValidationException, NotFoundException, StorageException {
        MaintenanceRecord record = requireAssignedRecord(issueId, staffId);
        if (!STATE_ACCEPTED.equals(record.getState())) {
            throw new ValidationException("Only an accepted assignment can be resolved.",
                    "issueId");
        }
        String checked = InputValidator.requireRemarks(remarks);
        record.setState(STATE_COMPLETED);
        record.setResolutionRemarks(checked);
        record.setCompletedAt(FileManager.now());
        issueManager.applyResolution(issueId, checked, staffId);
        saveAll();
    }

    /**
     * Finds assignment records for one staff member.
     *
     * @param staffId staff user ID
     * @return record copy
     */
    public MaintenanceRecord[] findByStaffId(String staffId) {
        int matches = 0;
        for (int i = 0; i < recordCount; i++) {
            if (records[i].getStaffId().equals(staffId)) {
                matches++;
            }
        }
        MaintenanceRecord[] result = new MaintenanceRecord[matches];
        int index = 0;
        for (int i = 0; i < recordCount; i++) {
            if (records[i].getStaffId().equals(staffId)) {
                result[index] = records[i];
                index++;
            }
        }
        return result;
    }

    /**
     * Finds completed work records belonging to one staff member.
     *
     * @param staffId staff user ID
     * @return completed record copy
     */
    public MaintenanceRecord[] findCompletedByStaff(String staffId) {
        MaintenanceRecord[] owned = findByStaffId(staffId);
        int matches = 0;
        for (int i = 0; i < owned.length; i++) {
            if (STATE_COMPLETED.equals(owned[i].getState())) {
                matches++;
            }
        }
        MaintenanceRecord[] result = new MaintenanceRecord[matches];
        int index = 0;
        for (int i = 0; i < owned.length; i++) {
            if (STATE_COMPLETED.equals(owned[i].getState())) {
                result[index] = owned[i];
                index++;
            }
        }
        return result;
    }

    /**
     * Finds all assignment records for one issue, including old ones.
     *
     * @param issueId issue ID
     * @return record copy
     */
    public MaintenanceRecord[] findByIssue(String issueId) {
        int matches = 0;
        for (int i = 0; i < recordCount; i++) {
            if (records[i].getIssueId().equals(issueId)) {
                matches++;
            }
        }
        MaintenanceRecord[] result = new MaintenanceRecord[matches];
        int index = 0;
        for (int i = 0; i < recordCount; i++) {
            if (records[i].getIssueId().equals(issueId)) {
                result[index] = records[i];
                index++;
            }
        }
        return result;
    }

    /**
     * Finds the active record for an issue.
     *
     * @param issueId issue ID
     * @return active record or null
     */
    public MaintenanceRecord findActiveByIssue(String issueId) {
        for (int i = 0; i < recordCount; i++) {
            if (records[i].getIssueId().equals(issueId)
                    && (STATE_PENDING.equals(records[i].getState())
                        || STATE_ACCEPTED.equals(records[i].getState()))) {
                return records[i];
            }
        }
        return null;
    }

    /**
     * Keeps assignment records consistent with an administrator status change.
     *
     * <p>Moving an accepted task back to ASSIGNED makes its active record wait
     * for acceptance again. Reopening a resolved issue restores the latest
     * completed record to ACCEPTED so the assigned staff member can continue.</p>
     *
     * @param issueId issue whose status changed
     * @param newStatus status applied by the administrator
     * @throws StorageException when the updated record cannot be saved
     */
    public void syncStatusTransition(String issueId, String newStatus) throws StorageException {
        boolean changed = false;
        if ("ASSIGNED".equals(newStatus)) {
            MaintenanceRecord active = findActiveByIssue(issueId);
            if (active != null && STATE_ACCEPTED.equals(active.getState())) {
                active.setAccepted(false);
                active.setState(STATE_PENDING);
                changed = true;
            }
        } else if ("IN_PROGRESS".equals(newStatus)) {
            MaintenanceRecord[] recordsForIssue = findByIssue(issueId);
            for (int i = recordsForIssue.length - 1; i >= 0; i--) {
                MaintenanceRecord record = recordsForIssue[i];
                if (STATE_COMPLETED.equals(record.getState())) {
                    record.setAccepted(true);
                    record.setState(STATE_ACCEPTED);
                    record.setCompletedAt("");
                    record.setResolutionRemarks("");
                    changed = true;
                    break;
                }
            }
        }
        if (changed) {
            saveAll();
        }
    }

    /**
     * Removes every assignment record for a withdrawn issue.
     *
     * <p>Normal withdrawal is allowed only while an issue is SUBMITTED, so this
     * method is normally a no-op; it keeps orphaned records out of staff queues
     * if stale data is ever present. The deletion uses the documented shift-left
     * loop and clears the vacated tail slot.</p>
     *
     * @param issueId issue ID whose assignment records are removed
     * @throws StorageException when the changed store cannot be saved
     */
    public void removeByIssue(String issueId) throws StorageException {
        boolean changed = false;
        for (int i = 0; i < recordCount; i++) {
            if (records[i].getIssueId().equals(issueId)) {
                for (int j = i; j < recordCount - 1; j++) {
                    records[j] = records[j + 1];
                }
                recordCount--;
                records[recordCount] = null;
                changed = true;
                i--;
            }
        }
        if (changed) {
            saveAll();
        }
    }

    /** @return current record count */
    public int getRecordCount() {
        return recordCount;
    }

    /**
     * Writes all assignment records back to disk.
     *
     * @throws StorageException when saving fails
     */
    public void saveAll() throws StorageException {
        String[] lines = new String[recordCount];
        for (int i = 0; i < recordCount; i++) {
            MaintenanceRecord record = records[i];
            StringBuilder line = new StringBuilder();
            appendField(line, record.getRecordId());
            appendField(line, record.getIssueId());
            appendField(line, record.getStaffId());
            appendField(line, record.getAssignedAt());
            line.append(record.isAccepted()).append('|');
            appendField(line, record.getDeclineReason());
            appendField(line, record.getProgressNote());
            appendField(line, record.getActions());
            appendField(line, record.getResolutionRemarks());
            appendField(line, record.getCompletedAt());
            line.append(FileManager.escapeField(record.getState()));
            lines[i] = line.toString();
        }
        fileManager.saveLines(FileManager.ASSIGNMENTS_FILE, lines);
    }

    /**
     * Validates that a user is an active maintenance staff member.
     *
     * @param staffId staff user ID
     * @return staff user
     * @throws ValidationException when missing, inactive or wrong role
     */
    private MaintenanceStaff requireActiveStaff(String staffId) throws ValidationException {
        User user = userManager.findByUserId(staffId);
        if (user == null || !User.ROLE_MAINTENANCE_STAFF.equals(user.getRole()) || !user.isActive()) {
            throw new ValidationException("Target must be an active maintenance staff member.",
                    "staffId");
        }
        return (MaintenanceStaff) user;
    }

    /**
     * Finds the active assignment owned by a staff member.
     *
     * @param issueId issue ID
     * @param staffId staff user ID
     * @return matching record
     * @throws ValidationException when absent
     */
    private MaintenanceRecord requireAssignedRecord(String issueId, String staffId)
            throws ValidationException {
        MaintenanceRecord record = findActiveByIssue(issueId);
        if (record == null || !record.getStaffId().equals(staffId)) {
            throw new ValidationException("No active assignment belongs to this staff member.",
                    "staffId");
        }
        return record;
    }

    /**
     * Counts active assignments for one staff member.
     *
     * @param staffId staff user ID
     * @return active assignment count
     */
    private int countActiveForStaff(String staffId) {
        int count = 0;
        for (int i = 0; i < recordCount; i++) {
            if (records[i].getStaffId().equals(staffId)
                    && (STATE_PENDING.equals(records[i].getState())
                        || STATE_ACCEPTED.equals(records[i].getState()))) {
                count++;
            }
        }
        return count;
    }

    /**
     * Checks whether a stored state is one of the documented values.
     *
     * @param state candidate state
     * @return true when recognised
     */
    private boolean isKnownState(String state) {
        return STATE_PENDING.equals(state) || STATE_ACCEPTED.equals(state)
                || STATE_DECLINED.equals(state) || STATE_UNASSIGNED.equals(state)
                || STATE_REASSIGNED.equals(state) || STATE_COMPLETED.equals(state);
    }

    /**
     * Inserts a record after duplicate-ID and capacity checks.
     *
     * @param record record to insert
     * @throws StorageException when full
     */
    private void addRecord(MaintenanceRecord record) throws StorageException {
        for (int i = 0; i < recordCount; i++) {
            if (records[i].getRecordId().equals(record.getRecordId())) {
                return;
            }
        }
        if (recordCount == RECORD_CAPACITY) {
            throw new StorageException("Assignment capacity is full.");
        }
        records[recordCount] = record;
        recordCount++;
    }

    /**
     * Generates an unused record ID.
     *
     * @return record ID
     * @throws StorageException when full
     */
    private String generateRecordId() throws StorageException {
        for (int number = 1; number <= RECORD_CAPACITY; number++) {
            String candidate = "REC" + String.format(Locale.ROOT, "%04d", number);
            boolean used = false;
            for (int i = 0; i < recordCount; i++) {
                if (candidate.equals(records[i].getRecordId())) {
                    used = true;
                    break;
                }
            }
            if (!used) {
                return candidate;
            }
        }
        throw new StorageException("Assignment capacity is full.");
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
