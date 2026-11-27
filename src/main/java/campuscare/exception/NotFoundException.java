package campuscare.exception;

/**
 * Thrown when a requested record cannot be found by ID.
 */
public class NotFoundException extends Exception {

    /** Serialization version for this exception. */
    private static final long serialVersionUID = 1L;

    /**
     * @param message safe, human-readable reason
     */
    public NotFoundException(String message) {
        super(message);
    }
}
