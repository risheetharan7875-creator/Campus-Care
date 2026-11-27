package campuscare.exception;

/**
 * Thrown when a request has no valid session or the user lacks permission.
 */
public class AuthorizationException extends Exception {

    /** Serialization version for this exception. */
    private static final long serialVersionUID = 1L;

    /**
     * @param message safe, human-readable reason
     */
    public AuthorizationException(String message) {
        super(message);
    }
}
