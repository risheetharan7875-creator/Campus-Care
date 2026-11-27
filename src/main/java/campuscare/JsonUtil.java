package campuscare;

/**
 * Small JSON helper for the HTTP API.
 *
 * <p>It builds and parses flat JSON using only String methods. It is not used
 * for AI provider JSON; {@link campuscare.service.AIHelper} owns that task.</p>
 */
public final class JsonUtil {

    private JsonUtil() {
    }

    /**
     * Escapes a value for inclusion inside a JSON string.
     *
     * @param value raw text, may be null
     * @return escaped text without surrounding quotes
     */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            switch (current) {
                case '\\':
                    result.append("\\\\");
                    break;
                case '"':
                    result.append("\\\"");
                    break;
                case '\n':
                    result.append("\\n");
                    break;
                case '\r':
                    result.append("\\r");
                    break;
                case '\t':
                    result.append("\\t");
                    break;
                default:
                    result.append(current);
                    break;
            }
        }
        return result.toString();
    }

    /**
     * Reverses JSON escaping.
     *
     * @param value escaped text
     * @return original text
     */
    public static String unescape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                switch (next) {
                    case 'n':
                        result.append('\n');
                        break;
                    case 'r':
                        result.append('\r');
                        break;
                    case 't':
                        result.append('\t');
                        break;
                    case '"':
                        result.append('"');
                        break;
                    case '\\':
                        result.append('\\');
                        break;
                    default:
                        result.append(next);
                        break;
                }
            } else {
                result.append(current);
            }
        }
        return result.toString();
    }

    /**
     * @param value raw text
     * @return quoted, escaped JSON string literal
     */
    public static String quote(String value) {
        return "\"" + escape(value) + "\"";
    }

    /**
     * Builds a string-valued JSON field.
     *
     * @param key field name
     * @param value raw value
     * @return JSON field text
     */
    public static String field(String key, String value) {
        return quote(key) + ":" + quote(value);
    }

    /**
     * Builds a JSON field whose value is already valid JSON (number/boolean/etc).
     *
     * @param key field name
     * @param rawValue raw JSON value
     * @return JSON field text
     */
    public static String rawField(String key, String rawValue) {
        return quote(key) + ":" + rawValue;
    }

    /**
     * Wraps prebuilt fields in a JSON object.
     *
     * @param fields prebuilt fields
     * @return JSON object text
     */
    public static String object(String... fields) {
        StringBuilder result = new StringBuilder("{");
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                result.append(',');
            }
            result.append(fields[i]);
        }
        return result.append('}').toString();
    }

    /**
     * Wraps prebuilt items in a JSON array.
     *
     * @param items prebuilt JSON values
     * @return JSON array text
     */
    public static String array(String... items) {
        StringBuilder result = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) {
            if (i > 0) {
                result.append(',');
            }
            result.append(items[i]);
        }
        return result.append(']').toString();
    }

    /**
     * Reads a string value from a flat JSON object.
     *
     * @param json JSON text
     * @param key field name
     * @return unescaped string, scalar text such as {@code 5} or {@code true},
     *         or empty string when absent
     */
    public static String getString(String json, String key) {
        if (json == null || json.isEmpty()) {
            return "";
        }
        String marker = "\"" + key + "\"";
        int keyIndex = json.indexOf(marker);
        if (keyIndex < 0) {
            return "";
        }
        int colon = json.indexOf(':', keyIndex + marker.length());
        if (colon < 0) {
            return "";
        }
        int start = skipWhitespace(json, colon + 1);
        if (start >= json.length()) {
            return "";
        }
        if (json.charAt(start) == '"') {
            int valueStart = start + 1;
            int valueEnd = findClosingQuote(json, valueStart);
            if (valueEnd < 0) {
                return "";
            }
            return unescape(json.substring(valueStart, valueEnd));
        }
        int end = start;
        while (end < json.length() && json.charAt(end) != ','
                && json.charAt(end) != '}' && !Character.isWhitespace(json.charAt(end))) {
            end++;
        }
        String scalar = json.substring(start, end).trim();
        return "null".equals(scalar) ? "" : scalar;
    }

    /**
     * Reads an integer value from a flat JSON object.
     *
     * @param json JSON text
     * @param key field name
     * @param fallback value used when missing or invalid
     * @return parsed integer
     */
    public static int getInt(String json, String key, int fallback) {
        String value = getString(json, key);
        if (value.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    /**
     * @param json JSON text
     * @param key field name
     * @return parsed boolean, false when absent
     */
    public static boolean getBoolean(String json, String key) {
        String value = getString(json, key);
        return "true".equalsIgnoreCase(value);
    }

    /**
     * Skips spaces after a colon.
     *
     * @param json JSON text
     * @param start index to begin scanning
     * @return first non-space index
     */
    private static int skipWhitespace(String json, int start) {
        int index = start;
        while (index < json.length() && Character.isWhitespace(json.charAt(index))) {
            index++;
        }
        return index;
    }

    /**
     * Finds the quote that closes a JSON string, ignoring escaped quotes.
     *
     * @param json JSON text
     * @param start index after the opening quote
     * @return closing quote index or -1
     */
    private static int findClosingQuote(String json, int start) {
        boolean escaped = false;
        for (int i = start; i < json.length(); i++) {
            char current = json.charAt(i);
            if (escaped) {
                escaped = false;
            } else if (current == '\\') {
                escaped = true;
            } else if (current == '"') {
                return i;
            }
        }
        return -1;
    }
}
