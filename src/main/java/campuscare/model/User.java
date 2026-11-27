package campuscare.model;

/**
 * Abstract base for all authenticated users.
 *
 * <p>Subclasses add role-specific fields and override the three role behaviour
 * methods. {@link campuscare.ApiRouter} holds users through this type so calls
 * demonstrate runtime polymorphism.</p>
 */
public abstract class User {

    /** Student role name. */
    public static final String ROLE_STUDENT = "STUDENT";

    /** Maintenance staff role name. */
    public static final String ROLE_MAINTENANCE_STAFF = "MAINTENANCE_STAFF";

    /** Administrator role name. */
    public static final String ROLE_ADMINISTRATOR = "ADMINISTRATOR";

    private final String userId;
    private final String email;
    private final String role;
    private String fullName;
    private String passwordHash;
    private String salt;
    private boolean active;

    /**
     * Creates a common user identity.
     *
     * @param userId unique user ID
     * @param fullName display name
     * @param email login email
     * @param passwordHash PBKDF2 hash
     * @param salt hex salt
     * @param role one of the three fixed role names
     * @param active whether login is allowed
     */
    protected User(String userId, String fullName, String email, String passwordHash,
            String salt, String role, boolean active) {
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.salt = salt;
        this.role = role;
        this.active = active;
    }

    /** @return unique user ID */
    public String getUserId() {
        return userId;
    }

    /** @return display name */
    public String getFullName() {
        return fullName;
    }

    /** @param fullName new display name */
    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    /** @return login email */
    public String getEmail() {
        return email;
    }

    /** @return PBKDF2 hash */
    public String getPasswordHash() {
        return passwordHash;
    }

    /** @param passwordHash new PBKDF2 hash */
    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /** @return hex salt */
    public String getSalt() {
        return salt;
    }

    /** @param salt new hex salt */
    public void setSalt(String salt) {
        this.salt = salt;
    }

    /** @return fixed role name */
    public String getRole() {
        return role;
    }

    /** @return true when login is allowed */
    public boolean isActive() {
        return active;
    }

    /** @param active new active flag */
    public void setActive(boolean active) {
        this.active = active;
    }

    /** @return dashboard route for this role */
    public abstract String getDashboardRoute();

    /** @return comma-separated permission codes for this role */
    public abstract String getPermissions();

    /** @return one-sentence role description */
    public abstract String describeRole();
}
