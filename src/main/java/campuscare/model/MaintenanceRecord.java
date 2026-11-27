package campuscare.model;

/**
 * One assignment of an issue to a maintenance staff member.
 */
public class MaintenanceRecord {

    private final String recordId;
    private final String issueId;
    private final String staffId;
    private final String assignedAt;
    private boolean accepted;
    private String declineReason;
    private String progressNote;
    private String actions;
    private String resolutionRemarks;
    private String completedAt;
    private String state;

    /**
     * Creates a pending assignment record.
     *
     * @param recordId unique record ID
     * @param issueId linked issue ID
     * @param staffId assigned staff ID
     * @param assignedAt assignment timestamp
     * @param state initial record state
     */
    public MaintenanceRecord(String recordId, String issueId, String staffId,
            String assignedAt, String state) {
        this.recordId = recordId;
        this.issueId = issueId;
        this.staffId = staffId;
        this.assignedAt = assignedAt;
        this.state = state;
        this.accepted = false;
        this.declineReason = "";
        this.progressNote = "";
        this.actions = "";
        this.resolutionRemarks = "";
        this.completedAt = "";
    }

    /** @return unique record ID */
    public String getRecordId() {
        return recordId;
    }

    /** @return linked issue ID */
    public String getIssueId() {
        return issueId;
    }

    /** @return assigned staff ID */
    public String getStaffId() {
        return staffId;
    }

    /** @return assignment timestamp */
    public String getAssignedAt() {
        return assignedAt;
    }

    /** @return true when the staff member accepted */
    public boolean isAccepted() {
        return accepted;
    }

    /** @param accepted new accepted flag */
    public void setAccepted(boolean accepted) {
        this.accepted = accepted;
    }

    /** @return decline reason, or empty */
    public String getDeclineReason() {
        return declineReason;
    }

    /** @param declineReason decline reason */
    public void setDeclineReason(String declineReason) {
        this.declineReason = declineReason;
    }

    /** @return latest progress note */
    public String getProgressNote() {
        return progressNote;
    }

    /** @param progressNote new progress note */
    public void setProgressNote(String progressNote) {
        this.progressNote = progressNote;
    }

    /** @return maintenance actions text */
    public String getActions() {
        return actions;
    }

    /** @param actions new actions text */
    public void setActions(String actions) {
        this.actions = actions;
    }

    /** @return resolution remarks, or empty */
    public String getResolutionRemarks() {
        return resolutionRemarks;
    }

    /** @param resolutionRemarks final remarks */
    public void setResolutionRemarks(String resolutionRemarks) {
        this.resolutionRemarks = resolutionRemarks;
    }

    /** @return completion timestamp, or empty */
    public String getCompletedAt() {
        return completedAt;
    }

    /** @param completedAt completion timestamp */
    public void setCompletedAt(String completedAt) {
        this.completedAt = completedAt;
    }

    /** @return record state */
    public String getState() {
        return state;
    }

    /** @param state new record state */
    public void setState(String state) {
        this.state = state;
    }
}
