package campuscare.model;

/**
 * Audit-trail event for an issue status or action change.
 */
public class IssueHistory {

    private final String historyId;
    private final String issueId;
    private final String actorId;
    private final String action;
    private final String fromStatus;
    private final String toStatus;
    private final String note;
    private final String timestamp;

    /**
     * Creates a history entry.
     *
     * @param historyId unique history ID
     * @param issueId linked issue ID
     * @param actorId user who caused the event
     * @param action short action code
     * @param fromStatus previous status, or empty
     * @param toStatus new status
     * @param note short description
     * @param timestamp event timestamp
     */
    public IssueHistory(String historyId, String issueId, String actorId, String action,
            String fromStatus, String toStatus, String note, String timestamp) {
        this.historyId = historyId;
        this.issueId = issueId;
        this.actorId = actorId;
        this.action = action;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.note = note;
        this.timestamp = timestamp;
    }

    /** @return unique history ID */
    public String getHistoryId() {
        return historyId;
    }

    /** @return linked issue ID */
    public String getIssueId() {
        return issueId;
    }

    /** @return acting user ID */
    public String getActorId() {
        return actorId;
    }

    /** @return action code */
    public String getAction() {
        return action;
    }

    /** @return previous status, or empty */
    public String getFromStatus() {
        return fromStatus;
    }

    /** @return new status */
    public String getToStatus() {
        return toStatus;
    }

    /** @return short note */
    public String getNote() {
        return note;
    }

    /** @return event timestamp */
    public String getTimestamp() {
        return timestamp;
    }
}
