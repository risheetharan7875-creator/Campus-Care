package campuscare;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Loads local configuration from config.txt.
 *
 * <p>The real API key is read only from this file and never hardcoded. A missing
 * file is not fatal: safe defaults are used and AI requests will fall back.</p>
 */
public class AppConfig {

    /** Default port when config.txt does not provide one. */
    public static final int DEFAULT_PORT = 8080;

    /** Default data directory when config.txt does not provide one. */
    public static final String DEFAULT_DATA_DIR = "data";

    /** Loopback bind address; deployment may opt into a wider bind explicitly. */
    public static final String DEFAULT_BIND_HOST = "127.0.0.1";

    /** Default AI timeout in milliseconds. */
    public static final int DEFAULT_TIMEOUT_MS = 10000;

    private String apiKey = "";
    private String aiEndpoint = "";
    private String aiModel = "";
    private int serverPort = DEFAULT_PORT;
    private String bindHost = DEFAULT_BIND_HOST;
    private String dataDir = DEFAULT_DATA_DIR;
    private int requestTimeoutMs = DEFAULT_TIMEOUT_MS;
    private String loadNote = "";

    /**
     * Reads config.txt from the process working directory.
     */
    public AppConfig() {
        load();
    }

    /**
     * Parses the configuration file line by line using simple String methods.
     * Lines beginning with '#' and blank lines are ignored.
     */
    private void load() {
        Path path = Paths.get("config.txt");
        if (!Files.exists(path)) {
            loadNote = "config.txt not found; using defaults with AI fallback";
            return;
        }

        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                parseLine(line);
            }
            loadNote = "config.txt loaded";
        } catch (IOException exception) {
            loadNote = "config.txt could not be read; using defaults with AI fallback";
        }
    }

    /**
     * Parses one key=value line and stores the recognised key.
     *
     * @param line raw line from config.txt
     */
    private void parseLine(String line) {
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            return;
        }
        int equals = trimmed.indexOf('=');
        if (equals < 1) {
            return;
        }
        String key = trimmed.substring(0, equals).trim();
        String value = trimmed.substring(equals + 1).trim();

        switch (key) {
            case "apiKey":
                apiKey = value;
                break;
            case "aiEndpoint":
                aiEndpoint = value;
                break;
            case "aiModel":
                aiModel = value;
                break;
            case "serverPort":
                serverPort = parsePositiveInt(value, DEFAULT_PORT);
                break;
            case "bindHost":
                if (!value.isEmpty()) {
                    bindHost = value;
                }
                break;
            case "dataDir":
                if (!value.isEmpty()) {
                    dataDir = value;
                }
                break;
            case "requestTimeoutMs":
                requestTimeoutMs = parsePositiveInt(value, DEFAULT_TIMEOUT_MS);
                break;
            default:
                break;
        }
    }

    /**
     * Converts a configuration integer safely.
     *
     * @param value raw text
     * @param fallback value to use when text is invalid
     * @return parsed positive integer or fallback
     */
    private int parsePositiveInt(String value, int fallback) {
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 ? parsed : fallback;
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    /**
     * @return configured AI key, or blank when unavailable
     */
    public String getApiKey() {
        return apiKey;
    }

    /**
     * @return configured AI endpoint
     */
    public String getAiEndpoint() {
        return aiEndpoint;
    }

    /**
     * @return configured AI model name
     */
    public String getAiModel() {
        return aiModel;
    }

    /**
     * @return HTTP port for the built-in server
     */
    public int getServerPort() {
        return serverPort;
    }

    /**
     * @return address the built-in server binds to; loopback by default
     */
    public String getBindHost() {
        return bindHost;
    }

    /**
     * @return directory that holds text data files
     */
    public String getDataDir() {
        return dataDir;
    }

    /**
     * @return AI connection/read timeout in milliseconds
     */
    public int getRequestTimeoutMs() {
        return requestTimeoutMs;
    }

    /**
     * @return human-readable note about how configuration was loaded
     */
    public String getLoadNote() {
        return loadNote;
    }

    /**
     * @return true when AI configuration is complete enough to attempt a request
     */
    public boolean hasAiConfiguration() {
        return !apiKey.isEmpty() && !aiEndpoint.isEmpty() && !aiModel.isEmpty();
    }
}
