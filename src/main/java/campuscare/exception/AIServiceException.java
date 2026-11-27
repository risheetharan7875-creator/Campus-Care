package campuscare.exception;

/**
 * Thrown when the AI service cannot be reached or cannot produce a usable reply.
 */
public class AIServiceException extends Exception {

    /** Serialization version for this exception. */
    private static final long serialVersionUID = 1L;

    /**
     * @param message safe, human-readable reason
     */
    public AIServiceException(String message) {
        super(message);
    }

    /**
     * @param message safe, human-readable reason
     * @param cause underlying failure
     */
    public AIServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
