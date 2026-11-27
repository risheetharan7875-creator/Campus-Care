package campuscare;

import campuscare.exception.AIServiceException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Sole gateway to the external AI provider.
 *
 * <p>This is the only class that opens an {@link HttpURLConnection}. It reads
 * the endpoint, model and key through {@link AppConfig}, builds the request
 * body with plain {@code String} operations and extracts reply text with
 * {@code indexOf}/{@code substring}. No JSON library is used. Every failure is
 * reported as {@link AIServiceException} so callers can log a fallback and
 * keep the rest of the application running.</p>
 */
public class AIHelper {

    /** Largest reply text accepted from the provider. */
    public static final int MAX_REPLY_CHARS = 2000;

    /** Upper bound on a provider response body while reading. */
    private static final int MAX_RESPONSE_CHARS = 20000;

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String CONTENT_TYPE = "application/json; charset=UTF-8";

    private final AppConfig config;

    /**
     * Creates the gateway over locally loaded configuration.
     *
     * @param config configuration source for endpoint, model, key and timeout
     */
    public AIHelper(AppConfig config) {
        this.config = config;
    }

    /**
     * Sends one prompt to the configured provider and returns its reply text.
     *
     * @param prompt minimum necessary text prepared by the caller, never secrets
     * @return trimmed reply text from the provider
     * @throws AIServiceException when configuration, connection, status or reply is unusable
     */
    public String ask(String prompt) throws AIServiceException {
        String key = config.getApiKey();
        String endpoint = config.getAiEndpoint();
        String model = config.getAiModel();
        if (key == null || key.trim().isEmpty()) {
            throw new AIServiceException("AI service unavailable: API key missing.");
        }
        if (endpoint == null || endpoint.trim().isEmpty()
                || model == null || model.trim().isEmpty()) {
            throw new AIServiceException("AI service unavailable: endpoint not configured.");
        }
        if (prompt == null || prompt.trim().isEmpty()) {
            throw new AIServiceException("AI service unavailable: empty prompt.");
        }

        HttpURLConnection connection = null;
        try {
            URL url = new URL(endpoint.trim());
            String protocol = url.getProtocol();
            if (!"http".equals(protocol) && !"https".equals(protocol)) {
                throw new AIServiceException("AI service unavailable: unsupported endpoint.");
            }
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", CONTENT_TYPE);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", BEARER_PREFIX + key.trim());
            connection.setConnectTimeout(config.getRequestTimeoutMs());
            connection.setReadTimeout(config.getRequestTimeoutMs());
            connection.setDoOutput(true);

            byte[] payload = buildRequestBody(model.trim(), prompt)
                    .getBytes(StandardCharsets.UTF_8);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(payload);
            }

            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new AIServiceException(
                        "AI service unavailable: provider returned HTTP " + status + ".");
            }
            String body = readResponse(connection);
            if (body.isEmpty()) {
                throw new AIServiceException("AI service unavailable: empty reply.");
            }
            String text = extractReplyText(body);
            if (text.isEmpty()) {
                throw new AIServiceException("AI service unavailable: no text in reply.");
            }
            return text;
        } catch (MalformedURLException exception) {
            throw new AIServiceException("AI service unavailable: invalid endpoint.", exception);
        } catch (IOException exception) {
            throw new AIServiceException("AI service unavailable: connection failed.", exception);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * Extracts reply text from a provider body using only String operations.
     *
     * <p>Tries {@code text}, {@code content}, the {@code output} object and the
     * first {@code choices} object before treating a non-JSON body as raw text.</p>
     *
     * @param json provider response body, or raw reply text
     * @return clean reply text, or empty string when none can be extracted
     */
    public static String extractReplyText(String json) {
        if (json == null) {
            return "";
        }
        String source = json.trim();
        if (source.isEmpty()) {
            return "";
        }

        String text = quotedValueAfter(source, "text");
        if (!text.isEmpty()) {
            return clean(text);
        }
        String content = quotedValueAfter(source, "content");
        if (!content.isEmpty()) {
            return clean(content);
        }
        String output = objectAfter(source, "output");
        if (!output.isEmpty()) {
            String nested = extractReplyText(output);
            if (!nested.isEmpty()) {
                return clean(nested);
            }
        }
        String firstChoice = firstObjectInArrayAfter(source, "choices");
        if (!firstChoice.isEmpty()) {
            String nested = extractReplyText(firstChoice);
            if (!nested.isEmpty()) {
                return clean(nested);
            }
        }
        if (source.startsWith("{") || source.startsWith("[")) {
            return "";
        }
        return clean(source);
    }

    /**
     * Builds a minimal chat request body with escaped strings.
     *
     * @param model configured model name
     * @param prompt user prompt
     * @return JSON request body text
     */
    private static String buildRequestBody(String model, String prompt) {
        StringBuilder body = new StringBuilder();
        body.append("{\"model\":").append(JsonUtil.quote(model));
        body.append(",\"messages\":[{\"role\":\"user\",\"content\":");
        body.append(JsonUtil.quote(prompt));
        body.append("}]}");
        return body.toString();
    }

    /**
     * Reads a successful provider response as bounded UTF-8 text.
     *
     * @param connection connected HTTP request with a 2xx status
     * @return trimmed response body
     * @throws IOException when the stream cannot be read
     */
    private static String readResponse(HttpURLConnection connection) throws IOException {
        InputStream stream = connection.getInputStream();
        if (stream == null) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (text.length() > 0) {
                    text.append('\n');
                }
                text.append(line);
                if (text.length() > MAX_RESPONSE_CHARS) {
                    break;
                }
            }
        }
        return text.toString().trim();
    }

    /**
     * Reads a quoted string value for a flat JSON key.
     *
     * @param json JSON text
     * @param key field name
     * @return unescaped value, or empty string when absent or non-string
     */
    private static String quotedValueAfter(String json, String key) {
        int start = valueStartAfter(json, key);
        if (start < 0 || json.charAt(start) != '"') {
            return "";
        }
        StringBuilder raw = new StringBuilder();
        boolean escaped = false;
        for (int i = start + 1; i < json.length(); i++) {
            char current = json.charAt(i);
            if (escaped) {
                raw.append('\\').append(current);
                escaped = false;
            } else if (current == '\\') {
                escaped = true;
            } else if (current == '"') {
                return JsonUtil.unescape(raw.toString());
            } else {
                raw.append(current);
            }
        }
        return "";
    }

    /**
     * Reads the JSON object assigned to a flat key.
     *
     * @param json JSON text
     * @param key field name
     * @return object text including braces, or empty string
     */
    private static String objectAfter(String json, String key) {
        int start = valueStartAfter(json, key);
        if (start < 0 || json.charAt(start) != '{') {
            return "";
        }
        int end = matchingBrace(json, start);
        return end < 0 ? "" : json.substring(start, end + 1);
    }

    /**
     * Reads the first object inside the array assigned to a flat key.
     *
     * @param json JSON text
     * @param key field name
     * @return first object text including braces, or empty string
     */
    private static String firstObjectInArrayAfter(String json, String key) {
        int start = valueStartAfter(json, key);
        if (start < 0 || json.charAt(start) != '[') {
            return "";
        }
        int objectStart = json.indexOf('{', start);
        if (objectStart < 0) {
            return "";
        }
        int end = matchingBrace(json, objectStart);
        return end < 0 ? "" : json.substring(objectStart, end + 1);
    }

    /**
     * Finds the first character of a key's value.
     *
     * @param json JSON text
     * @param key field name
     * @return value start index, or -1 when missing
     */
    private static int valueStartAfter(String json, String key) {
        String marker = "\"" + key + "\"";
        int keyIndex = json.indexOf(marker);
        if (keyIndex < 0) {
            return -1;
        }
        int colon = json.indexOf(':', keyIndex + marker.length());
        if (colon < 0) {
            return -1;
        }
        int start = colon + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) {
            start++;
        }
        return start >= json.length() ? -1 : start;
    }

    /**
     * Finds the closing brace that matches an opening brace.
     *
     * @param json JSON text
     * @param open index of the opening brace
     * @return closing brace index, or -1 when unbalanced
     */
    private static int matchingBrace(String json, int open) {
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = open; i < json.length(); i++) {
            char current = json.charAt(i);
            if (escaped) {
                escaped = false;
            } else if (current == '\\' && inString) {
                escaped = true;
            } else if (current == '"') {
                inString = !inString;
            } else if (!inString && current == '{') {
                depth++;
            } else if (!inString && current == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    /**
     * Trims and bounds reply text before it is shown or logged.
     *
     * @param value raw reply text
     * @return clean bounded text
     */
    private static String clean(String value) {
        String result = value == null ? "" : value.trim();
        if (result.length() > 2 && result.charAt(0) == '"'
                && result.charAt(result.length() - 1) == '"') {
            result = JsonUtil.unescape(result.substring(1, result.length() - 1)).trim();
        }
        if (result.length() > MAX_REPLY_CHARS) {
            result = result.substring(0, MAX_REPLY_CHARS);
        }
        return result;
    }
}
