package campuscare.exception;

/**
 * Thrown when an object array is full or a file operation cannot complete.
 */
public class StorageException extends Exception {

    /** Serialization version for this exception. */
    private static final long serialVersionUID = 1L;

    /**
     * @param message safe, human-readable reason
     */
    public StorageException(String message) {
        super(message);
    }

    /**
     * @param message safe, human-readable reason
     * @param cause underlying I/O failure
     */
    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
