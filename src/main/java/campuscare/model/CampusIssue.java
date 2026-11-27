package campuscare.model;

/**
 * A campus issue report with its lifecycle fields.
 */
public class CampusIssue {

    private final String issueId;
    private final String reporterId;
    private final String createdAt;
    private String title;
    private String description;
    private String category;
    private String location;
    private String priority;
    private String status;
    private String assignedStaffId;
    private String resolutionRemarks;
    private String updatedAt;

    /**
     * Creates a new campus issue.
     *
     * @param issueId unique issue ID
     * @param reporterId reporter user ID
     * @param title issue title
     * @param description detailed description
     * @param category one of the fixed categories
     * @param location campus location
     * @param createdAt creation timestamp
     * @param priority fixed priority value
     * @param status fixed status value
     */
    public CampusIssue(String issueId, String reporterId, String title, String description,
            String category, String location, String createdAt, String priority, String status) {
        this.issueId = issueId;
        this.reporterId = reporterId;
        this.title = title;
        this.description = description;
        this.category = category;
        this.location = location;
        this.createdAt = createdAt;
        this.priority = priority;
        this.status = status;
        this.assignedStaffId = "";
        this.resolutionRemarks = "";
        this.updatedAt = createdAt;
    }

    /** @return unique issue ID */
    public String getIssueId() {
        return issueId;
    }

    /** @return reporter user ID */
    public String getReporterId() {
        return reporterId;
    }

    /** @return issue title */
    public String getTitle() {
        return title;
    }

    /** @param title new title */
    public void setTitle(String title) {
        this.title = title;
    }

    /** @return detailed description */
    public String getDescription() {
        return description;
    }

    /** @param description new description */
    public void setDescription(String description) {
        this.description = description;
    }

    /** @return fixed category */
    public String getCategory() {
        return category;
    }

    /** @param category new category */
    public void setCategory(String category) {
        this.category = category;
    }

    /** @return campus location */
    public String getLocation() {
        return location;
    }

    /** @param location new location */
    public void setLocation(String location) {
        this.location = location;
    }

    /** @return creation timestamp */
    public String getCreatedAt() {
        return createdAt;
    }

    /** @return fixed priority */
    public String getPriority() {
        return priority;
    }

    /** @param priority new priority */
    public void setPriority(String priority) {
        this.priority = priority;
    }

    /** @return fixed status */
    public String getStatus() {
        return status;
    }

    /** @param status new status */
    public void setStatus(String status) {
        this.status = status;
    }

    /** @return assigned staff ID, or empty */
    public String getAssignedStaffId() {
        return assignedStaffId;
    }

    /** @param assignedStaffId assigned staff ID, or empty */
    public void setAssignedStaffId(String assignedStaffId) {
        this.assignedStaffId = assignedStaffId;
    }

    /** @return resolution remarks, or empty */
    public String getResolutionRemarks() {
        return resolutionRemarks;
    }

    /** @param resolutionRemarks final resolution remarks */
    public void setResolutionRemarks(String resolutionRemarks) {
        this.resolutionRemarks = resolutionRemarks;
    }

    /** @return last update timestamp */
    public String getUpdatedAt() {
        return updatedAt;
    }

    /** @param updatedAt new update timestamp */
    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }
}
