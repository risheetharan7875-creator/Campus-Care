package campuscare.model;

/**
 * Student user who reports and tracks campus issues.
 */
public class Student extends User {

    private String matricNumber;
    private String residentialCollege;

    /**
     * Creates a student account.
     *
     * @param userId unique user ID
     * @param fullName display name
     * @param email login email
     * @param passwordHash PBKDF2 hash
     * @param salt hex salt
     * @param active whether login is allowed
     * @param matricNumber student matric number
     * @param residentialCollege residential college or hall
     */
    public Student(String userId, String fullName, String email, String passwordHash,
            String salt, boolean active, String matricNumber, String residentialCollege) {
        super(userId, fullName, email, passwordHash, salt, ROLE_STUDENT, active);
        this.matricNumber = matricNumber;
        this.residentialCollege = residentialCollege;
    }

    /** @return matric number */
    public String getMatricNumber() {
        return matricNumber;
    }

    /** @param matricNumber new matric number */
    public void setMatricNumber(String matricNumber) {
        this.matricNumber = matricNumber;
    }

    /** @return residential college */
    public String getResidentialCollege() {
        return residentialCollege;
    }

    /** @param residentialCollege new residential college */
    public void setResidentialCollege(String residentialCollege) {
        this.residentialCollege = residentialCollege;
    }

    @Override
    public String getDashboardRoute() {
        return "/student-dashboard.html";
    }

    @Override
    public String getPermissions() {
        return "ISSUE_SUBMIT, ISSUE_VIEW_OWN, FEEDBACK_SUBMIT";
    }

    @Override
    public String describeRole() {
        return "Reports and tracks campus issues.";
    }
}
