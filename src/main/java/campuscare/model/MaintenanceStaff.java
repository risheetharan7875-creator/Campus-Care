package campuscare.model;

/**
 * Maintenance staff user who handles assigned campus work.
 */
public class MaintenanceStaff extends User {

    private String specialty;
    private int maxConcurrent;

    /**
     * Creates a maintenance staff account.
     *
     * @param userId unique user ID
     * @param fullName display name
     * @param email login email
     * @param passwordHash PBKDF2 hash
     * @param salt hex salt
     * @param active whether login is allowed
     * @param specialty maintenance specialty
     * @param maxConcurrent maximum active assignments
     */
    public MaintenanceStaff(String userId, String fullName, String email, String passwordHash,
            String salt, boolean active, String specialty, int maxConcurrent) {
        super(userId, fullName, email, passwordHash, salt, ROLE_MAINTENANCE_STAFF, active);
        this.specialty = specialty;
        this.maxConcurrent = maxConcurrent;
    }

    /** @return maintenance specialty */
    public String getSpecialty() {
        return specialty;
    }

    /** @param specialty new specialty */
    public void setSpecialty(String specialty) {
        this.specialty = specialty;
    }

    /** @return maximum active assignments */
    public int getMaxConcurrent() {
        return maxConcurrent;
    }

    /** @param maxConcurrent new maximum active assignments */
    public void setMaxConcurrent(int maxConcurrent) {
        this.maxConcurrent = maxConcurrent;
    }

    @Override
    public String getDashboardRoute() {
        return "/staff-dashboard.html";
    }

    @Override
    public String getPermissions() {
        return "ISSUE_VIEW_ASSIGNED, ISSUE_PROGRESS, ISSUE_RESOLVE";
    }

    @Override
    public String describeRole() {
        return "Handles assigned maintenance work.";
    }
}
