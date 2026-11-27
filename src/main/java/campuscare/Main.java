package campuscare;

import campuscare.SecurityUtil;
import campuscare.exception.StorageException;
import campuscare.manager.AssignmentManager;
import campuscare.manager.FileManager;
import campuscare.manager.IssueManager;
import campuscare.manager.SessionManager;
import campuscare.manager.UserManager;
import campuscare.model.CampusIssue;
import campuscare.model.Session;
import campuscare.model.User;
import campuscare.service.ReportGenerator;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.GeneralSecurityException;
import java.util.Locale;
import java.util.Scanner;

/**
 * Application entry point.
 *
 * <p>By default this class starts one Java process that serves the static GUI
 * and the JSON API. The {@code --console} flag starts a small Scanner-driven
 * diagnostic menu instead; the GUI remains the primary submitted product.</p>
 */
public class Main {

    private static final String FRONTEND_DIR = "frontend";
    private static final String DEFAULT_FILE = "index.html";
    private static final String CONSOLE_FLAG = "--console";
    private static final String LOCAL_HOST = "127.0.0.1";

    private static final int HTTP_OK = 200;
    private static final int HTTP_NOT_FOUND = 404;
    private static final int HTTP_METHOD_NOT_ALLOWED = 405;
    private static final int HTTP_SERVER_ERROR = 500;

    /**
     * Starts the application in GUI-server mode or console-diagnostic mode.
     *
     * @param args command-line arguments; {@code --console} selects the menu
     */
    public static void main(String[] args) {
        AppConfig config = new AppConfig();
        System.out.println(config.getLoadNote());

        if (!prepareDirectories(config)) {
            return;
        }

        if (hasConsoleFlag(args)) {
            runConsole(config);
            return;
        }

        FileManager fileManager;
        UserManager userManager;
        IssueManager issueManager;
        AssignmentManager assignmentManager;
        SessionManager sessionManager;
        try {
            fileManager = new FileManager(config.getDataDir());
            userManager = new UserManager(fileManager);
            issueManager = new IssueManager(fileManager, userManager);
            assignmentManager = new AssignmentManager(fileManager, userManager, issueManager);
            sessionManager = new SessionManager();
            userManager.loadAll();
            issueManager.loadAll();
            assignmentManager.loadAll();
        } catch (StorageException exception) {
            System.err.println("CampusCare could not load its saved data. "
                    + "Check folder permissions.");
            return;
        }

        Path frontendRoot = Paths.get(FRONTEND_DIR).toAbsolutePath().normalize();
        try {
            AIHelper aiHelper = new AIHelper(config);
            ReportGenerator reportGenerator =
                    new ReportGenerator(fileManager, issueManager, aiHelper);
            startServer(config, frontendRoot, fileManager, userManager, issueManager,
                    assignmentManager, sessionManager, aiHelper, reportGenerator);
        } catch (IOException exception) {
            System.err.println("CampusCare could not start the HTTP server. "
                    + "Check the configured port and folder permissions.");
        }
    }

    /**
     * Creates the runtime folders if they do not exist.
     *
     * @param config loaded application configuration
     * @return true when both folders are available
     */
    private static boolean prepareDirectories(AppConfig config) {
        try {
            Files.createDirectories(Paths.get(config.getDataDir()));
            Files.createDirectories(Paths.get(ReportGenerator.REPORTS_DIR));
            return true;
        } catch (IOException exception) {
            System.err.println("CampusCare could not prepare its data folders. "
                    + "Check folder permissions.");
            return false;
        }
    }

    /**
     * Checks whether the user requested the Scanner diagnostic menu.
     *
     * @param args command-line arguments
     * @return true when {@code --console} is present
     */
    private static boolean hasConsoleFlag(String[] args) {
        for (int i = 0; i < args.length; i++) {
            if (CONSOLE_FLAG.equals(args[i])) {
                return true;
            }
        }
        return false;
    }

    /**
     * Starts the built-in HTTP server and registers both contexts.
     *
     * @param config loaded application configuration
     * @param frontendRoot absolute, normalised frontend directory
     * @param fileManager text-file helper used for audit logging
     * @param userManager loaded user store
     * @param issueManager loaded issue store
     * @param assignmentManager loaded assignment store
     * @param sessionManager runtime session store
     * @param aiHelper sole gateway to the configured AI provider
     * @param reportGenerator analytics and saved report service
     * @throws IOException when the port cannot be bound
     */
    private static void startServer(AppConfig config, Path frontendRoot, FileManager fileManager,
            UserManager userManager, IssueManager issueManager,
            AssignmentManager assignmentManager, SessionManager sessionManager,
            AIHelper aiHelper, ReportGenerator reportGenerator) throws IOException {
        HttpServer server = HttpServer.create(
                new InetSocketAddress(LOCAL_HOST, config.getServerPort()), 0);
        server.createContext("/api", new ApiRouter(fileManager, userManager, issueManager,
                assignmentManager, sessionManager, aiHelper, reportGenerator));
        server.createContext("/", new StaticFileHandler(frontendRoot));

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(0);
            try {
                userManager.saveAll();
                issueManager.saveAll();
                assignmentManager.saveAll();
            } catch (StorageException exception) {
                fileManager.log("ERROR", "Could not save data during shutdown.");
            }
            System.out.println("CampusCare stopped.");
        }, "campuscare-shutdown"));

        server.start();
        System.out.println("CampusCare is running at http://" + LOCAL_HOST + ":"
                + config.getServerPort() + "/");
    }

    /**
     * Runs the Scanner diagnostic menu with Phase P3 role actions.
     *
     * <p>The GUI remains the primary product. This menu reuses the same
     * managers and session rules as the HTTP API, but never starts a server.</p>
     *
     * @param config loaded application configuration
     */
    private static void runConsole(AppConfig config) {
        System.out.println("CampusCare console diagnostics (Scanner mode).");
        FileManager fileManager;
        UserManager userManager;
        IssueManager issueManager;
        SessionManager sessionManager = new SessionManager();
        try {
            fileManager = new FileManager(config.getDataDir());
            userManager = new UserManager(fileManager);
            issueManager = new IssueManager(fileManager, userManager);
            userManager.loadAll();
            issueManager.loadAll();
        } catch (StorageException exception) {
            System.err.println("CampusCare could not load its saved data.");
            return;
        }

        Session currentSession = null;
        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            boolean running = true;
            while (running) {
                printConsoleMenu(currentSession);
                String choice = scanner.hasNextLine() ? scanner.nextLine().trim() : "0";
                if ("1".equals(choice)) {
                    printConfiguration(config);
                } else if ("2".equals(choice)) {
                    printLaunchInstructions();
                } else if ("3".equals(choice)) {
                    currentSession = consoleLogin(scanner, userManager, sessionManager);
                } else if ("4".equals(choice)) {
                    printCurrentUser(currentSession, userManager);
                } else if ("5".equals(choice)) {
                    listMyIssues(currentSession, issueManager);
                } else if ("6".equals(choice)) {
                    currentSession = consoleLogout(currentSession, sessionManager);
                } else if ("0".equals(choice)) {
                    running = false;
                } else {
                    System.out.println("Please choose 0 to 6.");
                }
            }
        }
        System.out.println("Console diagnostics closed.");
    }

    /**
     * Prints the available diagnostic choices and the active identity.
     *
     * @param session current session, or null when signed out
     */
    private static void printConsoleMenu(Session session) {
        System.out.println();
        if (session == null) {
            System.out.println("Signed out.");
        } else {
            System.out.println("Signed in as " + session.getUserId() + " (" + session.getRole()
                    + ").");
        }
        System.out.println("1. Show configuration");
        System.out.println("2. Show launch instructions");
        System.out.println("3. Sign in");
        System.out.println("4. Show current user");
        System.out.println("5. List my issues");
        System.out.println("6. Sign out");
        System.out.println("0. Exit");
        System.out.print("Choice: ");
    }

    /**
     * Authenticates a user through the Scanner and opens a session.
     *
     * @param scanner input source
     * @param userManager loaded user store
     * @param sessionManager runtime session store
     * @return new session, or null when sign-in fails
     */
    private static Session consoleLogin(Scanner scanner, UserManager userManager,
            SessionManager sessionManager) {
        System.out.print("Email: ");
        String email = scanner.hasNextLine() ? scanner.nextLine().trim() : "";
        System.out.print("Password: ");
        String password = scanner.hasNextLine() ? scanner.nextLine() : "";
        User user = userManager.findByEmail(email);
        if (user == null || !user.isActive() || password.isEmpty()) {
            System.out.println("Email or password is incorrect.");
            return null;
        }
        try {
            if (!SecurityUtil.verifyPassword(password, user.getSalt(), user.getPasswordHash())) {
                System.out.println("Email or password is incorrect.");
                return null;
            }
            Session session = sessionManager.issue(user.getUserId(), user.getRole());
            System.out.println("Welcome, " + user.getFullName() + ". Route: "
                    + user.getDashboardRoute());
            return session;
        } catch (GeneralSecurityException exception) {
            System.out.println("Sign-in is temporarily unavailable.");
            return null;
        } catch (StorageException exception) {
            System.out.println("No more sessions are available.");
            return null;
        }
    }

    /**
     * Prints the signed-in identity without password data.
     *
     * @param session current session, or null
     * @param userManager loaded user store
     */
    private static void printCurrentUser(Session session, UserManager userManager) {
        if (session == null) {
            System.out.println("Sign in first.");
            return;
        }
        User user = userManager.findByUserId(session.getUserId());
        if (user == null) {
            System.out.println("Your account is no longer available.");
            return;
        }
        System.out.println("User ID: " + user.getUserId());
        System.out.println("Name: " + user.getFullName());
        System.out.println("Email: " + user.getEmail());
        System.out.println("Role: " + user.getRole());
        System.out.println("Permissions: " + user.getPermissions());
    }

    /**
     * Prints issues owned by the signed-in user using a plain array loop.
     *
     * @param session current session, or null
     * @param issueManager loaded issue store
     */
    private static void listMyIssues(Session session, IssueManager issueManager) {
        if (session == null) {
            System.out.println("Sign in first.");
            return;
        }
        CampusIssue[] issues = issueManager.findAll();
        int shown = 0;
        for (int i = 0; i < issues.length; i++) {
            CampusIssue issue = issues[i];
            boolean visible = User.ROLE_ADMINISTRATOR.equals(session.getRole())
                    || session.getUserId().equals(issue.getReporterId())
                    || session.getUserId().equals(issue.getAssignedStaffId());
            if (!visible) {
                continue;
            }
            shown++;
            System.out.println(issue.getIssueId() + " | " + issue.getStatus() + " | "
                    + issue.getTitle());
        }
        if (shown == 0) {
            System.out.println("No issues to display.");
        }
    }

    /**
     * Revokes the current session and returns to the signed-out state.
     *
     * @param session current session, or null
     * @param sessionManager runtime session store
     * @return null after sign-out
     */
    private static Session consoleLogout(Session session, SessionManager sessionManager) {
        if (session == null) {
            System.out.println("Already signed out.");
            return null;
        }
        sessionManager.revoke(session.getToken());
        System.out.println("Signed out.");
        return null;
    }

    /**
     * Prints non-sensitive configuration details.
     *
     * @param config loaded application configuration
     */
    private static void printConfiguration(AppConfig config) {
        System.out.println("Config load: " + config.getLoadNote());
        System.out.println("Port: " + config.getServerPort());
        System.out.println("Data directory: " + config.getDataDir());
        System.out.println("AI configured: " + (config.hasAiConfiguration() ? "yes" : "no"));
        System.out.println("The API key is never displayed.");
    }

    /** Prints the two supported launch commands. */
    private static void printLaunchInstructions() {
        System.out.println("GUI server:  java -cp build campuscare.Main");
        System.out.println("Diagnostics: java -cp build campuscare.Main --console");
    }

    /**
     * Serves static files from the frontend directory.
     *
     * <p>Paths are decoded and normalised before use. Any path that escapes
     * the frontend root is rejected without revealing filesystem details.</p>
     */
    private static final class StaticFileHandler implements HttpHandler {

        private final Path root;

        /**
         * @param root absolute, normalised frontend directory
         */
        private StaticFileHandler(Path root) {
            this.root = root;
        }

        /**
         * Handles one static-file request.
         *
         * @param exchange HTTP exchange from the built-in server
         * @throws IOException when the response cannot be written
         */
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendPlain(exchange, HTTP_METHOD_NOT_ALLOWED, "Method not allowed.");
                return;
            }

            String decodedPath;
            try {
                decodedPath = URLDecoder.decode(
                        exchange.getRequestURI().getPath(), StandardCharsets.UTF_8);
            } catch (IllegalArgumentException exception) {
                sendPlain(exchange, HTTP_NOT_FOUND, "Not found.");
                return;
            }

            if (decodedPath.contains("..") || decodedPath.contains("\\")) {
                sendPlain(exchange, HTTP_NOT_FOUND, "Not found.");
                return;
            }

            String relative = decodedPath.startsWith("/") ? decodedPath.substring(1) : decodedPath;
            if (relative.isEmpty()) {
                relative = DEFAULT_FILE;
            }

            Path resolved = root.resolve(relative).normalize();
            if (!resolved.startsWith(root) || !Files.isRegularFile(resolved)) {
                sendPlain(exchange, HTTP_NOT_FOUND, "Not found.");
                return;
            }

            try {
                byte[] bytes = Files.readAllBytes(resolved);
                sendBytes(exchange, HTTP_OK, bytes, contentTypeFor(resolved.getFileName().toString()));
            } catch (IOException exception) {
                sendPlain(exchange, HTTP_SERVER_ERROR, "Something went wrong. Please try again.");
            }
        }

        /**
         * Chooses a content type from the file extension.
         *
         * @param fileName file name to inspect
         * @return HTTP content type header value
         */
        private String contentTypeFor(String fileName) {
            int dot = fileName.lastIndexOf('.');
            if (dot < 0 || dot == fileName.length() - 1) {
                return "application/octet-stream";
            }
            String extension = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
            switch (extension) {
                case "html":
                case "htm":
                    return "text/html; charset=utf-8";
                case "css":
                    return "text/css; charset=utf-8";
                case "js":
                    return "application/javascript; charset=utf-8";
                case "json":
                    return "application/json; charset=utf-8";
                case "svg":
                    return "image/svg+xml";
                case "txt":
                    return "text/plain; charset=utf-8";
                default:
                    return "application/octet-stream";
            }
        }

        /**
         * Writes a plain-text response.
         *
         * @param exchange HTTP exchange
         * @param status HTTP status code
         * @param message safe text body
         * @throws IOException when the response cannot be written
         */
        private void sendPlain(HttpExchange exchange, int status, String message)
                throws IOException {
            byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
            sendBytes(exchange, status, bytes, "text/plain; charset=utf-8");
        }

        /**
         * Writes a byte response with a fixed content type.
         *
         * @param exchange HTTP exchange
         * @param status HTTP status code
         * @param bytes response body
         * @param contentType content type header value
         * @throws IOException when the response cannot be written
         */
        private void sendBytes(HttpExchange exchange, int status, byte[] bytes,
                String contentType) throws IOException {
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        }
    }
}
