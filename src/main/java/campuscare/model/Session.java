package campuscare.model;

/**
 * Runtime-only authenticated session. Sessions are never written to disk.
 */
public class Session {

    private final String token;
    private final String userId;
    private final String role;
    private final String createdAt;
    private String lastAccessAt;
    private int aiRequestCount;
    private String aiWindowStart;

    /**
     * Creates a new session.
     *
     * @param token random session token
     * @param userId authenticated user ID
     * @param role cached role name
     * @param createdAt issue timestamp
     */
    public Session(String token, String userId, String role, String createdAt) {
        this.token = token;
        this.userId = userId;
        this.role = role;
        this.createdAt = createdAt;
        this.lastAccessAt = createdAt;
        this.aiRequestCount = 0;
        this.aiWindowStart = createdAt;
    }

    /** @return random session token */
    public String getToken() {
        return token;
    }

    /** @return authenticated user ID */
    public String getUserId() {
        return userId;
    }

    /** @return cached role name */
    public String getRole() {
        return role;
    }

    /** @return issue timestamp */
    public String getCreatedAt() {
        return createdAt;
    }

    /** @return last valid request timestamp */
    public String getLastAccessAt() {
        return lastAccessAt;
    }

    /** @param lastAccessAt new access timestamp */
    public void setLastAccessAt(String lastAccessAt) {
        this.lastAccessAt = lastAccessAt;
    }

    /** @return AI calls in the current window */
    public int getAiRequestCount() {
        return aiRequestCount;
    }

    /** @param aiRequestCount new AI call count */
    public void setAiRequestCount(int aiRequestCount) {
        this.aiRequestCount = aiRequestCount;
    }

    /** @return AI window start timestamp */
    public String getAiWindowStart() {
        return aiWindowStart;
    }

    /** @param aiWindowStart new AI window start timestamp */
    public void setAiWindowStart(String aiWindowStart) {
        this.aiWindowStart = aiWindowStart;
    }
}
