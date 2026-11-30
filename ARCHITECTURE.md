# ARCHITECTURE.md — CampusCare

## 1. System overview

CampusCare is a single-process Java application that serves a vanilla HTML/CSS/JavaScript GUI and exposes a JSON HTTP API on the same port. The browser is presentation only. All authentication, authorization, business rules, validation, file I/O, reporting and AI communication execute in the Java backend.

```
Browser (HTML/CSS/JS)
   |  fetch('/api/...', { Authorization: Bearer <token> })
   v
Java HttpServer  ->  ApiRouter  ->  Managers  ->  FileManager  ->  data/*.txt
                          |            |
                          |            +-> ReportGenerator -> reports/*.txt
                          +-> AIHelper.ask() -> HttpURLConnection -> AI provider
                                             -> ai_log.txt + ai_analysis.txt
```

The design deliberately uses plain arrays and counters instead of collections, and text files instead of a database, to satisfy the FOP restrictions.

## 2. Technology stack

| Layer | Choice | Decision |
|---|---|---|
| Language | Java 17 (21 acceptable) | D-02 |
| HTTP server | `com.sun.net.httpserver.HttpServer` | D-04 |
| Frontend | HTML5, CSS3, vanilla JavaScript | D-03 |
| Transport | HTTP/1.1, JSON bodies, UTF-8 | Planned |
| Auth | Bearer token in `Authorization` header | D-09 |
| Persistence | UTF-8 `.txt` files, pipe-delimited | D-16 |
| AI | `java.net.HttpURLConnection`, manual JSON | Section 8 |
| Hashing | `PBKDF2WithHmacSHA256` | D-11 |
| IDE | VS Code; NetBeans-compatible plain `javac` layout | Brief |

No Spring, Hibernate, React, Tailwind, CDN framework, database, Firebase or cloud service is used.

## 3. Planned source layout

```
CampusCare/
├── AGENTS.md, PROJECT_MASTERPLAN.md, REQUIREMENTS.md, ARCHITECTURE.md,
├── DEVELOPMENT_ROADMAP.md, DECISIONS_AND_CONSTRAINTS.md, FULL_CHAT_HISTORY.md,
├── docs/ (PRD, DESIGN_SYSTEM, SECURITY_CHECKLIST, API_SPEC, DATA_SCHEMA,
│          TEST_PLAN, DEPLOYMENT_GUIDE, README)
├── config.example.txt        # committed; placeholder key, D-06 Gemini endpoint/model defaults
├── config.txt                # gitignored, real values supplied by evaluator
├── .gitignore                # ignores config.txt, data backups, build output
├── src/main/java/campuscare/
│   ├── Main.java
│   ├── AppConfig.java
│   ├── ApiRouter.java
│   ├── JsonUtil.java
│   ├── AIHelper.java
│   ├── model/
│   │   ├── User.java (abstract)
│   │   ├── Student.java
│   │   ├── MaintenanceStaff.java
│   │   ├── Administrator.java
│   │   ├── Session.java
│   │   ├── CampusIssue.java
│   │   ├── MaintenanceRecord.java
│   │   ├── Feedback.java
│   │   ├── IssueHistory.java
│   │   └── AIAnalysis.java
│   ├── manager/
│   │   ├── UserManager.java
│   │   ├── IssueManager.java
│   │   ├── AssignmentManager.java
│   │   ├── SessionManager.java
│   │   └── FileManager.java
│   ├── service/
│   │   ├── ReportGenerator.java
│   │   └── InputValidator.java
│   └── exception/
│       ├── AIServiceException.java
│       ├── ValidationException.java
│       ├── AuthorizationException.java
│       ├── NotFoundException.java
│       └── StorageException.java
├── frontend/
│   ├── index.html, login.html, register.html, profile.html,
│   │   student-dashboard.html, student-issues.html, student-issue-detail.html,
│   │   submit-issue.html, feedback.html, staff-dashboard.html,
│   │   staff-issues.html, staff-task.html, staff-history.html,
│   │   admin-dashboard.html, admin-issues.html, admin-users.html,
│   │   admin-staff.html, admin-feedback.html, admin-reports.html,
│   │   admin-ai.html, ai-results.html
│   ├── css/styles.css
│   └── js/api.js, js/app.js, js/auth.js, js/ai.js, js/student.js,
│       js/staff.js, js/admin.js
├── data/                     # created at first run
└── reports/                  # created at first run
```

## 4. Class registry and responsibilities

The user proposed 18 classes. All are retained. Ten additional classes are recommended (D-15) to avoid mixing HTTP, config, session, hashing and error concerns into domain managers. Total planned: 28 meaningful classes.

| # | Class | Type | Responsibility | Proposed by user? |
|---|---|---|---|---|
| 1 | `Main` | Entry point | Load config/data, start `HttpServer`, serve static files, optional `--console` menu | Yes |
| 2 | `User` | Abstract model | Common identity, hash/salt, role, active flag; abstract role behaviour | Yes |
| 3 | `Student` | Model subclass | Matric number, residential college; student dashboard/permissions | Yes |
| 4 | `MaintenanceStaff` | Model subclass | Specialty, max concurrent assignments; staff dashboard/permissions | Yes |
| 5 | `Administrator` | Model subclass | Department, clearance level; admin dashboard/permissions | Yes |
| 6 | `CampusIssue` | Model | Report fields, category, status, priority, assignment, remarks | Yes |
| 7 | `MaintenanceRecord` | Model | Assignment lifecycle, acceptance, progress, actions, resolution | Yes |
| 8 | `Feedback` | Model | Rating and comment after resolution | Yes |
| 9 | `IssueHistory` | Model | Audit trail of status/action changes | Yes |
| 10 | `AIAnalysis` | Model | AI feature, prompt, reply, availability flag | Yes |
| 11 | `UserManager` | Manager | `User[]`/`userCount`; register, search, update, create staff, create administrators via `addAdministrator`, activate | Yes |
| 12 | `IssueManager` | Manager | `CampusIssue[]`, history/feedback/analysis arrays + counters; CRUD, search, transitions, owned edit with `EDIT` history, withdrawal with shift-left removal of issue and child rows | Yes |
| 13 | `AssignmentManager` | Manager | `MaintenanceRecord[]`/`recordCount`; assign, accept, decline, `updateProgress`, actions, resolve, `findCompletedByStaff`, `removeByIssue` | Yes |
| 14 | `FileManager` | Infrastructure | Read/write/append/backup UTF-8 text files with escaping | Yes |
| 15 | `AIHelper` | Service | Single AI gateway: `String ask(String prompt)` via `HttpURLConnection`; manual JSON build/extract; key via `AppConfig`; `AIServiceException` fallback | Yes |
| 16 | `ReportGenerator` | Service | Loop-based analytics by status/category/priority; `issues`, `analytics` and `ai-summary` reports; unique D-14 names; `File.list()` report listing and whitelisted `readReport` for authenticated download; advisory summary via existing `CAMPUS_SUMMARY` feature | Yes |
| 17 | `InputValidator` | Service | Length, whitelist, email, priority, transition validation | Yes |
| 18 | `AIServiceException` | Exception | AI key/network/service/extraction failure | Yes |
| 19 | `Session` | Model | Token, userId, role, timestamps, per-window AI request count | No — D-15 |
| 20 | `SessionManager` | Manager | `Session[]`/`sessionCount`; issue, resolve, expire, count AI calls | No — D-15 |
| 21 | `AppConfig` | Infrastructure | Parse `config.txt`; expose port, dataDir, AI endpoint/model/key | No — D-15 |
| 22 | `JsonUtil` | Utility | Escape and build/parse flat JSON for the HTTP API | No — D-15 |
| 23 | `ApiRouter` | Controller | Route requests, authenticate, authorize, dispatch, format responses/errors; owned issue edit/withdraw, administrator creation, authenticated report download and assignment-row cleanup | No — D-15 |
| 24 | `ValidationException` | Exception | Invalid user input or business rule | No — D-15 |
| 25 | `AuthorizationException` | Exception | Wrong role or wrong object owner | No — D-15 |
| 26 | `NotFoundException` | Exception | Missing entity by ID | No — D-15 |
| 27 | `StorageException` | Exception | Capacity full or unrecoverable file error | No — D-15 |
| 28 | `SecurityUtil` | Utility | PBKDF2 hashing, salt generation, constant-time compare | No — D-15 |

`SecurityUtil` is added so hashing is not duplicated between registration and staff creation. It is not a collection and does not handle AI JSON.

## 5. Component responsibilities

### 5.1 `Main`

- Reads CLI args: default starts GUI server; `--console` starts the `Scanner` diagnostic menu (D-01).
- Instantiates `AppConfig`, `FileManager`, managers, `InputValidator`, `ReportGenerator`, `ApiRouter`.
- Calls `loadAll()` before binding the port; logs load warnings to `data/server.log`.
- Registers context `/` (static files) and `/api` (router).
- Shutdown hook saves all stores.

### 5.2 `ApiRouter`

- Parses method, path, query string, headers and body.
- Resolves bearer token via `SessionManager`; attaches current `User` (polymorphic reference).
- Enforces role and ownership before calling any manager, including student-only
  edit/withdraw and admin-only administrator creation and report download.
- `PUT /api/issues/{id}` and `DELETE /api/issues/{id}` require the reporter's own
  issue in `SUBMITTED`; withdrawal calls `AssignmentManager.removeByIssue` after
  `IssueManager.withdrawOwnIssue` removes the issue and its child rows.
- `POST /api/admin/administrators` forces the `ADMINISTRATOR` role and validates
  confirmation, department and clearance before `UserManager.addAdministrator`.
- `GET /api/admin/reports/{fileName}` returns UTF-8 `text/plain` with an
  attachment header; JSON remains the response type for every other endpoint.
- Catches all custom exceptions and writes documented HTTP status/JSON error.
- Calls `AIHelper` only in AI handlers and converts `AIServiceException` into a 200 response with `aiAvailable:false` plus a safe fallback message (so the rest of the UI keeps working).

### 5.3 Managers

- Own exactly one or more arrays and their counters.
- Never speak HTTP; they accept plain parameters and throw custom exceptions.
- Call `FileManager.save*` after successful mutation.
- Use `for` loops for every search and for duplicate checks inside add methods; shift-left for delete; check capacity before insert.
- Issue withdrawal uses `IssueManager.removeIssueById`, `removeHistoriesByIssue`,
  `removeFeedbackByIssue`, `removeAnalysesByIssue` and `shiftLeft` to remove the
  issue and child rows without gaps; `AssignmentManager.removeByIssue` does the
  same for assignment rows and nulls the vacated tail. No user-delete loop exists.

### 5.4 `FileManager`

- Knows the canonical file names in `docs/DATA_SCHEMA.md`.
- Encodes/decodes pipe-delimited lines with `escapeField`/`unescapeField`.
- Treats missing/empty file as empty store; skips malformed lines and logs them.
- Writes `.tmp`, backs up previous version, then `Files.move(..., REPLACE_EXISTING)`.
- Appends to `ai_log.txt` and `server.log`.

### 5.5 `AIHelper`, `ReportGenerator`, `InputValidator`

- `AIHelper`: sole HTTP connection to AI provider; manual JSON; throws `AIServiceException`.
- `ReportGenerator`: loops arrays to compute counts, formats fixed-width text and writes report files through a temporary file. It supports `issues`, `analytics` and `ai-summary` reports, finds a free D-14 timestamp so rapid repeats do not overwrite, lists reports with `File.list()`/`String[]`, and reuses the existing `CAMPUS_SUMMARY` feature through `AIHelper` for the advisory narrative. `readReport(String)` rejects blank, traversal (`..`, `/`, `\`) and unlisted names by checking `listReports()` first. It returns a safe fallback narrative when the AI service is unavailable and logs the reply or fallback once.
- `InputValidator`: pure functions; throws `ValidationException`; knows category/status/priority whitelists.

### 5.6 Frontend presentation layer

- `frontend/js/api.js` supplies the shared `fetch` wrapper, including `deleteJson`
  for withdrawal and `getText` for the report attachment.
- `frontend/js/student.js` with `student-issue-detail.html` renders Edit report
  and Withdraw report controls only while the issue is `SUBMITTED`; withdrawal
  requires confirmation and `student-issues.html` shows “Report withdrawn.”
  after `?withdrawn=1`.
- `frontend/js/admin.js` with `admin-staff.html` renders the Create administrator
  form, and with `admin-reports.html` renders the Download button.
- The frontend never decides authorization; every new control calls a guarded
  Java endpoint and renders its response or error.

## 6. Class relationships

```
User (abstract)
├── Student
├── MaintenanceStaff
└── Administrator

UserManager ----owns--> User[] (Student | MaintenanceStaff | Administrator)
IssueManager --owns--> CampusIssue[], IssueHistory[], Feedback[], AIAnalysis[]
AssignmentManager --owns--> MaintenanceRecord[]
SessionManager --owns--> Session[]
IssueManager --references--> User (via IDs only, no object graph cycles)
AssignmentManager --references--> CampusIssue + User (via IDs)

ApiRouter --> SessionManager, UserManager, IssueManager, AssignmentManager,
             ReportGenerator, InputValidator, AIHelper, FileManager
Main --> AppConfig, ApiRouter, all managers
FileManager <-- all managers, ReportGenerator, AIHelper (for ai_log.txt)
AIHelper --> AppConfig (key/endpoint/model)
```

Associations between records use string IDs (`reporterId`, `staffId`, `issueId`) rather than object references. This keeps loading simple, avoids cycles, and works naturally with arrays.

## 7. Inheritance hierarchy and polymorphism

```java
public abstract class User {
    private String userId;
    private String fullName;
    private String email;
    private String passwordHash;
    private String salt;
    private String role;
    private boolean active;

    public abstract String getDashboardRoute();
    public abstract String getPermissions();
    public abstract String describeRole();
}
```

| Method | `Student` | `MaintenanceStaff` | `Administrator` |
|---|---|---|---|
| `getDashboardRoute()` | `/student-dashboard.html` | `/staff-dashboard.html` | `/admin-dashboard.html` |
| `getPermissions()` | `ISSUE_SUBMIT, ISSUE_VIEW_OWN, FEEDBACK_SUBMIT` | `ISSUE_VIEW_ASSIGNED, ISSUE_PROGRESS, ISSUE_RESOLVE` | `USER_MANAGE, ISSUE_MANAGE, REPORT_GENERATE, AI_VIEW` |
| `describeRole()` | “Reports and tracks campus issues.” | “Handles assigned maintenance work.” | “Oversees users, issues and reports.” |

Runtime polymorphism demonstration in `ApiRouter` after login:

```java
User current = userManager.findByEmail(email);   // actual object is a subclass
String route = current.getDashboardRoute();      // dynamic dispatch
String permissions = current.getPermissions();
```

## 8. AI integration flow

1. Frontend calls an AI endpoint (e.g., `POST /api/ai/category`) with issue text.
2. `ApiRouter` authenticates, authorizes and checks the per-session AI limit (D-09).
3. Router builds a bounded prompt string; never includes passwords/tokens/full profiles.
4. Router calls exactly `AIHelper.ask(prompt)`.
5. `AIHelper`:
   - Reads key/endpoint/model from `AppConfig` (`config.txt`). Blank key → `AIServiceException`.
   - Builds JSON body with `StringBuilder` and escapes the prompt using `String.replace`.
   - Opens `HttpURLConnection`, sets `POST`, `Content-Type`, `Authorization`, timeouts.
   - Reads the stream as UTF-8 text. Non-2xx or unreadable → `AIServiceException`.
   - Extracts reply text with `indexOf`/`substring`, trying `"text"`, `"content"`, `"output"`, `"choices"` then raw body; empty result → `AIServiceException`.
6. Router receives text, calls `FileManager.appendAiLog(...)` and `IssueManager.addAnalysis(...)`.
7. Response to browser: `{ "aiAvailable": true, "reply": "...", "advisory": true }`.
8. On `AIServiceException`: log fallback, return `{ "aiAvailable": false, "reply": "", "fallbackMessage": "AI assistance is temporarily unavailable. You can continue without it.", "advisory": true }` with HTTP 200. No other feature is affected.

## 9. HTTP communication

- Base URL: `http://localhost:8080` (D-08).
- Static context `/` maps to `frontend/`; unknown static path returns `404.html` or plain 404.
- API context `/api` maps to `ApiRouter`.
- Requests: JSON body, `Content-Type: application/json; charset=utf-8`.
- Responses: same content type; success `200`/`201`; errors `400/401/403/404/409/413/500`.
- Auth header: `Authorization: Bearer <token>`; token from `POST /api/auth/login`.
- Added guarded endpoints: `PUT`/`DELETE /api/issues/{id}`,
  `POST /api/admin/administrators` and `GET /api/admin/reports/{fileName}`.
  The first two are student-owned and only valid while status is `SUBMITTED`;
  the last two are admin-only.
- Download responses are UTF-8 `text/plain` with `Content-Disposition: attachment`,
  `X-Content-Type-Options: nosniff` and `Cache-Control: no-store`; all other API
  responses use the JSON envelope.
- Full endpoint contract: `docs/API_SPEC.md`.

## 10. File persistence

| Store | Owner | File | Counter |
|---|---|---|---|
| Users | `UserManager` | `data/users.txt` | `userCount` |
| Issues | `IssueManager` | `data/issues.txt` | `issueCount` |
| History | `IssueManager` | `data/history.txt` | `historyCount` |
| Feedback | `IssueManager` | `data/feedback.txt` | `feedbackCount` |
| AI analyses | `IssueManager` | `data/ai_analysis.txt` | `analysisCount` |
| Assignments | `AssignmentManager` | `data/assignments.txt` | `recordCount` |
| Sessions | `SessionManager` | not persisted (D-13) | `sessionCount` |

Load order at startup: users → issues → assignments → history → feedback → AI analyses. Referential checks skip orphaned records and log warnings. Save order after mutation mirrors load order for the affected store. Withdrawal is a cascade deletion across issue, history, feedback, AI analysis and assignment stores using shift-left loops followed by saves for the affected files; it creates no new status and no new store. Report download reads an existing `reports/*.txt` file only and makes no persistence change. Formats and escaping: `docs/DATA_SCHEMA.md`.

## 11. Runtime environments

| Environment | Purpose | Notes |
|---|---|---|
| Development | VS Code + JDK 17, `javac` + `java` from terminal | NetBeans-compatible project without build tool |
| Evaluation | Same JDK, `config.txt` with evaluator key or blank key fallback | No network required for non-AI features |
| Demo/console | `--console` flag | `Scanner` menu for FOP evidence only |

Both Windows and macOS/Linux paths use `Paths.get(dataDir, fileName)`, not hardcoded separators.

## 12. Architecture decisions

- **Single process** keeps launch simple for evaluators (D-17).
- **Flat ID references** avoid object-graph reload complexity.
- **Router centralises security** so no handler can forget authorization.
- **Managers remain HTTP-agnostic** for readability and unit testing.
- **AI adapter isolated** so provider change touches one class plus config.
- **Arrays with counters** are non-negotiable and are documented in `AGENTS.md` §7.
- **No caching layer**: state lives in arrays and is flushed to text files after each mutation.

### 12.1 Implementation-derived architecture notes (2026-11-30)

These notes record behavior implemented and tested during gap closure. They are
not new decisions and do not change D-01–D-22.

- **No `WITHDRAWN` status**: withdrawal is deletion of the whole issue; the seven
  statuses in `docs/DATA_SCHEMA.md` remain unchanged. Edit/withdraw are limited
  to the reporter while the issue is `SUBMITTED`.
- **Cascade deletion stays array-based**: issue, history, feedback and analysis
  rows shift left inside their arrays; `AssignmentManager.removeByIssue` shifts
  assignment rows left and nulls the vacated tail.
- **Authenticated whitelist download**: `GET /api/admin/reports/{fileName}`
  requires an admin bearer session and accepts only names already returned by
  `listReports()`; traversal and unlisted names are rejected before any read.
- **Verification**: 78 PASS / 0 FAIL in
  `docs/evidence/2026-11-30_full_api_output.txt`; clean Java 17 compile, seven
  `node --check` passes and zero forbidden collections in
  `docs/evidence/2026-11-30_static_gaps_output.txt`. No public deployment exists
  (D-22 remains cancelled).

## 13. Traceability to FOP report

| FOP Part B section | Architecture input |
|---|---|
| §2.1 Class diagram | Section 4 and 6 of this document |
| §2.2 Class descriptions | Section 4 table |
| §2.3 Inheritance/polymorphism | Section 7 |
| §2.4 Data files | Section 10 + `docs/DATA_SCHEMA.md` (including cascade deletion) |
| §3.1 Arrays | Section 10 + `AGENTS.md` §7 |
| §3.5 Frontend/backend connection | Sections 2, 5.6 and 9 |
| §3.6 AI feature | Section 8 |
