package campuscare.manager;

import campuscare.SecurityUtil;
import campuscare.exception.StorageException;
import campuscare.model.Session;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Owns the runtime {@link Session} array and its explicit counter.
 *
 * <p>Sessions are never persisted. Tokens are random hex from
 * {@link SecurityUtil}, not UUIDs, and expire after 30 minutes of inactivity.</p>
 */
public class SessionManager {

    /** Maximum number of concurrent sessions (D-05). */
    public static final int SESSION_CAPACITY = 50;

    /** Session inactivity timeout in minutes (D-09). */
    public static final int SESSION_TIMEOUT_MINUTES = 30;

    /** AI request window in minutes (D-09). */
    public static final int AI_WINDOW_MINUTES = 10;

    /** AI requests allowed per session per window (D-09). */
    public static final int AI_REQUEST_LIMIT = 10;

    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Session[] sessions = new Session[SESSION_CAPACITY];
    private int sessionCount = 0;

    /**
     * Issues a new session for an authenticated user.
     *
     * @param userId authenticated user ID
     * @param role cached role name
     * @return new session
     * @throws StorageException when the session array is full
     */
    public Session issue(String userId, String role) throws StorageException {
        for (int number = 0; number < SESSION_CAPACITY; number++) {
            String token = SecurityUtil.generateToken();
            boolean duplicate = false;
            for (int i = 0; i < sessionCount; i++) {
                if (token.equals(sessions[i].getToken())) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                Session session = new Session(token, userId, role, timestamp());
                addSession(session);
                return session;
            }
        }
        throw new StorageException("Session capacity is full.");
    }

    /**
     * Resolves a token and refreshes its last-access time.
     *
     * @param token bearer token
     * @return valid session, or null when missing or expired
     */
    public Session resolve(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        for (int i = 0; i < sessionCount; i++) {
            Session session = sessions[i];
            if (session.getToken().equals(token)) {
                if (isExpired(session)) {
                    removeSessionAt(i);
                    return null;
                }
                session.setLastAccessAt(timestamp());
                return session;
            }
        }
        return null;
    }

    /**
     * Checks that a token is valid for a required role.
     *
     * @param token bearer token
     * @param requiredRole fixed role name
     * @return true when valid and authorised
     */
    public boolean authorize(String token, String requiredRole) {
        Session session = resolve(token);
        return session != null && session.getRole().equals(requiredRole);
    }

    /**
     * Consumes one AI request from a session's rolling window.
     *
     * @param token bearer token
     * @return true when the request is allowed, false when rate-limited
     */
    public boolean consumeAiRequest(String token) {
        Session session = resolve(token);
        if (session == null) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime windowStart = parse(session.getAiWindowStart());
        if (windowStart == null || now.isAfter(windowStart.plusMinutes(AI_WINDOW_MINUTES))) {
            session.setAiWindowStart(timestamp(now));
            session.setAiRequestCount(0);
        }
        if (session.getAiRequestCount() >= AI_REQUEST_LIMIT) {
            return false;
        }
        session.setAiRequestCount(session.getAiRequestCount() + 1);
        return true;
    }

    /**
     * Revokes a session immediately.
     *
     * @param token bearer token
     */
    public void revoke(String token) {
        for (int i = 0; i < sessionCount; i++) {
            if (sessions[i].getToken().equals(token)) {
                removeSessionAt(i);
                return;
            }
        }
    }

    /** @return current session count */
    public int getSessionCount() {
        return sessionCount;
    }

    /**
     * Inserts a session after a duplicate-token loop and capacity check.
     *
     * @param session session to insert
     * @throws StorageException when full
     */
    private void addSession(Session session) throws StorageException {
        for (int i = 0; i < sessionCount; i++) {
            if (sessions[i].getToken().equals(session.getToken())) {
                return;
            }
        }
        if (sessionCount == SESSION_CAPACITY) {
            throw new StorageException("Session capacity is full.");
        }
        sessions[sessionCount] = session;
        sessionCount++;
    }

    /**
     * Removes a session and shifts the remaining elements left.
     *
     * @param index found index
     */
    private void removeSessionAt(int index) {
        for (int i = index; i < sessionCount - 1; i++) {
            sessions[i] = sessions[i + 1];
        }
        sessionCount--;
        sessions[sessionCount] = null;
    }

    /**
     * Checks whether a session has exceeded the inactivity timeout.
     *
     * @param session session to check
     * @return true when expired or timestamp is corrupt
     */
    private boolean isExpired(Session session) {
        LocalDateTime lastAccess = parse(session.getLastAccessAt());
        if (lastAccess == null) {
            return true;
        }
        return lastAccess.plusMinutes(SESSION_TIMEOUT_MINUTES).isBefore(LocalDateTime.now());
    }

    /**
     * Parses a documented timestamp.
     *
     * @param value timestamp text
     * @return parsed time, or null
     */
    private LocalDateTime parse(String value) {
        try {
            return LocalDateTime.parse(value, TIMESTAMP);
        } catch (DateTimeParseException | NullPointerException exception) {
            return null;
        }
    }

    /**
     * @return current timestamp text
     */
    private String timestamp() {
        return timestamp(LocalDateTime.now());
    }

    /**
     * @param time time to format
     * @return timestamp text
     */
    private String timestamp(LocalDateTime time) {
        return time.format(TIMESTAMP);
    }
}
