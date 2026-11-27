package campuscare.service;

import campuscare.exception.ValidationException;

/**
 * Central backend validation for fixed value sets and common field rules.
 *
 * <p>The frontend may repeat these checks for convenience, but this class is
 * the authority. Every method throws {@link ValidationException} with a safe
 * field name so the router can return a documented 400 response.</p>
 */
public final class InputValidator {

    /** Fixed issue categories. */
    public static final String[] CATEGORIES = {
        "Electrical", "Plumbing", "Facilities", "Cleanliness",
        "Infrastructure", "Internet", "Air Conditioning", "Other"
    };

    /** Fixed issue statuses. */
    public static final String[] STATUSES = {
        "SUBMITTED", "UNDER_REVIEW", "ASSIGNED", "IN_PROGRESS",
        "RESOLVED", "CLOSED", "REJECTED"
    };

    /** Fixed issue priorities. */
    public static final String[] PRIORITIES = {"LOW", "MEDIUM", "HIGH", "CRITICAL"};

    /** Fixed role names. */
    public static final String[] ROLES = {"STUDENT", "MAINTENANCE_STAFF", "ADMINISTRATOR"};

    private static final int MIN_NAME_LENGTH = 3;
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MIN_EMAIL_LENGTH = 5;
    private static final int MAX_EMAIL_LENGTH = 120;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 100;
    private static final int MIN_MATRIC_LENGTH = 4;
    private static final int MAX_MATRIC_LENGTH = 20;
    private static final int MIN_TITLE_LENGTH = 5;
    private static final int MAX_TITLE_LENGTH = 120;
    private static final int MIN_DESCRIPTION_LENGTH = 10;
    private static final int MAX_DESCRIPTION_LENGTH = 2000;
    private static final int MIN_LOCATION_LENGTH = 3;
    private static final int MAX_LOCATION_LENGTH = 120;
    private static final int MIN_REASON_LENGTH = 10;
    private static final int MAX_REASON_LENGTH = 500;
    private static final int MIN_NOTE_LENGTH = 10;
    private static final int MAX_NOTE_LENGTH = 1000;
    private static final int MIN_REMARKS_LENGTH = 10;
    private static final int MAX_REMARKS_LENGTH = 2000;
    private static final int MAX_COMMENT_LENGTH = 1000;
    private static final int ID_SUFFIX_LENGTH = 4;

    private InputValidator() {
    }

    /**
     * Checks whether a value appears in a fixed string set.
     *
     * @param values fixed set
     * @param value candidate value
     * @return true when found exactly
     */
    private static boolean contains(String[] values, String value) {
        if (value == null) {
            return false;
        }
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) {
                return true;
            }
        }
        return false;
    }

    /** @return true when the category is one of the eight fixed values */
    public static boolean isValidCategory(String value) {
        return contains(CATEGORIES, value);
    }

    /** @return true when the status is one of the seven fixed values */
    public static boolean isValidStatus(String value) {
        return contains(STATUSES, value);
    }

    /** @return true when the priority is one of the four fixed values */
    public static boolean isValidPriority(String value) {
        return contains(PRIORITIES, value);
    }

    /** @return true when the role is one of the three fixed values */
    public static boolean isValidRole(String value) {
        return contains(ROLES, value);
    }

    /**
     * Validates a status transition using the documented transition table.
     *
     * @param from current status
     * @param to requested status
     * @return true when the transition is allowed
     */
    public static boolean isValidTransition(String from, String to) {
        if (from == null || to == null || from.equals(to)) {
            return false;
        }
        if ("SUBMITTED".equals(from)) {
            return "UNDER_REVIEW".equals(to) || "REJECTED".equals(to);
        }
        if ("UNDER_REVIEW".equals(from)) {
            return "ASSIGNED".equals(to) || "REJECTED".equals(to);
        }
        if ("ASSIGNED".equals(from)) {
            return "IN_PROGRESS".equals(to) || "UNDER_REVIEW".equals(to);
        }
        if ("IN_PROGRESS".equals(from)) {
            return "RESOLVED".equals(to) || "ASSIGNED".equals(to);
        }
        if ("RESOLVED".equals(from)) {
            return "CLOSED".equals(to) || "IN_PROGRESS".equals(to);
        }
        return false;
    }

    /**
     * Validates an ID such as {@code ISS0001}.
     *
     * @param id candidate ID
     * @param prefix expected prefix
     * @return true when the ID matches prefix plus four digits
     */
    public static boolean isValidId(String id, String prefix) {
        if (id == null || prefix == null) {
            return false;
        }
        if (!id.startsWith(prefix) || id.length() != prefix.length() + ID_SUFFIX_LENGTH) {
            return false;
        }
        for (int i = prefix.length(); i < id.length(); i++) {
            if (!Character.isDigit(id.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks a required text field length after trimming.
     *
     * @param value raw value
     * @param field field name for errors
     * @param min minimum length
     * @param max maximum length
     * @return trimmed value
     * @throws ValidationException when length is outside the range
     */
    public static String requireLength(String value, String field, int min, int max)
            throws ValidationException {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.length() < min || trimmed.length() > max) {
            throw new ValidationException(
                    field + " must be " + min + " to " + max + " characters.", field);
        }
        return trimmed;
    }

    /**
     * Validates a display name.
     *
     * @param value raw name
     * @return trimmed name
     * @throws ValidationException when invalid
     */
    public static String requireName(String value) throws ValidationException {
        String name = requireLength(value, "fullName", MIN_NAME_LENGTH, MAX_NAME_LENGTH);
        for (int i = 0; i < name.length(); i++) {
            char current = name.charAt(i);
            boolean allowed = Character.isLetter(current) || Character.isWhitespace(current)
                    || current == '-' || current == '\'';
            if (!allowed) {
                throw new ValidationException(
                        "fullName contains an unsupported character.", "fullName");
            }
        }
        return name;
    }

    /**
     * Validates an email address.
     *
     * @param value raw email
     * @return trimmed email
     * @throws ValidationException when invalid
     */
    public static String requireEmail(String value) throws ValidationException {
        String email = requireLength(value, "email", MIN_EMAIL_LENGTH, MAX_EMAIL_LENGTH);
        int at = email.indexOf('@');
        int dot = email.lastIndexOf('.');
        if (at < 1 || dot <= at + 1 || dot == email.length() - 1) {
            throw new ValidationException("Enter a valid email address.", "email");
        }
        return email;
    }

    /**
     * Validates a password.
     *
     * @param value raw password
     * @return trimmed password
     * @throws ValidationException when invalid
     */
    public static String requirePassword(String value) throws ValidationException {
        String password = requireLength(
                value, "password", MIN_PASSWORD_LENGTH, MAX_PASSWORD_LENGTH);
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int i = 0; i < password.length(); i++) {
            char current = password.charAt(i);
            hasLetter = hasLetter || Character.isLetter(current);
            hasDigit = hasDigit || Character.isDigit(current);
        }
        if (!hasLetter || !hasDigit) {
            throw new ValidationException(
                    "Password must include at least one letter and one digit.", "password");
        }
        return password;
    }

    /**
     * Validates a matric number.
     *
     * @param value raw matric number
     * @return trimmed matric number
     * @throws ValidationException when invalid
     */
    public static String requireMatric(String value) throws ValidationException {
        String matric = requireLength(
                value, "matricNumber", MIN_MATRIC_LENGTH, MAX_MATRIC_LENGTH);
        for (int i = 0; i < matric.length(); i++) {
            if (!Character.isLetterOrDigit(matric.charAt(i))) {
                throw new ValidationException(
                        "matricNumber must be alphanumeric.", "matricNumber");
            }
        }
        return matric;
    }

    /**
     * Validates an issue title.
     *
     * @param value raw title
     * @return trimmed title
     * @throws ValidationException when invalid
     */
    public static String requireTitle(String value) throws ValidationException {
        return requireLength(value, "title", MIN_TITLE_LENGTH, MAX_TITLE_LENGTH);
    }

    /**
     * Validates an issue description.
     *
     * @param value raw description
     * @return trimmed description
     * @throws ValidationException when invalid
     */
    public static String requireDescription(String value) throws ValidationException {
        return requireLength(value, "description", MIN_DESCRIPTION_LENGTH, MAX_DESCRIPTION_LENGTH);
    }

    /**
     * Validates a campus location.
     *
     * @param value raw location
     * @return trimmed location
     * @throws ValidationException when invalid
     */
    public static String requireLocation(String value) throws ValidationException {
        return requireLength(value, "location", MIN_LOCATION_LENGTH, MAX_LOCATION_LENGTH);
    }

    /**
     * Validates a decline reason, progress note or action.
     *
     * @param value raw text
     * @param field field name for errors
     * @return trimmed text
     * @throws ValidationException when invalid
     */
    public static String requireMediumText(String value, String field) throws ValidationException {
        return requireLength(value, field, MIN_NOTE_LENGTH, MAX_NOTE_LENGTH);
    }

    /**
     * Validates resolution remarks.
     *
     * @param value raw remarks
     * @return trimmed remarks
     * @throws ValidationException when invalid
     */
    public static String requireRemarks(String value) throws ValidationException {
        return requireLength(value, "remarks", MIN_REMARKS_LENGTH, MAX_REMARKS_LENGTH);
    }

    /**
     * Validates a decline reason.
     *
     * @param value raw reason
     * @return trimmed reason
     * @throws ValidationException when invalid
     */
    public static String requireReason(String value) throws ValidationException {
        return requireLength(value, "reason", MIN_REASON_LENGTH, MAX_REASON_LENGTH);
    }

    /**
     * Validates a feedback comment, which may be empty.
     *
     * @param value raw comment
     * @return trimmed comment
     * @throws ValidationException when too long
     */
    public static String requireComment(String value) throws ValidationException {
        String comment = value == null ? "" : value.trim();
        if (comment.length() > MAX_COMMENT_LENGTH) {
            throw new ValidationException(
                    "feedbackComment must be at most " + MAX_COMMENT_LENGTH + " characters.",
                    "feedbackComment");
        }
        return comment;
    }

    /**
     * Validates a rating.
     *
     * @param rating candidate rating
     * @return rating value
     * @throws ValidationException when outside 1..5
     */
    public static int requireRating(int rating) throws ValidationException {
        if (rating < 1 || rating > 5) {
            throw new ValidationException("Rating must be 1 to 5.", "rating");
        }
        return rating;
    }

    /**
     * Validates a category value.
     *
     * @param value candidate category
     * @return category value
     * @throws ValidationException when not in the fixed set
     */
    public static String requireCategory(String value) throws ValidationException {
        if (!isValidCategory(value)) {
            throw new ValidationException("Choose a valid category.", "category");
        }
        return value;
    }

    /**
     * Validates a priority value.
     *
     * @param value candidate priority
     * @return priority value
     * @throws ValidationException when not in the fixed set
     */
    public static String requirePriority(String value) throws ValidationException {
        if (!isValidPriority(value)) {
            throw new ValidationException("Choose a valid priority.", "priority");
        }
        return value;
    }

    /**
     * Validates a role value.
     *
     * @param value candidate role
     * @return role value
     * @throws ValidationException when not in the fixed set
     */
    public static String requireRole(String value) throws ValidationException {
        if (!isValidRole(value)) {
            throw new ValidationException("Unknown role.", "role");
        }
        return value;
    }
}
