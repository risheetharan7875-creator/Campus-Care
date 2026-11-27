package campuscare.exception;

/**
 * Thrown when user input or a business rule fails validation.
 */
public class ValidationException extends Exception {

    /** Serialization version for this exception. */
    private static final long serialVersionUID = 1L;

    /** Name of the field that failed, or empty for a general rule. */
    private final String field;

    /**
     * @param message safe, human-readable reason
     */
    public ValidationException(String message) {
        this(message, "");
    }

    /**
     * @param message safe, human-readable reason
     * @param field name of the invalid field
     */
    public ValidationException(String message, String field) {
        super(message);
        this.field = field;
    }

    /**
     * @return invalid field name
     */
    public String getField() {
        return field;
    }
}
