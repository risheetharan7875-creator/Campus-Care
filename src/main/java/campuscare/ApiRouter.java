package campuscare;

import campuscare.exception.AIServiceException;
import campuscare.exception.AuthorizationException;
import campuscare.exception.NotFoundException;
import campuscare.exception.StorageException;
import campuscare.exception.ValidationException;
import campuscare.manager.AssignmentManager;
import campuscare.manager.FileManager;
import campuscare.manager.IssueManager;
import campuscare.manager.SessionManager;
import campuscare.manager.UserManager;
import campuscare.model.Administrator;
import campuscare.model.AIAnalysis;
import campuscare.model.CampusIssue;
import campuscare.model.Feedback;
import campuscare.model.IssueHistory;
import campuscare.model.MaintenanceRecord;
import campuscare.model.MaintenanceStaff;
import campuscare.model.Session;
import campuscare.model.Student;
import campuscare.model.User;
import campuscare.service.InputValidator;
import campuscare.service.ReportGenerator;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Locale;

/**
 * Routes /api requests, enforces authentication and formats JSON responses.
 *
 * <p>Phase P1 supplied the health endpoint. Phase P2 injected the loaded
 * managers. Phase P3 adds registration, login, logout, profile and the role
 * guard used by every later protected handler. Phase P4 adds the issue
 * lifecycle: submit, review, assign, staff actions, feedback and validated
 * status transitions. Phase P5 adds six advisory AI endpoints, stored
 * analyses, AI audit logging and a safe fallback path. Phase P6 adds
 * administrator analytics, saved reports and feedback review.</p>
 */
public class ApiRouter implements HttpHandler {

    private static final int HTTP_OK = 200;
    private static final int HTTP_CREATED = 201;
    private static final int HTTP_BAD_REQUEST = 400;
    private static final int HTTP_UNAUTHORIZED = 401;
    private static final int HTTP_FORBIDDEN = 403;
    private static final int HTTP_NOT_FOUND = 404;
    private static final int HTTP_METHOD_NOT_ALLOWED = 405;
    private static final int HTTP_CONFLICT = 409;
    private static final int HTTP_CAPACITY_FULL = 413;
    private static final int HTTP_TOO_MANY_REQUESTS = 429;
    private static final int HTTP_SERVER_ERROR = 500;
    private static final int HTTP_STORAGE_ERROR = 503;

    /** Largest accepted flat JSON request body in bytes. */
    private static final int MAX_BODY_BYTES = 8192;

    /** Largest prompt sent to the provider (D-09). */
    private static final int MAX_PROMPT_CHARS = 4000;

    /** Number of issue summaries included in an AI prompt. */
    private static final int MAX_SUMMARY_ISSUES = 20;

    private static final String FEATURE_CATEGORY = "CATEGORY";
    private static final String FEATURE_PRIORITY = "PRIORITY";
    private static final String FEATURE_SUMMARY = "SUMMARY";
    private static final String FEATURE_DUPLICATES = "DUPLICATES";
    private static final String FEATURE_INSIGHTS = "INSIGHTS";
    private static final String FEATURE_CAMPUS_SUMMARY = "CAMPUS_SUMMARY";

    private static final String FALLBACK_MESSAGE =
            "AI assistance is temporarily unavailable. You can continue without it.";

    private final FileManager fileManager;
    private final UserManager userManager;
    private final IssueManager issueManager;
    private final AssignmentManager assignmentManager;
    private final SessionManager sessionManager;
    private final AIHelper aiHelper;
    private final ReportGenerator reportGenerator;

    /**
     * Creates a router over the loaded application stores.
     *
     * @param fileManager text-file helper used for audit logging
     * @param userManager loaded user store
     * @param issueManager loaded issue, history and feedback store
     * @param assignmentManager loaded maintenance assignment store
     * @param sessionManager runtime session store
     * @param aiHelper sole gateway to the configured AI provider
     * @param reportGenerator analytics and saved report service
     */
    public ApiRouter(FileManager fileManager, UserManager userManager, IssueManager issueManager,
            AssignmentManager assignmentManager, SessionManager sessionManager, AIHelper aiHelper,
            ReportGenerator reportGenerator) {
        this.fileManager = fileManager;
        this.userManager = userManager;
        this.issueManager = issueManager;
        this.assignmentManager = assignmentManager;
        this.sessionManager = sessionManager;
        this.aiHelper = aiHelper;
        this.reportGenerator = reportGenerator;
    }

    /**
     * Handles one API exchange and converts checked failures to JSON errors.
     *
     * @param exchange HTTP exchange from the built-in server
     * @throws IOException when the response cannot be written
     */
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            route(exchange);
        } catch (ValidationException exception) {
            int status = isDuplicate(exception) ? HTTP_CONFLICT : HTTP_BAD_REQUEST;
            String code = isDuplicate(exception) ? "CONFLICT" : "VALIDATION_ERROR";
            sendError(exchange, status, code, exception.getMessage(), exception.getField());
        } catch (AuthorizationException exception) {
            sendError(exchange, HTTP_UNAUTHORIZED, "AUTH_REQUIRED", exception.getMessage(), "");
        } catch (NotFoundException exception) {
            sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", exception.getMessage(), "");
        } catch (StorageException exception) {
            boolean full = exception.getMessage() != null
                    && exception.getMessage().toLowerCase(Locale.ROOT).contains("capacity");
            if (full) {
                sendError(exchange, HTTP_CAPACITY_FULL, "CAPACITY_FULL",
                        "The store is full. Please contact an administrator.", "");
            } else {
                sendError(exchange, HTTP_STORAGE_ERROR, "STORAGE_ERROR",
                        "Data could not be saved. Please try again.", "");
            }
        } catch (RuntimeException exception) {
            fileManager.log("ERROR", "Unhandled API failure: " + exception.getClass().getSimpleName());
            sendError(exchange, HTTP_SERVER_ERROR, "INTERNAL_ERROR",
                    "Something went wrong. Please try again.", "");
        }
    }

    /**
     * Dispatches one request to the matching handler.
     *
     * @param exchange HTTP exchange
     * @throws IOException when the response cannot be written
     * @throws ValidationException when input is invalid
     * @throws AuthorizationException when authentication is missing or expired
     * @throws NotFoundException when a referenced entity is missing
     * @throws StorageException when persistence fails
     */
    private void route(HttpExchange exchange) throws IOException, ValidationException,
            AuthorizationException, NotFoundException, StorageException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        if ("/api/health".equals(path)) {
            if (!requireMethod(exchange, method, "GET")) {
                return;
            }
            sendJson(exchange, HTTP_OK, JsonUtil.object(
                    JsonUtil.field("status", "OK"),
                    JsonUtil.field("project", "CampusCare")));
            return;
        }

        if (path.startsWith("/api/auth/")) {
            handleAuth(exchange, method, path);
            return;
        }

        if ("/api/profile".equals(path)) {
            handleProfile(exchange, method);
            return;
        }

        if (path.startsWith("/api/admin/")) {
            handleAdmin(exchange, method, path);
            return;
        }

        if (path.startsWith("/api/staff/")) {
            handleStaff(exchange, method, path);
            return;
        }

        if (path.startsWith("/api/ai/")) {
            handleAi(exchange, method, path);
            return;
        }

        if ("/api/issues".equals(path)) {
            handleSubmit(exchange, method);
            return;
        }

        if ("/api/issues/mine".equals(path)) {
            handleOwnIssues(exchange, method);
            return;
        }

        if (path.startsWith("/api/issues/")) {
            handleIssuePath(exchange, method, path);
            return;
        }

        sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
    }

    /**
     * Routes authentication requests.
     *
     * @param exchange HTTP exchange
     * @param method HTTP method
     * @param path request path
     * @throws IOException when the response cannot be written
     * @throws ValidationException when input is invalid
     * @throws AuthorizationException when a protected action lacks a session
     * @throws NotFoundException when the linked user record is missing
     * @throws StorageException when persistence fails
     */
    private void handleAuth(HttpExchange exchange, String method, String path)
            throws IOException, ValidationException, AuthorizationException, NotFoundException,
            StorageException {
        if ("/api/auth/register".equals(path)) {
            if (requireMethod(exchange, method, "POST")) {
                register(exchange);
            }
            return;
        }
        if ("/api/auth/login".equals(path)) {
            if (requireMethod(exchange, method, "POST")) {
                login(exchange);
            }
            return;
        }
        if ("/api/auth/logout".equals(path)) {
            if (requireMethod(exchange, method, "POST")) {
                logout(exchange);
            }
            return;
        }
        if ("/api/auth/me".equals(path)) {
            if (requireMethod(exchange, method, "GET")) {
                currentUser(exchange);
            }
            return;
        }
        sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
    }

    /**
     * Registers a student. The role is always forced to STUDENT in the backend.
     *
     * @param exchange HTTP exchange with a flat JSON body
     * @throws IOException when the response cannot be written
     * @throws ValidationException when a field is invalid or duplicated
     * @throws StorageException when hashing or saving fails
     */
    private void register(HttpExchange exchange) throws IOException, ValidationException,
            StorageException {
        String body = readBody(exchange);
        String password = JsonUtil.getString(body, "password");
        String confirmation = JsonUtil.getString(body, "confirmPassword");
        if (!password.equals(confirmation)) {
            throw new ValidationException("Passwords do not match.", "confirmPassword");
        }

        Student student = userManager.addStudent(
                JsonUtil.getString(body, "fullName"),
                JsonUtil.getString(body, "email"),
                password,
                JsonUtil.getString(body, "matricNumber"),
                JsonUtil.getString(body, "residentialCollege"));

        sendJson(exchange, HTTP_CREATED, JsonUtil.object(
                JsonUtil.rawField("ok", "true"),
                JsonUtil.field("userId", student.getUserId()),
                JsonUtil.field("role", student.getRole()),
                JsonUtil.field("dashboardRoute", student.getDashboardRoute()),
                JsonUtil.field("message", "Registration successful.")));
    }

    /**
     * Authenticates a user and issues a random session token.
     *
     * @param exchange HTTP exchange with email and password
     * @throws IOException when the response cannot be written
     * @throws ValidationException when input is invalid
     * @throws AuthorizationException when credentials are wrong
     * @throws StorageException when the session store is full
     */
    private void login(HttpExchange exchange) throws IOException, ValidationException,
            AuthorizationException, StorageException {
        String body = readBody(exchange);
        String email = JsonUtil.getString(body, "email");
        String password = JsonUtil.getString(body, "password").trim();
        if (email.isEmpty() || password.isEmpty()) {
            throw new ValidationException("Email and password are required.", "email");
        }

        User user = userManager.findByEmail(email);
        if (user == null || !user.isActive() || !verify(password, user)) {
            throw new AuthorizationException("Email or password is incorrect.");
        }

        Session session = sessionManager.issue(user.getUserId(), user.getRole());
        sendJson(exchange, HTTP_OK, JsonUtil.object(
                JsonUtil.field("token", session.getToken()),
                JsonUtil.field("userId", user.getUserId()),
                JsonUtil.field("role", user.getRole()),
                JsonUtil.field("name", user.getFullName()),
                JsonUtil.field("dashboardRoute", user.getDashboardRoute())));
    }

    /**
     * Revokes the current session.
     *
     * @param exchange HTTP exchange with a bearer token
     * @throws IOException when the response cannot be written
     * @throws AuthorizationException when no valid session is present
     */
    private void logout(HttpExchange exchange) throws IOException, AuthorizationException {
        Session session = requireSession(exchange);
        sessionManager.revoke(session.getToken());
        sendJson(exchange, HTTP_OK, JsonUtil.object(JsonUtil.rawField("ok", "true")));
    }

    /**
     * Returns the current user's identity.
     *
     * @param exchange HTTP exchange with a bearer token
     * @throws IOException when the response cannot be written
     * @throws AuthorizationException when no valid session is present
     * @throws NotFoundException when the user record was removed
     */
    private void currentUser(HttpExchange exchange) throws IOException, AuthorizationException,
            NotFoundException {
        Session session = requireSession(exchange);
        User user = requireUser(session.getUserId());
        sendJson(exchange, HTTP_OK, userJson(user));
    }

    /**
     * Reads or updates the current user's editable profile fields.
     *
     * @param exchange HTTP exchange with a bearer token
     * @param method HTTP method
     * @throws IOException when the response cannot be written
     * @throws ValidationException when an editable field is invalid
     * @throws AuthorizationException when no valid session is present
     * @throws NotFoundException when the user record was removed
     * @throws StorageException when saving fails
     */
    private void handleProfile(HttpExchange exchange, String method) throws IOException,
            ValidationException, AuthorizationException, NotFoundException, StorageException {
        Session session = requireSession(exchange);
        User user = requireUser(session.getUserId());
        if ("GET".equals(method)) {
            sendJson(exchange, HTTP_OK, userJson(user));
            return;
        }
        if (!"PUT".equals(method)) {
            sendError(exchange, HTTP_METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                    "Method not allowed.", "");
            return;
        }

        String body = readBody(exchange);
        String name = JsonUtil.getString(body, "fullName");
        if (!name.isEmpty()) {
            user.setFullName(InputValidator.requireName(name));
        }
        if (user instanceof Student) {
            Student student = (Student) user;
            String college = JsonUtil.getString(body, "residentialCollege");
            if (!college.isEmpty()) {
                student.setResidentialCollege(
                        InputValidator.requireLength(college, "residentialCollege", 1, 100));
            }
        } else if (user instanceof MaintenanceStaff) {
            MaintenanceStaff staff = (MaintenanceStaff) user;
            String specialty = JsonUtil.getString(body, "specialty");
            if (!specialty.isEmpty()) {
                staff.setSpecialty(InputValidator.requireLength(specialty, "specialty", 2, 100));
            }
        } else if (user instanceof Administrator) {
            Administrator admin = (Administrator) user;
            String department = JsonUtil.getString(body, "department");
            if (!department.isEmpty()) {
                admin.setDepartment(InputValidator.requireLength(department, "department", 2, 100));
            }
        }
        userManager.saveAll();
        sendJson(exchange, HTTP_OK, userJson(user));
    }

    /**
     * Dispatches administrator requests after the shared role guard.
     *
     * @param exchange HTTP exchange with a bearer token
     * @param method HTTP method
     * @param path request path
     * @throws IOException when the response cannot be written
     * @throws ValidationException when input is invalid
     * @throws AuthorizationException when no valid session is present
     * @throws NotFoundException when the linked user is missing
     * @throws StorageException when saving fails
     */
    private void handleAdmin(HttpExchange exchange, String method, String path)
            throws IOException, ValidationException, AuthorizationException, NotFoundException,
            StorageException {
        Session session = requireSession(exchange);
        requireUser(session.getUserId());
        if (!User.ROLE_ADMINISTRATOR.equals(session.getRole())) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "Administrator access is required.", "");
            return;
        }
        if ("/api/admin/ai/history".equals(path)) {
            handleAdminAiHistory(exchange, method);
            return;
        }
        if ("/api/admin/analytics".equals(path)) {
            handleAdminAnalytics(exchange, method);
            return;
        }
        if ("/api/admin/reports".equals(path) || path.startsWith("/api/admin/reports/")) {
            handleAdminReports(exchange, method, path, session);
            return;
        }
        if ("/api/admin/feedback".equals(path)) {
            handleAdminFeedback(exchange, method);
            return;
        }
        if ("/api/admin/administrators".equals(path)) {
            handleAdminCreateAdministrator(exchange, method);
            return;
        }
        if ("/api/admin/users".equals(path)) {
            handleAdminUsers(exchange, method);
            return;
        }
        if (path.startsWith("/api/admin/users/")) {
            handleAdminUserStatus(exchange, method, path, session);
            return;
        }
        if (path.startsWith("/api/admin/issues")) {
            handleAdminIssues(exchange, method, path, session);
            return;
        }
        sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
    }

    /**
     * Lists users or creates a maintenance staff account. A client-supplied
     * {@code role} field is deliberately ignored so escalation is impossible.
     *
     * @param exchange HTTP exchange with a bearer token
     * @param method HTTP method
     * @throws IOException when the response cannot be written
     * @throws ValidationException when a field is invalid or duplicated
     * @throws StorageException when hashing or saving fails
     */
    private void handleAdminUsers(HttpExchange exchange, String method) throws IOException,
            ValidationException, StorageException {
        if ("GET".equals(method)) {
            User[] all = userManager.getAll();
            String[] items = new String[userManager.getUserCount()];
            for (int i = 0; i < items.length; i++) {
                User user = all[i];
                items[i] = userSummaryJson(user);
            }
            sendJson(exchange, HTTP_OK, JsonUtil.array(items));
            return;
        }
        if (!requireMethod(exchange, method, "POST")) {
            return;
        }

        String body = readBody(exchange);
        MaintenanceStaff staff = userManager.addMaintenanceStaff(
                JsonUtil.getString(body, "fullName"),
                JsonUtil.getString(body, "email"),
                JsonUtil.getString(body, "password"),
                JsonUtil.getString(body, "specialty"),
                JsonUtil.getInt(body, "maxConcurrent", 2));
        sendJson(exchange, HTTP_CREATED, JsonUtil.object(
                JsonUtil.rawField("ok", "true"),
                JsonUtil.field("userId", staff.getUserId()),
                JsonUtil.field("role", staff.getRole()),
                JsonUtil.field("dashboardRoute", staff.getDashboardRoute()),
                JsonUtil.field("message", "Maintenance staff account created.")));
    }

    /**
     * Creates another administrator from an authenticated administrator session.
     *
     * @param exchange HTTP exchange with a bearer token and flat JSON body
     * @param method HTTP method
     * @throws IOException when the response cannot be written
     * @throws ValidationException when a field is invalid or duplicated
     * @throws StorageException when hashing or saving fails
     */
    private void handleAdminCreateAdministrator(HttpExchange exchange, String method)
            throws IOException, ValidationException, StorageException {
        if (!requireMethod(exchange, method, "POST")) {
            return;
        }
        String body = readBody(exchange);
        String password = JsonUtil.getString(body, "password");
        String confirmation = JsonUtil.getString(body, "confirmPassword");
        if (!password.equals(confirmation)) {
            throw new ValidationException("Passwords do not match.", "confirmPassword");
        }

        Administrator admin = userManager.addAdministrator(
                JsonUtil.getString(body, "fullName"),
                JsonUtil.getString(body, "email"),
                password,
                JsonUtil.getString(body, "department"),
                JsonUtil.getInt(body, "clearanceLevel", 1));
        sendJson(exchange, HTTP_CREATED, JsonUtil.object(
                JsonUtil.rawField("ok", "true"),
                JsonUtil.field("userId", admin.getUserId()),
                JsonUtil.field("role", admin.getRole()),
                JsonUtil.field("dashboardRoute", admin.getDashboardRoute()),
                JsonUtil.field("message", "Administrator account created.")));
    }

    /**
     * Activates or deactivates a user, protecting self-edit and the last admin.
     *
     * @param exchange HTTP exchange with a bearer token
     * @param method HTTP method
     * @param path request path
     * @param session authenticated administrator session
     * @throws IOException when the response cannot be written
     * @throws ValidationException when the target or flag is invalid
     * @throws StorageException when saving fails
     */
    private void handleAdminUserStatus(HttpExchange exchange, String method, String path,
            Session session) throws IOException, ValidationException, StorageException {
        if (!requireMethod(exchange, method, "PUT")) {
            return;
        }
        String remainder = path.substring("/api/admin/users/".length());
        if (!remainder.endsWith("/status")) {
            sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
            return;
        }
        String targetId = remainder.substring(0, remainder.length() - "/status".length());
        if (targetId.isEmpty() || targetId.contains("/")) {
            sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
            return;
        }
        User target = userManager.findByUserId(targetId);
        if (target == null) {
            throw new ValidationException("User not found.", "userId");
        }
        if (targetId.equals(session.getUserId())) {
            throw new ValidationException("You cannot change your own account status.", "userId");
        }

        String raw = JsonUtil.getString(readBody(exchange), "active");
        if (!"true".equalsIgnoreCase(raw) && !"false".equalsIgnoreCase(raw)) {
            throw new ValidationException("The active flag must be true or false.", "active");
        }
        boolean active = Boolean.parseBoolean(raw);
        if (!active && User.ROLE_ADMINISTRATOR.equals(target.getRole())
                && countActiveAdmins() <= 1) {
            throw new ValidationException("The last administrator cannot be deactivated.",
                    "userId");
        }
        userManager.setActive(targetId, active);
        sendJson(exchange, HTTP_OK, JsonUtil.object(
                JsonUtil.field("userId", target.getUserId()),
                JsonUtil.field("fullName", target.getFullName()),
                JsonUtil.field("role", target.getRole()),
                JsonUtil.rawField("active", String.valueOf(active)),
                JsonUtil.field("message", "Account status updated.")));
    }

    /**
     * Counts active administrator accounts using a plain loop.
     *
     * @return number of active administrators
     */
    private int countActiveAdmins() {
        User[] all = userManager.getAll();
        int count = 0;
        for (int i = 0; i < all.length; i++) {
            if (User.ROLE_ADMINISTRATOR.equals(all[i].getRole()) && all[i].isActive()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Reviews, filters and mutates issues as an administrator.
     *
     * @param exchange HTTP exchange with a bearer token
     * @param method HTTP method
     * @param path request path
     * @param session authenticated administrator session
     * @throws IOException when the response cannot be written
     * @throws ValidationException when input or filter is invalid
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    private void handleAdminIssues(HttpExchange exchange, String method, String path,
            Session session) throws IOException, ValidationException, NotFoundException,
            StorageException {
        if ("/api/admin/issues".equals(path)) {
            if (!requireMethod(exchange, method, "GET")) {
                return;
            }
            String query = exchange.getRequestURI().getRawQuery();
            String category = queryParam(query, "category");
            String status = queryParam(query, "status");
            String priority = queryParam(query, "priority");
            String keyword = queryParam(query, "keyword");
            if (!category.isEmpty() && !InputValidator.isValidCategory(category)) {
                throw new ValidationException("Unknown category filter.", "category");
            }
            if (!status.isEmpty() && !InputValidator.isValidStatus(status)) {
                throw new ValidationException("Unknown status filter.", "status");
            }
            if (!priority.isEmpty() && !InputValidator.isValidPriority(priority)) {
                throw new ValidationException("Unknown priority filter.", "priority");
            }
            if (!keyword.isEmpty()) {
                InputValidator.requireLength(keyword, "keyword", 1, 120);
            }

            CampusIssue[] all = issueManager.findAll();
            String[] items = new String[all.length];
            int count = 0;
            for (int i = 0; i < all.length; i++) {
                CampusIssue issue = all[i];
                if (!category.isEmpty() && !category.equals(issue.getCategory())) {
                    continue;
                }
                if (!status.isEmpty() && !status.equals(issue.getStatus())) {
                    continue;
                }
                if (!priority.isEmpty() && !priority.equals(issue.getPriority())) {
                    continue;
                }
                if (!keyword.isEmpty() && !issue.getTitle().toLowerCase(Locale.ROOT)
                        .contains(keyword.toLowerCase(Locale.ROOT))) {
                    continue;
                }
                items[count] = issueJson(issue);
                count++;
            }
            String[] result = new String[count];
            System.arraycopy(items, 0, result, 0, count);
            sendJson(exchange, HTTP_OK, JsonUtil.array(result));
            return;
        }

        if (!path.startsWith("/api/admin/issues/")) {
            sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
            return;
        }
        String remainder = path.substring("/api/admin/issues/".length());
        String suffix = actionSuffix(remainder);
        String issueId = remainder.substring(0, remainder.length() - suffix.length());
        if (issueId.isEmpty() || issueId.contains("/")) {
            sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
            return;
        }
        CampusIssue issue = issueManager.findById(issueId);
        if (issue == null) {
            throw new NotFoundException("Issue not found.");
        }

        if (suffix.isEmpty() && "GET".equals(method)) {
            sendJson(exchange, HTTP_OK, issueJson(issue));
            return;
        }
        if ("/priority".equals(suffix)) {
            if (!requireMethod(exchange, method, "PUT")) {
                return;
            }
            String priority = JsonUtil.getString(readBody(exchange), "priority");
            issueManager.setPriority(issueId, priority, session.getUserId());
            CampusIssue updated = issueManager.findById(issueId);
            sendJson(exchange, HTTP_OK, JsonUtil.object(
                    JsonUtil.field("issueId", issueId),
                    JsonUtil.field("priority", updated.getPriority()),
                    JsonUtil.field("message", "Priority updated.")));
            return;
        }
        if ("/assign".equals(suffix)) {
            if (!requireMethod(exchange, method, "POST")) {
                return;
            }
            String staffId = JsonUtil.getString(readBody(exchange), "staffId");
            MaintenanceRecord record = assignmentManager.assign(issueId, staffId,
                    session.getUserId());
            CampusIssue updated = issueManager.findById(issueId);
            sendJson(exchange, HTTP_CREATED, JsonUtil.object(
                    JsonUtil.rawField("ok", "true"),
                    JsonUtil.field("issueId", issueId),
                    JsonUtil.field("recordId", record.getRecordId()),
                    JsonUtil.field("assignedStaffId", updated.getAssignedStaffId()),
                    JsonUtil.field("status", updated.getStatus()),
                    JsonUtil.field("message", "Issue assigned.")));
            return;
        }
        if ("/status".equals(suffix)) {
            if (!requireMethod(exchange, method, "PUT")) {
                return;
            }
            String body = readBody(exchange);
            String note = JsonUtil.getString(body, "note");
            if (note.isEmpty()) {
                note = "Administrator status update";
            }
            if (note.length() > 500) {
                throw new ValidationException("Note is too long.", "note");
            }
            String status = JsonUtil.getString(body, "status");
            issueManager.transition(issueId, status, session.getUserId(), note);
            assignmentManager.syncStatusTransition(issueId, status);
            CampusIssue updated = issueManager.findById(issueId);
            sendJson(exchange, HTTP_OK, JsonUtil.object(
                    JsonUtil.field("issueId", issueId),
                    JsonUtil.field("status", updated.getStatus()),
                    JsonUtil.field("message", "Status updated.")));
            return;
        }
        sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
    }

    /**
     * Builds a user summary without password data.
     *
     * @param user user to describe
     * @return JSON object text
     */
    private String userSummaryJson(User user) {
        return JsonUtil.object(
                JsonUtil.field("userId", user.getUserId()),
                JsonUtil.field("fullName", user.getFullName()),
                JsonUtil.field("email", user.getEmail()),
                JsonUtil.field("role", user.getRole()),
                JsonUtil.rawField("active", String.valueOf(user.isActive())),
                JsonUtil.field("dashboardRoute", user.getDashboardRoute()));
    }

    /**
     * Reads one named query parameter and decodes UTF-8 escape sequences.
     *
     * @param query raw query string, or null
     * @param name parameter name
     * @return decoded value, or empty string when absent
     * @throws ValidationException when the encoded value cannot be decoded safely
     */
    private static String queryParam(String query, String name) throws ValidationException {
        if (query == null || query.isEmpty()) {
            return "";
        }
        String[] pairs = query.split("&");
        for (int i = 0; i < pairs.length; i++) {
            int equals = pairs[i].indexOf('=');
            if (equals > 0 && name.equals(pairs[i].substring(0, equals))) {
                try {
                    return URLDecoder.decode(pairs[i].substring(equals + 1),
                            StandardCharsets.UTF_8);
                } catch (IllegalArgumentException exception) {
                    throw new ValidationException("Malformed query parameter.", name);
                }
            }
        }
        return "";
    }

    /**
     * Finds a recognised action suffix on an issue sub-path.
     *
     * @param remainder path after the issue collection prefix
     * @return matching suffix, or empty string for a plain issue path
     */
    private static String actionSuffix(String remainder) {
        String[] suffixes = {"/history", "/feedback", "/accept", "/decline", "/progress",
            "/actions", "/resolve", "/priority", "/assign", "/status"};
        for (int i = 0; i < suffixes.length; i++) {
            if (remainder.endsWith(suffixes[i])) {
                return suffixes[i];
            }
        }
        return "";
    }

    /**
     * Submits a new issue for the signed-in student.
     *
     * @param exchange HTTP exchange with a flat JSON body
     * @param method HTTP method
     * @throws IOException when the response cannot be written
     * @throws ValidationException when a field is invalid
     * @throws AuthorizationException when no valid session is present
     * @throws NotFoundException when the linked user is missing
     * @throws StorageException when saving fails
     */
    private void handleSubmit(HttpExchange exchange, String method) throws IOException,
            ValidationException, AuthorizationException, NotFoundException, StorageException {
        if (!requireMethod(exchange, method, "POST")) {
            return;
        }
        Session session = requireSession(exchange);
        requireUser(session.getUserId());
        if (!User.ROLE_STUDENT.equals(session.getRole())) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "Only students can submit issues.", "");
            return;
        }

        String body = readBody(exchange);
        CampusIssue issue = issueManager.submitIssue(session.getUserId(),
                JsonUtil.getString(body, "title"),
                JsonUtil.getString(body, "description"),
                JsonUtil.getString(body, "category"),
                JsonUtil.getString(body, "location"));
        sendJson(exchange, HTTP_CREATED, JsonUtil.object(
                JsonUtil.field("issueId", issue.getIssueId()),
                JsonUtil.field("status", issue.getStatus()),
                JsonUtil.field("priority", issue.getPriority()),
                JsonUtil.field("createdAt", issue.getCreatedAt()),
                JsonUtil.field("message", "Issue submitted successfully.")));
    }

    /**
     * Lists the signed-in student's own issues.
     *
     * @param exchange HTTP exchange with a bearer token
     * @param method HTTP method
     * @throws IOException when the response cannot be written
     * @throws ValidationException when a filter value is invalid
     * @throws AuthorizationException when no valid session is present
     * @throws NotFoundException when the user record was removed
     */
    private void handleOwnIssues(HttpExchange exchange, String method) throws IOException,
            ValidationException, AuthorizationException, NotFoundException {
        if (!requireMethod(exchange, method, "GET")) {
            return;
        }
        Session session = requireSession(exchange);
        requireUser(session.getUserId());
        if (!User.ROLE_STUDENT.equals(session.getRole())) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "This list is available to students only.", "");
            return;
        }

        String query = exchange.getRequestURI().getRawQuery();
        String category = queryParam(query, "category");
        String status = queryParam(query, "status");
        String keyword = queryParam(query, "keyword");
        if (!category.isEmpty() && !InputValidator.isValidCategory(category)) {
            throw new ValidationException("Unknown category filter.", "category");
        }
        if (!status.isEmpty() && !InputValidator.isValidStatus(status)) {
            throw new ValidationException("Unknown status filter.", "status");
        }
        if (!keyword.isEmpty()) {
            InputValidator.requireLength(keyword, "keyword", 1, 120);
        }

        CampusIssue[] owned = issueManager.findByReporter(session.getUserId());
        String[] items = new String[owned.length];
        int count = 0;
        for (int i = 0; i < owned.length; i++) {
            CampusIssue issue = owned[i];
            if (!category.isEmpty() && !category.equals(issue.getCategory())) {
                continue;
            }
            if (!status.isEmpty() && !status.equals(issue.getStatus())) {
                continue;
            }
            if (!keyword.isEmpty() && !issue.getTitle().toLowerCase(Locale.ROOT)
                    .contains(keyword.toLowerCase(Locale.ROOT))) {
                continue;
            }
            items[count] = issueJson(issue);
            count++;
        }
        String[] result = new String[count];
        System.arraycopy(items, 0, result, 0, count);
        sendJson(exchange, HTTP_OK, JsonUtil.array(result));
    }

    /**
     * Dispatches the six advisory AI generation endpoints.
     *
     * <p>Every call is rate-limited per session, uses a bounded prompt,
     * stores the reply as an {@link AIAnalysis} and appends one audit log line.
     * Provider failures are caught here so the rest of the API keeps working.</p>
     *
     * @param exchange HTTP exchange with a bearer token and flat JSON body
     * @param method HTTP method
     * @param path request path
     * @throws IOException when the response cannot be written
     * @throws ValidationException when a field or prompt size is invalid
     * @throws AuthorizationException when no valid session is present
     * @throws NotFoundException when a referenced issue is missing
     * @throws StorageException when logging or saving fails
     */
    private void handleAi(HttpExchange exchange, String method, String path) throws IOException,
            ValidationException, AuthorizationException, NotFoundException, StorageException {
        Session session = requireSession(exchange);
        requireUser(session.getUserId());

        String feature;
        String[] allowedRoles;
        if ("/api/ai/category".equals(path)) {
            feature = FEATURE_CATEGORY;
            allowedRoles = new String[] {User.ROLE_STUDENT, User.ROLE_ADMINISTRATOR};
        } else if ("/api/ai/priority".equals(path)) {
            feature = FEATURE_PRIORITY;
            allowedRoles = new String[] {User.ROLE_ADMINISTRATOR};
        } else if ("/api/ai/summary".equals(path)) {
            feature = FEATURE_SUMMARY;
            allowedRoles = new String[] {User.ROLE_STUDENT, User.ROLE_MAINTENANCE_STAFF,
                User.ROLE_ADMINISTRATOR};
        } else if ("/api/ai/duplicates".equals(path)) {
            feature = FEATURE_DUPLICATES;
            allowedRoles = new String[] {User.ROLE_ADMINISTRATOR};
        } else if ("/api/ai/insights".equals(path)) {
            feature = FEATURE_INSIGHTS;
            allowedRoles = new String[] {User.ROLE_ADMINISTRATOR};
        } else if ("/api/ai/campus-summary".equals(path)) {
            feature = FEATURE_CAMPUS_SUMMARY;
            allowedRoles = new String[] {User.ROLE_ADMINISTRATOR};
        } else {
            sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
            return;
        }

        if (!requireMethod(exchange, method, "POST")) {
            return;
        }
        boolean roleAllowed = false;
        for (int i = 0; i < allowedRoles.length; i++) {
            if (allowedRoles[i].equals(session.getRole())) {
                roleAllowed = true;
                break;
            }
        }
        if (!roleAllowed) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "Your role cannot use this AI feature.", "");
            return;
        }
        String body = readBody(exchange);
        String prompt = buildPrompt(feature, body);
        if (prompt.length() > MAX_PROMPT_CHARS) {
            throw new ValidationException("Prompt is too long.", "prompt");
        }
        String issueId = limitText(JsonUtil.getString(body, "issueId"), 20);
        if (!canUseIssueForAi(session, issueId)) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "You cannot use this issue for AI analysis.", "");
            return;
        }

        if (!sessionManager.consumeAiRequest(bearerToken(exchange))) {
            sendError(exchange, HTTP_TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "Too many AI requests. Please try again later.", "");
            return;
        }

        try {
            String reply = aiHelper.ask(prompt);
            String analysisId = storeSuccessfulAnalysis(session, issueId, feature, prompt, reply);
            sendJson(exchange, HTTP_OK, JsonUtil.object(
                    JsonUtil.rawField("aiAvailable", "true"),
                    JsonUtil.field("reply", reply),
                    JsonUtil.rawField("advisory", "true"),
                    JsonUtil.field("analysisId", analysisId)));
        } catch (AIServiceException exception) {
            appendAiLogSafely(session.getUserId(), feature, "FALLBACK", exception.getMessage());
            sendJson(exchange, HTTP_OK, JsonUtil.object(
                    JsonUtil.rawField("aiAvailable", "false"),
                    JsonUtil.field("reply", ""),
                    JsonUtil.rawField("advisory", "true"),
                    JsonUtil.field("fallbackMessage", FALLBACK_MESSAGE),
                    JsonUtil.field("analysisId", "")));
        }
    }

    /**
     * Builds a bounded prompt from the minimum fields needed for one feature.
     *
     * @param feature fixed feature name
     * @param body flat JSON request body
     * @return prompt text no longer than the documented limit
     * @throws ValidationException when required text fields are invalid
     * @throws NotFoundException when a supplied issue ID does not exist
     */
    private String buildPrompt(String feature, String body)
            throws ValidationException, NotFoundException {
        StringBuilder prompt = new StringBuilder();
        if (FEATURE_CATEGORY.equals(feature)) {
            prompt.append("You are a campus maintenance assistant. Choose exactly one category ");
            prompt.append("from: ");
            for (int i = 0; i < InputValidator.CATEGORIES.length; i++) {
                if (i > 0) {
                    prompt.append(", ");
                }
                prompt.append(InputValidator.CATEGORIES[i]);
            }
            prompt.append(". Reply with only the category name. ");
            appendIssueText(prompt, body);
        } else if (FEATURE_PRIORITY.equals(feature)) {
            prompt.append("Choose exactly one priority from LOW, MEDIUM, HIGH, CRITICAL. ");
            prompt.append("Reply with only the priority name. ");
            appendIssueText(prompt, body);
        } else if (FEATURE_SUMMARY.equals(feature)) {
            prompt.append("Summarise this campus issue in at most 200 characters. ");
            appendIssueText(prompt, body);
        } else if (FEATURE_DUPLICATES.equals(feature)) {
            prompt.append("List the IDs of likely duplicates from the candidates, separated ");
            prompt.append("by commas, or reply NONE. ");
            CampusIssue current = issueManager.findById(limitText(
                    JsonUtil.getString(body, "issueId"), 20));
            if (current != null) {
                prompt.append("Current issue ").append(current.getIssueId()).append(": ")
                        .append(current.getTitle()).append(". ");
            }
            String candidates = JsonUtil.getString(body, "summaries");
            if (candidates.isEmpty()) {
                candidates = issueSummaries(current);
            }
            prompt.append("Candidates: ").append(limitText(candidates, 3000)).append(".");
        } else if (FEATURE_INSIGHTS.equals(feature)) {
            prompt.append("Identify recurring campus maintenance themes and give three short ");
            prompt.append("recommendations from these issue summaries: ");
            String summaries = JsonUtil.getString(body, "summaries");
            if (summaries.isEmpty()) {
                summaries = issueSummaries(null);
            }
            prompt.append(limitText(summaries, 3000)).append(".");
        } else if (FEATURE_CAMPUS_SUMMARY.equals(feature)) {
            prompt.append("Write a short campus-wide issue summary from these summaries: ");
            prompt.append(limitText(issueSummaries(null), 3000)).append(".");
        }
        return prompt.toString();
    }

    /**
     * Appends bounded issue text to a prompt, resolving an issue ID when given.
     *
     * @param prompt prompt builder
     * @param body flat JSON request body
     * @throws ValidationException when title or description is invalid
     * @throws NotFoundException when a supplied issue ID is unknown
     */
    private void appendIssueText(StringBuilder prompt, String body)
            throws ValidationException, NotFoundException {
        String issueId = limitText(JsonUtil.getString(body, "issueId"), 20);
        String title = JsonUtil.getString(body, "title");
        String description = JsonUtil.getString(body, "description");
        if (!issueId.isEmpty()) {
            CampusIssue issue = issueManager.findById(issueId);
            if (issue == null) {
                throw new NotFoundException("Issue not found.");
            }
            if (title.isEmpty()) {
                title = issue.getTitle();
            }
            if (description.isEmpty()) {
                description = issue.getDescription();
            }
        }
        title = InputValidator.requireLength(title, "title", 1, 120);
        description = InputValidator.requireLength(description, "description", 1, 2000);
        prompt.append("Title: ").append(title).append(". Description: ")
                .append(description).append(".");
    }

    /**
     * Builds the documented pipe-delimited issue summary list for AI prompts.
     *
     * @param exclude issue to omit, or null to include all issues
     * @return bounded summary text
     */
    private String issueSummaries(CampusIssue exclude) {
        CampusIssue[] all = issueManager.findAll();
        StringBuilder text = new StringBuilder();
        int count = 0;
        for (int i = 0; i < all.length && count < MAX_SUMMARY_ISSUES; i++) {
            if (exclude != null && exclude.getIssueId().equals(all[i].getIssueId())) {
                continue;
            }
            if (text.length() > 0) {
                text.append("; ");
            }
            text.append(all[i].getIssueId()).append('|').append(all[i].getTitle())
                    .append('|').append(all[i].getCategory());
            count++;
        }
        return text.toString();
    }

    /**
     * Reads the bearer token from a request already validated by requireSession.
     *
     * @param exchange HTTP exchange
     * @return bearer token text
     * @throws AuthorizationException when the header is missing
     */
    private static String bearerToken(HttpExchange exchange) throws AuthorizationException {
        String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new AuthorizationException("Please sign in to continue.");
        }
        return header.substring("Bearer ".length()).trim();
    }

    /**
     * Trims and bounds text used in prompts and IDs.
     *
     * @param value raw text
     * @param max maximum characters
     * @return bounded text
     */
    private static String limitText(String value, int max) {
        String text = value == null ? "" : value.trim();
        return text.length() > max ? text.substring(0, max) : text;
    }

    /**
     * Returns stored AI analyses for an issue the session may read.
     *
     * @param exchange HTTP exchange with a bearer token
     * @param method HTTP method
     * @param session authenticated session
     * @param issueId issue ID from the path
     * @throws IOException when the response cannot be written
     * @throws AuthorizationException when no valid session is present
     * @throws NotFoundException when the issue is missing
     */
    private void handleIssueAi(HttpExchange exchange, String method, Session session,
            String issueId) throws IOException, AuthorizationException, NotFoundException {
        if (!requireMethod(exchange, method, "GET")) {
            return;
        }
        if (issueId.isEmpty() || issueId.contains("/")) {
            sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
            return;
        }
        CampusIssue issue = issueManager.findById(issueId);
        if (issue == null) {
            throw new NotFoundException("Issue not found.");
        }
        if (!canAccessIssue(session, issue)) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN", "You do not own this issue.", "");
            return;
        }
        AIAnalysis[] analyses = issueManager.findAnalysesByIssue(issueId);
        String[] items = new String[analyses.length];
        for (int i = 0; i < analyses.length; i++) {
            items[i] = analysisJson(analyses[i]);
        }
        sendJson(exchange, HTTP_OK, JsonUtil.array(items));
    }

    /**
     * Returns analytics counts computed from the loaded arrays.
     *
     * @param exchange HTTP exchange with an administrator bearer token
     * @param method HTTP method
     * @throws IOException when the response cannot be written
     */
    private void handleAdminAnalytics(HttpExchange exchange, String method) throws IOException {
        if (!requireMethod(exchange, method, "GET")) {
            return;
        }
        String[] analytics = reportGenerator.computeAnalytics();
        sendJson(exchange, HTTP_OK, JsonUtil.object(
                JsonUtil.rawField("totalIssues", analytics[ReportGenerator.ANALYTICS_TOTAL]),
                JsonUtil.field("byStatus", analytics[ReportGenerator.ANALYTICS_BY_STATUS]),
                JsonUtil.field("byCategory", analytics[ReportGenerator.ANALYTICS_BY_CATEGORY]),
                JsonUtil.field("byPriority", analytics[ReportGenerator.ANALYTICS_BY_PRIORITY])));
    }

    /**
     * Generates a report or lists saved report file names.
     *
     * <p>An {@code ai-summary} report consumes one AI request from the same
     * session quota as the AI endpoints because it invokes the existing
     * {@code CAMPUS_SUMMARY} advisory feature.</p>
     *
     * @param exchange HTTP exchange with an administrator bearer token
     * @param method HTTP method
     * @param path request path, including an optional file name
     * @param session authenticated administrator session
     * @throws IOException when the response cannot be written
     * @throws ValidationException when the report type or file name is invalid
     * @throws AuthorizationException when the bearer header is missing
     * @throws NotFoundException when a requested report file is missing
     * @throws StorageException when the report cannot be written, read or listed
     */
    private void handleAdminReports(HttpExchange exchange, String method, String path,
            Session session) throws IOException, ValidationException, AuthorizationException,
            NotFoundException, StorageException {
        if ("GET".equals(method)) {
            if (path.startsWith("/api/admin/reports/")) {
                String fileName = path.substring("/api/admin/reports/".length());
                sendReportFile(exchange, fileName);
                return;
            }
            String[] reports = reportGenerator.listReports();
            String[] items = new String[reports.length];
            for (int i = 0; i < reports.length; i++) {
                items[i] = JsonUtil.quote(reports[i]);
            }
            sendJson(exchange, HTTP_OK, JsonUtil.array(items));
            return;
        }
        if (!"/api/admin/reports".equals(path)) {
            sendError(exchange, HTTP_METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                    "Method not allowed.", "");
            return;
        }
        if (!requireMethod(exchange, method, "POST")) {
            return;
        }

        String body = readBody(exchange);
        String reportType = JsonUtil.getString(body, "reportType").trim();
        if (ReportGenerator.TYPE_AI_SUMMARY.equals(reportType)
                && !sessionManager.consumeAiRequest(bearerToken(exchange))) {
            sendError(exchange, HTTP_TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "Too many AI requests. Please try again later.", "");
            return;
        }

        String fileName = reportGenerator.generate(reportType, session.getUserId());
        sendJson(exchange, HTTP_CREATED, JsonUtil.object(
                JsonUtil.field("fileName", fileName),
                JsonUtil.field("path", ReportGenerator.REPORTS_DIR + "/" + fileName),
                JsonUtil.field("message", "Report saved.")));
    }

    /**
     * Sends one validated report as a UTF-8 text attachment.
     *
     * @param exchange HTTP exchange with a bearer token
     * @param fileName report file name from the URL
     * @throws IOException when the response cannot be written
     * @throws ValidationException when the file name is unsafe
     * @throws NotFoundException when the report is not listed
     * @throws StorageException when the report cannot be read
     */
    private void sendReportFile(HttpExchange exchange, String fileName) throws IOException,
            ValidationException, NotFoundException, StorageException {
        String content = reportGenerator.readReport(fileName);
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("Content-Disposition",
                "attachment; filename=\"" + fileName + "\"");
        exchange.sendResponseHeaders(HTTP_OK, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    /**
     * Lists all student feedback for administrator review.
     *
     * @param exchange HTTP exchange with an administrator bearer token
     * @param method HTTP method
     * @throws IOException when the response cannot be written
     */
    private void handleAdminFeedback(HttpExchange exchange, String method) throws IOException {
        if (!requireMethod(exchange, method, "GET")) {
            return;
        }
        Feedback[] feedbacks = issueManager.findAllFeedback();
        String[] items = new String[feedbacks.length];
        for (int i = 0; i < feedbacks.length; i++) {
            items[i] = feedbackJson(feedbacks[i]);
        }
        sendJson(exchange, HTTP_OK, JsonUtil.array(items));
    }

    /**
     * Builds a feedback JSON object without any extra personal profile data.
     *
     * @param feedback feedback to describe
     * @return JSON object text
     */
    private static String feedbackJson(Feedback feedback) {
        return JsonUtil.object(
                JsonUtil.field("feedbackId", feedback.getFeedbackId()),
                JsonUtil.field("issueId", feedback.getIssueId()),
                JsonUtil.field("studentId", feedback.getStudentId()),
                JsonUtil.rawField("rating", String.valueOf(feedback.getRating())),
                JsonUtil.field("comment", feedback.getComment()),
                JsonUtil.field("submittedAt", feedback.getSubmittedAt()));
    }

    /**
     * Lists all stored AI analyses for administrator review.
     *
     * @param exchange HTTP exchange with an administrator bearer token
     * @param method HTTP method
     * @throws IOException when the response cannot be written
     * @throws AuthorizationException when no valid session is present
     * @throws NotFoundException when the linked user is missing
     */
    private void handleAdminAiHistory(HttpExchange exchange, String method)
            throws IOException, AuthorizationException, NotFoundException {
        if (!requireMethod(exchange, method, "GET")) {
            return;
        }
        Session session = requireSession(exchange);
        requireUser(session.getUserId());
        AIAnalysis[] analyses = issueManager.findAllAnalyses();
        String[] items = new String[analyses.length];
        for (int i = 0; i < analyses.length; i++) {
            items[i] = analysisJson(analyses[i]);
        }
        sendJson(exchange, HTTP_OK, JsonUtil.array(items));
    }

    /**
     * Builds a stored-analysis JSON object without any key material.
     *
     * @param analysis analysis to describe
     * @return JSON object text
     */
    private static String analysisJson(AIAnalysis analysis) {
        return JsonUtil.object(
                JsonUtil.field("analysisId", analysis.getAnalysisId()),
                JsonUtil.field("issueId", analysis.getIssueId()),
                JsonUtil.field("requestedBy", analysis.getRequestedBy()),
                JsonUtil.field("feature", analysis.getFeature()),
                JsonUtil.field("prompt", analysis.getPrompt()),
                JsonUtil.field("reply", analysis.getReply()),
                JsonUtil.field("createdAt", analysis.getCreatedAt()),
                JsonUtil.rawField("aiAvailable", String.valueOf(analysis.isAiAvailable())));
    }

    /**
     * Returns an issue or its history, or stores feedback for the owner.
     *
     * @param exchange HTTP exchange with a bearer token
     * @param method HTTP method
     * @param path request path
     * @throws IOException when the response cannot be written
     * @throws ValidationException when feedback fields are invalid
     * @throws AuthorizationException when no valid session is present
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving feedback fails
     */
    private void handleIssuePath(HttpExchange exchange, String method, String path)
            throws IOException, ValidationException, AuthorizationException, NotFoundException,
            StorageException {
        Session session = requireSession(exchange);
        requireUser(session.getUserId());

        String remainder = path.substring("/api/issues/".length());
        if (remainder.endsWith("/feedback")) {
            String feedbackIssueId = remainder.substring(0,
                    remainder.length() - "/feedback".length());
            handleFeedback(exchange, method, session, feedbackIssueId);
            return;
        }
        if (remainder.endsWith("/ai")) {
            String aiIssueId = remainder.substring(0, remainder.length() - "/ai".length());
            handleIssueAi(exchange, method, session, aiIssueId);
            return;
        }
        if (!remainder.contains("/") && ("PUT".equals(method) || "DELETE".equals(method))) {
            handleOwnIssueMutation(exchange, method, session, remainder);
            return;
        }
        if (!requireMethod(exchange, method, "GET")) {
            return;
        }
        boolean wantsHistory = remainder.endsWith("/history");
        String issueId = wantsHistory
                ? remainder.substring(0, remainder.length() - "/history".length())
                : remainder;
        if (issueId.isEmpty() || issueId.contains("/")) {
            sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
            return;
        }

        CampusIssue issue = issueManager.findById(issueId);
        if (issue == null) {
            throw new NotFoundException("Issue not found.");
        }
        if (!canAccessIssue(session, issue)) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "You do not have access to this issue.", "");
            return;
        }

        if (wantsHistory) {
            IssueHistory[] entries = issueManager.findHistoryByIssue(issueId);
            String[] items = new String[entries.length];
            for (int i = 0; i < entries.length; i++) {
                IssueHistory entry = entries[i];
                items[i] = JsonUtil.object(
                        JsonUtil.field("historyId", entry.getHistoryId()),
                        JsonUtil.field("issueId", entry.getIssueId()),
                        JsonUtil.field("actorId", entry.getActorId()),
                        JsonUtil.field("action", entry.getAction()),
                        JsonUtil.field("fromStatus", entry.getFromStatus()),
                        JsonUtil.field("toStatus", entry.getToStatus()),
                        JsonUtil.field("note", entry.getNote()),
                        JsonUtil.field("timestamp", entry.getTimestamp()));
            }
            sendJson(exchange, HTTP_OK, JsonUtil.array(items));
            return;
        }
        sendJson(exchange, HTTP_OK, issueJson(issue));
    }

    /**
     * Edits or withdraws a report that still belongs to the signed-in student.
     *
     * @param exchange HTTP exchange with a bearer token and optional JSON body
     * @param method PUT to edit or DELETE to withdraw
     * @param session authenticated session
     * @param issueId issue ID taken from the path
     * @throws IOException when the response cannot be written
     * @throws ValidationException when a field, ownership or status is invalid
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    private void handleOwnIssueMutation(HttpExchange exchange, String method, Session session,
            String issueId) throws IOException, ValidationException, NotFoundException,
            StorageException {
        if (!User.ROLE_STUDENT.equals(session.getRole())) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "Only the reporting student can change this issue.", "");
            return;
        }
        if (issueId.isEmpty() || issueId.contains("/")) {
            sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
            return;
        }
        CampusIssue existing = issueManager.findById(issueId);
        if (existing == null) {
            throw new NotFoundException("Issue not found.");
        }
        if (!existing.getReporterId().equals(session.getUserId())) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "Only the reporting student can change this issue.", "");
            return;
        }

        if ("PUT".equals(method)) {
            String body = readBody(exchange);
            CampusIssue updated = issueManager.editOwnIssue(issueId, session.getUserId(),
                    JsonUtil.getString(body, "title"),
                    JsonUtil.getString(body, "description"),
                    JsonUtil.getString(body, "category"),
                    JsonUtil.getString(body, "location"));
            sendJson(exchange, HTTP_OK, JsonUtil.object(
                    JsonUtil.rawField("issue", issueJson(updated)),
                    JsonUtil.field("message", "Report updated.")));
            return;
        }

        issueManager.withdrawOwnIssue(issueId, session.getUserId());
        assignmentManager.removeByIssue(issueId);
        sendJson(exchange, HTTP_OK, JsonUtil.object(
                JsonUtil.rawField("ok", "true"),
                JsonUtil.field("issueId", issueId),
                JsonUtil.field("message", "Report withdrawn.")));
    }

    /**
     * Stores feedback for a resolved issue owned by the signed-in student.
     *
     * @param exchange HTTP exchange with a flat JSON body
     * @param method HTTP method
     * @param session authenticated session
     * @param issueId issue ID taken from the path
     * @throws IOException when the response cannot be written
     * @throws ValidationException when feedback fields are invalid
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    private void handleFeedback(HttpExchange exchange, String method, Session session,
            String issueId) throws IOException, ValidationException, NotFoundException,
            StorageException {
        if (!requireMethod(exchange, method, "POST")) {
            return;
        }
        if (!User.ROLE_STUDENT.equals(session.getRole())) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "Only the reporting student can give feedback.", "");
            return;
        }
        if (issueId.isEmpty() || issueId.contains("/")) {
            sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
            return;
        }
        CampusIssue issue = issueManager.findById(issueId);
        if (issue == null) {
            throw new NotFoundException("Issue not found.");
        }
        if (!session.getUserId().equals(issue.getReporterId())) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "You do not own this issue.", "");
            return;
        }
        String body = readBody(exchange);
        Feedback feedback = issueManager.addFeedback(issueId, session.getUserId(),
                JsonUtil.getInt(body, "rating", 0), JsonUtil.getString(body, "comment"));
        sendJson(exchange, HTTP_CREATED, JsonUtil.object(
                JsonUtil.field("feedbackId", feedback.getFeedbackId()),
                JsonUtil.field("issueId", issueId),
                JsonUtil.rawField("rating", String.valueOf(feedback.getRating())),
                JsonUtil.field("comment", feedback.getComment()),
                JsonUtil.field("submittedAt", feedback.getSubmittedAt()),
                JsonUtil.field("message", "Feedback submitted.")));
    }

    /**
     * Dispatches maintenance staff requests after the shared role guard.
     *
     * @param exchange HTTP exchange with a bearer token
     * @param method HTTP method
     * @param path request path
     * @throws IOException when the response cannot be written
     * @throws ValidationException when input is invalid
     * @throws AuthorizationException when no valid session is present
     * @throws NotFoundException when an issue is missing
     * @throws StorageException when saving fails
     */
    private void handleStaff(HttpExchange exchange, String method, String path)
            throws IOException, ValidationException, AuthorizationException, NotFoundException,
            StorageException {
        Session session = requireSession(exchange);
        requireUser(session.getUserId());
        if (!User.ROLE_MAINTENANCE_STAFF.equals(session.getRole())) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "Maintenance staff access is required.", "");
            return;
        }
        if ("/api/staff/issues".equals(path)) {
            if (!requireMethod(exchange, method, "GET")) {
                return;
            }
            CampusIssue[] all = issueManager.findAll();
            String[] items = new String[all.length];
            int count = 0;
            for (int i = 0; i < all.length; i++) {
                if (session.getUserId().equals(all[i].getAssignedStaffId())) {
                    items[count] = issueJson(all[i]);
                    count++;
                }
            }
            String[] result = new String[count];
            System.arraycopy(items, 0, result, 0, count);
            sendJson(exchange, HTTP_OK, JsonUtil.array(result));
            return;
        }
        if ("/api/staff/work-history".equals(path)) {
            if (!requireMethod(exchange, method, "GET")) {
                return;
            }
            MaintenanceRecord[] records = assignmentManager.findCompletedByStaff(
                    session.getUserId());
            String[] items = new String[records.length];
            for (int i = 0; i < records.length; i++) {
                items[i] = maintenanceRecordJson(records[i]);
            }
            sendJson(exchange, HTTP_OK, JsonUtil.array(items));
            return;
        }
        if (path.startsWith("/api/staff/issues/")) {
            handleStaffIssue(exchange, method, path, session);
            return;
        }
        sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
    }

    /**
     * Applies a staff action to an issue assigned to the signed-in staff member.
     *
     * @param exchange HTTP exchange with a bearer token
     * @param method HTTP method
     * @param path request path
     * @param session authenticated staff session
     * @throws IOException when the response cannot be written
     * @throws ValidationException when input or assignment state is invalid
     * @throws NotFoundException when the issue is missing
     * @throws StorageException when saving fails
     */
    private void handleStaffIssue(HttpExchange exchange, String method, String path,
            Session session) throws IOException, ValidationException, NotFoundException,
            StorageException {
        String remainder = path.substring("/api/staff/issues/".length());
        String suffix = actionSuffix(remainder);
        String issueId = remainder.substring(0, remainder.length() - suffix.length());
        if (issueId.isEmpty() || issueId.contains("/")) {
            sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
            return;
        }
        CampusIssue issue = issueManager.findById(issueId);
        if (issue == null) {
            throw new NotFoundException("Issue not found.");
        }
        String staffId = session.getUserId();
        if (!staffId.equals(issue.getAssignedStaffId())) {
            sendError(exchange, HTTP_FORBIDDEN, "FORBIDDEN",
                    "This issue is not assigned to you.", "");
            return;
        }

        if (suffix.isEmpty() && "GET".equals(method)) {
            sendJson(exchange, HTTP_OK, issueJson(issue));
            return;
        }
        if ("/accept".equals(suffix)) {
            if (!requireMethod(exchange, method, "POST")) {
                return;
            }
            assignmentManager.accept(issueId, staffId);
            sendActionResult(exchange, HTTP_CREATED, "Assignment accepted.", "IN_PROGRESS");
            return;
        }
        if ("/decline".equals(suffix)) {
            if (!requireMethod(exchange, method, "POST")) {
                return;
            }
            String reason = JsonUtil.getString(readBody(exchange), "reason");
            assignmentManager.decline(issueId, staffId, reason);
            sendActionResult(exchange, HTTP_CREATED, "Assignment declined.", "UNDER_REVIEW");
            return;
        }
        if ("/progress".equals(suffix)) {
            if (!requireMethod(exchange, method, "PUT")) {
                return;
            }
            String note = JsonUtil.getString(readBody(exchange), "progressNote");
            assignmentManager.updateProgress(issueId, staffId, note);
            sendActionResult(exchange, HTTP_OK, "Progress updated.", issue.getStatus());
            return;
        }
        if ("/actions".equals(suffix)) {
            if (!requireMethod(exchange, method, "POST")) {
                return;
            }
            String action = JsonUtil.getString(readBody(exchange), "action");
            assignmentManager.addAction(issueId, staffId, action);
            sendActionResult(exchange, HTTP_CREATED, "Action recorded.", issue.getStatus());
            return;
        }
        if ("/resolve".equals(suffix)) {
            if (!requireMethod(exchange, method, "POST")) {
                return;
            }
            String remarks = JsonUtil.getString(readBody(exchange), "remarks");
            assignmentManager.resolve(issueId, staffId, remarks);
            sendActionResult(exchange, HTTP_CREATED, "Issue resolved.", "RESOLVED");
            return;
        }
        sendError(exchange, HTTP_NOT_FOUND, "NOT_FOUND", "Unknown API endpoint.", "");
    }

    /**
     * Sends the common staff-action response.
     *
     * @param exchange HTTP exchange
     * @param httpStatus HTTP status code for the action
     * @param message safe status message
     * @param status resulting issue status
     * @throws IOException when the response cannot be written
     */
    private static void sendActionResult(HttpExchange exchange, int httpStatus, String message,
            String status) throws IOException {
        sendJson(exchange, httpStatus, JsonUtil.object(
                JsonUtil.rawField("ok", "true"),
                JsonUtil.field("status", status),
                JsonUtil.field("message", message)));
    }

    /**
     * Builds an assignment-record JSON object for staff work history.
     *
     * @param record assignment record to describe
     * @return JSON object text
     */
    private static String maintenanceRecordJson(MaintenanceRecord record) {
        return JsonUtil.object(
                JsonUtil.field("recordId", record.getRecordId()),
                JsonUtil.field("issueId", record.getIssueId()),
                JsonUtil.field("staffId", record.getStaffId()),
                JsonUtil.field("assignedAt", record.getAssignedAt()),
                JsonUtil.rawField("accepted", String.valueOf(record.isAccepted())),
                JsonUtil.field("progressNote", record.getProgressNote()),
                JsonUtil.field("actions", record.getActions()),
                JsonUtil.field("resolutionRemarks", record.getResolutionRemarks()),
                JsonUtil.field("completedAt", record.getCompletedAt()),
                JsonUtil.field("state", record.getState()));
    }

    /**
     * Checks whether the signed-in user may use an issue in an AI request.
     *
     * <p>An empty issue ID is valid for features that only need free text.</p>
     *
     * @param session authenticated session
     * @param issueId issue ID supplied in the request body, or blank
     * @return true when no issue is referenced or the user owns the issue
     * @throws NotFoundException when the issue ID is unknown
     */
    private boolean canUseIssueForAi(Session session, String issueId)
            throws NotFoundException {
        if (issueId.isEmpty()) {
            return true;
        }
        CampusIssue issue = issueManager.findById(issueId);
        if (issue == null) {
            throw new NotFoundException("Issue not found.");
        }
        return canAccessIssue(session, issue);
    }

    /**
     * Stores and logs a successful AI reply without hiding it on storage failure.
     *
     * @param session authenticated session
     * @param issueId optional issue ID for the analysis record
     * @param feature AI feature name
     * @param prompt prompt sent to the provider
     * @param reply advisory reply returned by the provider
     * @return analysis ID, or blank when storage was unavailable
     */
    private String storeSuccessfulAnalysis(Session session, String issueId, String feature,
            String prompt, String reply) {
        String analysisId = "";
        try {
            AIAnalysis analysis = issueManager.addAnalysis(issueId, session.getUserId(),
                    feature, prompt, reply, true);
            analysisId = analysis.getAnalysisId();
            appendAiLogSafely(session.getUserId(), feature, "OK", reply);
        } catch (ValidationException | StorageException exception) {
            fileManager.log("ERROR", "AI analysis could not be stored.");
        }
        return analysisId;
    }

    /**
     * Appends an AI audit line, falling back to the server log on storage failure.
     *
     * @param userId requesting user ID
     * @param feature AI feature name
     * @param status OK or FALLBACK
     * @param detail reply text or safe failure message
     */
    private void appendAiLogSafely(String userId, String feature, String status, String detail) {
        try {
            fileManager.appendAiLog(FileManager.now(), userId, feature, status, detail);
        } catch (StorageException exception) {
            fileManager.log("ERROR", "AI log could not be written.");
        }
    }

    /**
     * Checks the documented object-ownership rule for one issue.
     *
     * @param session authenticated session
     * @param issue issue being read
     * @return true when the role may read this issue
     */
    private boolean canAccessIssue(Session session, CampusIssue issue) {
        if (User.ROLE_ADMINISTRATOR.equals(session.getRole())) {
            return true;
        }
        if (User.ROLE_STUDENT.equals(session.getRole())) {
            return session.getUserId().equals(issue.getReporterId());
        }
        return session.getUserId().equals(issue.getAssignedStaffId());
    }

    /**
     * Builds the documented issue-detail JSON object.
     *
     * @param issue issue to describe
     * @return JSON object text
     */
    private String issueJson(CampusIssue issue) {
        return JsonUtil.object(
                JsonUtil.field("issueId", issue.getIssueId()),
                JsonUtil.field("reporterId", issue.getReporterId()),
                JsonUtil.field("title", issue.getTitle()),
                JsonUtil.field("description", issue.getDescription()),
                JsonUtil.field("category", issue.getCategory()),
                JsonUtil.field("location", issue.getLocation()),
                JsonUtil.field("createdAt", issue.getCreatedAt()),
                JsonUtil.field("updatedAt", issue.getUpdatedAt()),
                JsonUtil.field("priority", issue.getPriority()),
                JsonUtil.field("status", issue.getStatus()),
                JsonUtil.field("assignedStaffId", issue.getAssignedStaffId()),
                JsonUtil.field("resolutionRemarks", issue.getResolutionRemarks()));
    }

    /**
     * Resolves a bearer token and checks that the linked account is still active.
     *
     * @param exchange HTTP exchange
     * @return valid session
     * @throws AuthorizationException when the header, token or account is invalid
     */
    private Session requireSession(HttpExchange exchange) throws AuthorizationException {
        String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new AuthorizationException("Please sign in to continue.");
        }
        String token = header.substring("Bearer ".length()).trim();
        Session session = sessionManager.resolve(token);
        if (session == null) {
            throw new AuthorizationException("Your session has expired. Please sign in again.");
        }
        User user = userManager.findByUserId(session.getUserId());
        if (user == null || !user.isActive()) {
            sessionManager.revoke(token);
            throw new AuthorizationException("This account is no longer active.");
        }
        return session;
    }

    /**
     * Finds a user or throws a not-found error.
     *
     * @param userId user ID from the session
     * @return user record
     * @throws NotFoundException when absent
     */
    private User requireUser(String userId) throws NotFoundException {
        User user = userManager.findByUserId(userId);
        if (user == null) {
            throw new NotFoundException("User not found.");
        }
        return user;
    }

    /**
     * Builds a user summary without password data. Student summaries also include
     * the immutable matric number and editable residential college.
     *
     * @param user user to describe
     * @return JSON object text
     */
    private String userJson(User user) {
        StringBuilder json = new StringBuilder("{");
        json.append(JsonUtil.field("userId", user.getUserId())).append(",");
        json.append(JsonUtil.field("fullName", user.getFullName())).append(",");
        json.append(JsonUtil.field("email", user.getEmail())).append(",");
        json.append(JsonUtil.field("role", user.getRole())).append(",");
        json.append(JsonUtil.field("dashboardRoute", user.getDashboardRoute())).append(",");
        json.append(JsonUtil.field("description", user.describeRole())).append(",");
        json.append(JsonUtil.field("permissions", user.getPermissions()));
        if (user instanceof Student) {
            Student student = (Student) user;
            json.append(",").append(JsonUtil.field("matricNumber",
                    student.getMatricNumber()));
            json.append(",").append(JsonUtil.field("residentialCollege",
                    student.getResidentialCollege()));
        }
        return json.append("}").toString();
    }

    /**
     * Verifies a password without exposing crypto details to the caller.
     *
     * @param password attempted password
     * @param user stored user
     * @return true when the password matches
     * @throws AuthorizationException when verification is unavailable
     */
    private boolean verify(String password, User user) throws AuthorizationException {
        try {
            return SecurityUtil.verifyPassword(password, user.getSalt(), user.getPasswordHash());
        } catch (GeneralSecurityException exception) {
            throw new AuthorizationException("Sign-in is temporarily unavailable.");
        }
    }

    /**
     * Checks whether a validation failure represents an existing record.
     *
     * @param exception validation failure
     * @return true when the message describes a duplicate
     */
    private boolean isDuplicate(ValidationException exception) {
        String message = exception.getMessage();
        if (message == null) {
            return false;
        }
        String lower = message.toLowerCase(Locale.ROOT);
        return lower.contains("already registered") || lower.contains("already exists")
                || lower.contains("already submitted")
                || lower.contains("already has an active assignment");
    }

    /**
     * Reads and bounds a flat JSON request body.
     *
     * @param exchange HTTP exchange
     * @return UTF-8 body text
     * @throws IOException when the body cannot be read
     * @throws ValidationException when the content type or size is invalid
     */
    private String readBody(HttpExchange exchange) throws IOException, ValidationException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null
                || !contentType.toLowerCase(Locale.ROOT).contains("application/json")) {
            throw new ValidationException("A JSON request body is required.", "body");
        }

        InputStream input = exchange.getRequestBody();
        byte[] buffer = new byte[MAX_BODY_BYTES];
        int total = 0;
        int read;
        while (total < buffer.length
                && (read = input.read(buffer, total, buffer.length - total)) != -1) {
            total += read;
        }
        if (total == buffer.length && input.read() != -1) {
            throw new ValidationException("Request body is too large.", "body");
        }
        return new String(buffer, 0, total, StandardCharsets.UTF_8);
    }

    /**
     * Checks the method of a request and sends 405 when it is wrong.
     *
     * @param exchange HTTP exchange
     * @param method actual method
     * @param expected required method
     * @return true when the method is correct
     * @throws IOException when the error response cannot be written
     */
    private boolean requireMethod(HttpExchange exchange, String method, String expected)
            throws IOException {
        if (expected.equals(method)) {
            return true;
        }
        sendError(exchange, HTTP_METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                "Method not allowed.", "");
        return false;
    }

    /**
     * Writes a JSON error envelope.
     *
     * @param exchange HTTP exchange
     * @param status HTTP status code
     * @param code documented error code
     * @param message safe message
     * @param field invalid field name, or empty
     * @throws IOException when the response cannot be written
     */
    private static void sendError(HttpExchange exchange, int status, String code, String message,
            String field) throws IOException {
        String error = field == null || field.isEmpty()
                ? JsonUtil.object(JsonUtil.field("code", code), JsonUtil.field("message", message))
                : JsonUtil.object(JsonUtil.field("code", code), JsonUtil.field("message", message),
                        JsonUtil.field("field", field));
        sendJson(exchange, status, JsonUtil.object(JsonUtil.rawField("error", error)));
    }

    /**
     * Writes a JSON response with UTF-8 encoding.
     *
     * @param exchange HTTP exchange
     * @param status HTTP status code
     * @param body JSON text
     * @throws IOException when the response cannot be written
     */
    public static void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
