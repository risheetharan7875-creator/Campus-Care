package campuscare.model;

/**
 * Administrator user who oversees users, issues, reports and AI insights.
 */
public class Administrator extends User {

    private String department;
    private int clearanceLevel;

    /**
     * Creates an administrator account.
     *
     * @param userId unique user ID
     * @param fullName display name
     * @param email login email
     * @param passwordHash PBKDF2 hash
     * @param salt hex salt
     * @param active whether login is allowed
     * @param department responsible department
     * @param clearanceLevel administrative clearance level
     */
    public Administrator(String userId, String fullName, String email, String passwordHash,
            String salt, boolean active, String department, int clearanceLevel) {
        super(userId, fullName, email, passwordHash, salt, ROLE_ADMINISTRATOR, active);
        this.department = department;
        this.clearanceLevel = clearanceLevel;
    }

    /** @return responsible department */
    public String getDepartment() {
        return department;
    }

    /** @param department new department */
    public void setDepartment(String department) {
        this.department = department;
    }

    /** @return administrative clearance level */
    public int getClearanceLevel() {
        return clearanceLevel;
    }

    /** @param clearanceLevel new clearance level */
    public void setClearanceLevel(int clearanceLevel) {
        this.clearanceLevel = clearanceLevel;
    }

    @Override
    public String getDashboardRoute() {
        return "/admin-dashboard.html";
    }

    @Override
    public String getPermissions() {
        return "USER_MANAGE, ISSUE_MANAGE, REPORT_GENERATE, AI_VIEW";
    }

    @Override
    public String describeRole() {
        return "Oversees users, issues and reports.";
    }
}
