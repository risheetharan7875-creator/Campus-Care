# PROJECT_AUDIT_REPORT.md — CampusCare initial project audit

**Audit date:** 2026-11-28  
**Audit phase:** Phase 2 — initial audit after Phase 1 read-only inspection  
**Repository state:** `main` at `5512f7f docs: record Gemini as approved AI provider for D-06`; working tree clean before this report was created.

> **2026-11-30 update:** this is a historical Phase 2 audit; the findings below remain the
> Phase 2/3 record and are not rewritten as if they had always been true. Later work fixed the
> student profile GUI gap, hardened malformed query handling and closed the four formerly
> deferred gaps: student edit/withdraw of own `SUBMITTED` reports, administrator account
> creation, authenticated report download, and application-record delete/shift-left loops.
> Current evidence: `TEST_REPORT.md` §9, `docs/evidence/2026-11-30_full_api_output.txt`
> (78 PASS / 0 FAIL), `docs/evidence/2026-11-30_gap_gui_output.txt`,
> `docs/evidence/2026-11-30_static_gaps_output.txt` and
> `docs/evidence/2026-11-30_console_output.txt`. Fresh real Gemini success is **not** claimed
> in this engagement; the earlier redacted 21/21 evidence remains historical. All
> public-deployment sections below are historical only: public deployment was cancelled and
> removed from the plan on 2026-11-30; no deployment step is active or planned.

## 1. Scope and method

This report was produced by inspecting the actual repository, not by assuming the design from documentation. The inspection covered:

- All 28 Java source files under `src/main/java/campuscare/`.
- All 20 HTML pages, 7 JavaScript files and `frontend/css/styles.css`.
- `config.txt` structure and `config.example.txt`; the real API key value was not printed or reproduced.
- `.gitignore`, Git status and tracked-file list.
- All text files under `data/` and `reports/`; password hashes and salts were not reproduced.
- Root and `docs/` documentation.
- Existing evidence files under `docs/evidence/`.
- `tools/verify-real-ai.ps1`.
- Static `node --check` of the seven JavaScript files.

Phase 1 was read-only. No application source, frontend, configuration, data or report file was changed before this audit report was created. The application was not restarted, no live browser session was opened, and no new provider API call was made during Phase 1. Existing test evidence was read but not re-executed; actual re-testing is Phase 4.

## 2. Overall condition

CampusCare is a substantial, working local Java course project. It already has:

- A one-process Java HTTP server serving both the GUI and API.
- 28 Java classes, well above the minimum of 10 meaningful classes.
- A genuine `Scanner` diagnostic console mode wired into `Main`.
- Plain Java arrays plus explicit `int` counters for every application object store.
- UTF-8 `.txt` persistence, backup files and restart loading.
- Three roles with backend-enforced authorization and ownership checks.
- A full issue lifecycle, staff workflow, feedback, analytics and reports.
- Six advisory AI features behind a single `AIHelper`.
- Extensive local HTTP/console/browser evidence with zero recorded failures.
- Redacted real-provider Gemini success evidence.

The main gap between the current repository and the requested end state is **public deployment readiness**. The code currently binds only to `127.0.0.1`, depends on the working directory for `config.txt`, `frontend/`, `data/` and `reports/`, has no `PORT` environment support, no container/process definition, and no plan for persistent `.txt` storage on a free host.

**2026-11-30 status note:** this deployment finding is historical only. Public deployment was cancelled and removed from the plan; the project is local-only. The four functional gaps closed since this audit are listed in §21.

## 3. Current architecture

| Layer | Actual implementation |
|---|---|
| Backend | Java 17, built-in `com.sun.net.httpserver.HttpServer`; no Spring, Maven or Gradle. |
| Frontend | Vanilla HTML5, CSS3 and JavaScript; no framework or CDN frontend library. |
| Process model | One Java process serves static files from `frontend/` and API requests under `/api`. |
| Server bind | `Main.java:41` sets `LOCAL_HOST = "127.0.0.1"`; `Main.java:150-151` binds `HttpServer` to that host and `config.getServerPort()`. Default port is 8080 (`AppConfig.java:19`). |
| Static routing | `Main.java:152-154` registers `/` to `StaticFileHandler`; `/api` is registered to `ApiRouter`; longer-prefix matching gives `/api` priority. |
| API dispatch | `ApiRouter.route` at `ApiRouter.java:156-212` dispatches exact and prefix paths to role-specific handlers. |
| Persistence | Plain `.txt` files in `data/`; reports in `reports/`. UTF-8, pipe-delimited, escaped fields. |
| Object storage | Plain arrays plus separate counters; no prohibited Java Collections found. |
| AI | `AIHelper.ask(String prompt)` is the only AI HTTP gateway; uses `HttpURLConnection`, manual JSON building/parsing and config-based credentials. |
| Security | PBKDF2WithHmacSHA256 password hashing with per-user salt, random bearer sessions, role guards and ownership checks in Java. |
| Configuration | `config.txt` in process working directory; `config.example.txt` is tracked. Keys: `apiKey`, `aiEndpoint`, `aiModel`, `serverPort`, `dataDir`, `requestTimeoutMs`. |
| HTTPS | Not implemented in Java. A hosting reverse proxy would need to terminate TLS. |
| Environment variables | None are read by the application. There is no `PORT` or `DATADIR` override. |

### How frontend and backend communicate

All frontend API calls are root-relative (`/api/...`) and use `fetch` through `frontend/js/api.js`. A bearer token is stored in `localStorage` under `campuscare.token` and attached as `Authorization: Bearer <token>`. No `localhost` or `127.0.0.1` literal exists in any frontend file, so same-origin deployment is possible. Direct opening of HTML files from disk will not work because `/api/*` requires the Java server.

## 4. Existing features

### Student

- Self-registration and forced `STUDENT` role.
- Login/logout through `/api/auth/login` and `/api/auth/logout`.
- Backend profile read/update exists at `/api/profile`, but there is no frontend profile screen. *(Now closed on 2026-11-30: `frontend/profile.html`.)*
- Submit issue, view own issues, filter by keyword/category/status.
- View issue detail, history and stored AI analyses.
- Submit feedback when an issue is `RESOLVED` or `CLOSED`.
- Advisory AI: category suggestion and issue/draft summary.
- Editing or withdrawing eligible reports is **not implemented**. *(Now closed on 2026-11-30: `PUT`/`DELETE /api/issues/{id}` plus detail-page controls; see §21.)*

### Maintenance staff

- Login/logout.
- View only issues assigned to the signed-in staff member.
- Accept and decline assignments; decline requires a reason.
- Update progress note, record maintenance action, add resolution remarks and resolve.
- View completed work history.
- Advisory AI summary for an assigned issue.

### Administrator

- Login/logout.
- View, filter and search all issues.
- Review complaints, set final priority, assign/reassign active staff and apply permitted status transitions.
- Create maintenance staff accounts; activate/deactivate users and staff.
- There is no API or UI to create administrator accounts after initial seeding. *(Now closed on 2026-11-30: `POST /api/admin/administrators` and an admin-staff.html form; see §21.)*
- View analytics and all feedback.
- Generate `issues`, `analytics` and `ai-summary` `.txt` reports; list saved report files. No download endpoint exists. *(Now closed on 2026-11-30: authenticated `GET /api/admin/reports/{fileName}` and a Download button; see §21.)*
- Advisory AI: priority, duplicates, insights, campus summary and full analysis history.

### Shared frontend

- 20 HTML files in total: public landing/login/register plus 17 protected role pages.
- Shared app shell, sidebar navigation, mobile drawer, route guard, alerts, skeletons, tables, modals and AI result cards.
- Responsive CSS with tablet and mobile breakpoints.
- All seven JavaScript files passed read-only `node --check`.

## 5. Existing Java classes

There are 28 Java source files.

### Core — 6 classes

| Class | Responsibility |
|---|---|
| `Main` | Entry point, config load, optional `--console` mode, manager wiring, HTTP server and static file handler. |
| `ApiRouter` | All API routing, request parsing, role/session guards, AI handlers and JSON responses. |
| `AIHelper` | Sole AI HTTP gateway; request building, response extraction and `AIServiceException`. |
| `AppConfig` | Reads `config.txt` from the working directory and exposes typed configuration. |
| `JsonUtil` | Manual flat JSON parsing, quoting and object/array construction. |
| `SecurityUtil` | PBKDF2 hashing, salt generation, password verification and token generation. |

### Exceptions — 5 classes

`ValidationException`, `StorageException`, `NotFoundException`, `AuthorizationException` and `AIServiceException`; all are checked exceptions with `serialVersionUID`.

### Models — 10 classes

`User` is abstract and has three concrete subclasses: `Student`, `MaintenanceStaff` and `Administrator`. The remaining models are `CampusIssue`, `Feedback`, `IssueHistory`, `MaintenanceRecord`, `AIAnalysis` and `Session`. Several models use `final` identity fields; history and analysis records are immutable.

### Managers — 5 classes

`UserManager`, `IssueManager`, `AssignmentManager`, `SessionManager` and `FileManager`.

### Services — 2 classes

`InputValidator` enforces fixed value sets, field rules and the status transition table. `ReportGenerator` computes analytics and writes reports.

## 6. Object stores and persistence

| Store | Array/counter | Capacity | Notes |
|---|---|---:|---|
| Users | `User[] users`, `userCount` | 200 | Duplicate ID and email checks on create; no user delete method. |
| Issues | `CampusIssue[] issues`, `issueCount` | 500 | Add/search/update loops; no issue delete method. |
| History | `IssueHistory[] history`, `historyCount` | 2000 | Append-only. |
| Feedback | `Feedback[] feedback`, `feedbackCount` | 500 | Append-only; one feedback per issue. |
| AI analyses | `AIAnalysis[] analyses`, `analysisCount` | 1000 | Append-only. |
| Assignments | `MaintenanceRecord[] records`, `recordCount` | 500 | Add/search/update loops; no delete method. |
| Sessions | `Session[] sessions`, `sessionCount` | 50 | Runtime only, not persisted; shift-left delete implemented. |

No `ArrayList`, `LinkedList`, `HashMap`, `HashSet`, `Vector`, `Stack`, `Queue`, `Map`, `List` or other prohibited collection was found in `src/main/java`. Allowed non-collection APIs include `StringBuilder`, `SecureRandom`, `LocalDateTime`, `Scanner`, `Locale`, `String[]` from `split()` and `File.list()`.

Persistence mechanisms found:

- `FileManager.readLines` handles a missing file by logging INFO and returning an empty `String[]`.
- Corrupt lines are skipped with WARN and loading continues.
- `FileManager.saveLines` writes `<file>.tmp`, backs up the existing target and uses atomic `Files.move(..., REPLACE_EXISTING)`.
- Backups are stored in `data/backup/` and pruned to the newest five per file.
- Save-after-mutation is present across user, issue, assignment, feedback and analysis operations.
- Reports use the same temp-file and atomic-move pattern.

Local runtime data currently contains 5 users, 13 issues, 25 history rows, 2 assignments, 2 feedback rows, 0 stored analyses and 2 AI log lines. Existing reports and runtime data are Git-ignored.

## 7. API structure

Public endpoints:

- `GET /api/health`
- `POST /api/auth/register`
- `POST /api/auth/login`

Session-guarded general endpoints:

- `POST /api/auth/logout`
- `GET /api/auth/me`
- `GET/PUT /api/profile`

Student/issue endpoints:

- `POST /api/issues`
- `GET /api/issues/mine`
- `GET /api/issues/{id}`
- `GET /api/issues/{id}/history`
- `GET /api/issues/{id}/ai`
- `POST /api/issues/{id}/feedback`

Staff endpoints:

- `GET /api/staff/issues`
- `GET /api/staff/work-history`
- `GET /api/staff/issues/{id}`
- `POST /api/staff/issues/{id}/accept`
- `POST /api/staff/issues/{id}/decline`
- `PUT /api/staff/issues/{id}/progress`
- `POST /api/staff/issues/{id}/actions`
- `POST /api/staff/issues/{id}/resolve`

Administrator endpoints:

- `GET /api/admin/analytics`
- `GET/POST /api/admin/reports`
- `GET /api/admin/feedback`
- `GET/POST /api/admin/users`
- `PUT /api/admin/users/{id}/status`
- `GET /api/admin/users`
- `GET /api/admin/issues`
- `GET /api/admin/issues/{id}`
- `PUT /api/admin/issues/{id}/priority`
- `POST /api/admin/issues/{id}/assign`
- `PUT /api/admin/issues/{id}/status`
- `GET /api/admin/ai/history`

AI endpoints:

- `POST /api/ai/category` — student/administrator
- `POST /api/ai/priority` — administrator
- `POST /api/ai/summary` — all three roles
- `POST /api/ai/duplicates` — administrator
- `POST /api/ai/insights` — administrator
- `POST /api/ai/campus-summary` — administrator

All protected endpoints resolve a bearer session through `ApiRouter.requireSession` at `ApiRouter.java:1619-1635`; the linked user must still exist and be active.

**2026-11-30 status note:** the endpoint lists above are the Phase 2 snapshot. Added later:
`PUT`/`DELETE /api/issues/{id}` (owner's `SUBMITTED` reports), `POST /api/admin/administrators`
(admin-only) and `GET /api/admin/reports/{fileName}` (admin bearer token). See §21 and the
current API specification in `docs/API_SPEC.md`.

## 8. AI integration

`AIHelper.ask(String prompt)` is declared at `AIHelper.java:53` with signature `public String ask(String prompt) throws AIServiceException`.

Actual implementation:

- Reads `apiKey`, `aiEndpoint` and `aiModel` from `AppConfig`.
- Rejects blank key/endpoint/model/prompt.
- Restricts the endpoint to HTTP/HTTPS.
- Sends `POST` with `Content-Type: application/json; charset=UTF-8`, `Accept: application/json` and `Authorization: Bearer <key>`.
- Builds the OpenAI-compatible body with `JsonUtil.quote`: `model` plus `messages[{role:user,content:prompt}]`.
- Reads a bounded UTF-8 response.
- Extracts text from `text`, `content`, `output`, `choices` or raw body using `String` operations.
- Throws `AIServiceException` for bad URL, non-2xx status, empty body, unreadable body or no extractable text.
- Disconnects the `HttpURLConnection` in `finally`.
- Caps the reply at 2000 characters.

Callers:

- `ApiRouter.handleAi` calls `aiHelper.ask` once per AI request, stores an `AIAnalysis`, logs `OK`, or logs `FALLBACK` and returns HTTP 200 with `aiAvailable:false`.
- `ReportGenerator.buildAdvisory` uses the same helper for `ai-summary` reports and stores/logs only successful analyses.
- No other class opens an AI HTTP connection.

The documented non-secret configuration is Gemini free tier with endpoint `https://generativelanguage.googleapis.com/v1beta/openai/chat/completions` and model `gemini-3.5-flash-lite`. The request/authentication/response shape in the source is consistent with an OpenAI-compatible chat-completions endpoint. Existing redacted evidence records 21/21 passing checks for a real provider run. Live provider re-testing is reserved for Phase 4.

## 9. Build and startup instructions from the repository

No Maven or Gradle build exists. The documented build command is:

```powershell
javac --release 17 -Xlint:all -d build (Get-ChildItem -Recurse -Filter *.java src\main\java | ForEach-Object { $_.FullName })
```

Documented startup commands:

```powershell
java -cp build campuscare.Main
java -cp build campuscare.Main --console
```

Local GUI URL:

```text
http://localhost:8080/
```

The application assumes it is launched from the repository root because `config.txt`, `frontend/`, `data/` and `reports/` are resolved relative to the working directory.

## 10. Console menu

The Scanner menu is genuinely functional, not dead code:

- `Main.java:61-64` branches to console mode when `--console` is present in `args`.
- `Main.runConsole` at `Main.java:181-224` creates `FileManager`, `UserManager`, `IssueManager` and `SessionManager`, loads users and issues, and opens `new Scanner(System.in, StandardCharsets.UTF_8)`.
- Menu options show configuration, print launch instructions, sign in, show the current user, list visible issues and sign out.
- Existing evidence includes `docs/evidence/P3_console_output.txt`.

The console mode is diagnostic only: it does not implement issue submission, assignment, AI or reports.

## 11. Existing evidence

| Evidence file | Recorded result |
|---|---|
| `P2_harness_output.txt` | `TOTAL PASSED=30 FAILED=0` |
| `P3_http_output.txt` | `TOTAL PASSED=35 FAILED=0` |
| `P4_http_output.txt` | `TOTAL PASSED=50 FAILED=0` |
| `P5_ai_extract_output.txt` | `TOTAL PASSED=9 FAILED=0` |
| `P5_fallback_output.txt` | `TOTAL PASSED=25 FAILED=0` |
| `P5_fault_output.txt` | `TOTAL PASSED=7 FAILED=0` |
| `P5_provider_fault_output.txt` | `TOTAL PASSED=7 FAILED=0` |
| `P5_success_output.txt` | `TOTAL PASSED=15 FAILED=0` |
| `P6_http_output.txt` | `TOTAL PASSED=31 FAILED=0` |
| `P7_http_output.txt` | `P7 HTTP checks passed: 50 / 50` |
| `P7_final_gates_output.txt` | `FINAL RESULT: PASS` |
| `P8_real_ai_output.txt` | `TOTAL PASSED=21 FAILED=0`; `FINAL RESULT: PASS` |

These results were produced before this audit. Phase 4 will re-run the appropriate checks and record only results actually executed in this engagement.

## 12. Requirements satisfied at source level

- Java 17 backend with no external runtime dependency.
- Built-in `HttpServer`, vanilla frontend and one-process serving model.
- At least 10 meaningful Java classes: 28 present.
- Genuine `Scanner` console mode.
- Plain arrays plus explicit counters for all object stores.
- Add/search/update loops present; shift-left delete present for sessions.
- No prohibited Java Collections in application record storage.
- `.txt` persistence, restart loading, backups, atomic writes and corrupt-line skipping.
- Reports written to `.txt`.
- PBKDF2 password hashing with per-user salt.
- Backend role guards, ownership checks and transition validation.
- Single `AIHelper` gateway with `HttpURLConnection` and custom exception fallback.
- AI advisory flag; administrator decisions remain authoritative.
- Three-role GUI and responsive styling.
- No real key in tracked source, docs or tools; `config.txt` ignored.

## 13. Missing or partially missing requirements

1. **Public deployment** — no deployment configuration, public URL, `PORT` support or non-loopback binding.
2. **Persistent cloud `.txt` storage** — current `data/` and `reports/` are local working-directory paths; no cloud persistence mechanism exists.
3. **Environment-based secrets** — the application reads only `config.txt`; no hosting-secret/environment-variable path exists.
4. **Student edit/withdraw** — no endpoint or UI to edit or withdraw an eligible report.
5. **Profile UI** — backend profile endpoints exist but no frontend page calls them.
6. **Administrator account creation** — only staff creation is exposed; no endpoint/UI creates another administrator.
7. **Report download** — filenames are listed in the UI, but no download endpoint exists.
8. **Delete loops for application objects** — only sessions have shift-left deletion; the documented user/issue delete behavior is not implemented.
9. **Live production provider verification** — existing real-provider evidence is valid local evidence, but no public deployment has been tested.
10. **Public documentation** — README and deployment guide still describe local/evaluation setup rather than a hosted URL.

**2026-11-30 status note:** items 4, 6, 7 and the application-record portion of item 8 are
now closed and retested (see §21 and the evidence cited at the top of this report). Item 5
(profile UI) was closed earlier on 2026-11-30. Items 1–3 and 9–10 are historical
public-deployment observations only; deployment was cancelled and removed from the plan.

## 14. Potential bugs found by source inspection

These are initial findings to verify in Phase 4; none has been marked as reproduced by an executed test in this audit.

| Priority | Finding | Source location |
|---|---|---|
| High | AI analysis `issueId` comes from the request body and is not checked with `canAccessIssue`; an allowed role may attach an analysis to another user's issue. | `ApiRouter.java:928`, `:985-987`, `:1021-1028`, `:1580-1588` |
| High | `AssignmentManager.assign` saves a `REASSIGNED` record before the staff-limit check and new record creation; a failure can leave stale assignment state. | `AssignmentManager.java:116-136` |
| High | Admin status endpoint can move `IN_PROGRESS → ASSIGNED` or `RESOLVED → IN_PROGRESS` without creating/updating a `MaintenanceRecord`. | `IssueManager.java:104-124`, `:166-183`; `ApiRouter.java:679-699` |
| Medium | AI endpoint consumes rate-limit quota before body/prompt validation. | `ApiRouter.java:917-927` |
| Medium | `AIServiceException` fallback can be replaced by HTTP 503 if `appendAiLog` or `addAnalysis` throws `StorageException`. | `ApiRouter.java:930-949` |
| Medium | Registered password with leading/trailing spaces is hashed trimmed but login verifies the raw value, making exact login impossible. | `InputValidator.java:158-166`, `:213-215`; `ApiRouter.java:301`, `:1677-1680` |
| Medium | Malformed query escape such as `%` reaches the generic 500 handler instead of returning 400. | `ApiRouter.java:726-738`; `frontend/js/app.js:92-95` |
| Medium | Duplicate emails already present in `users.txt` are loaded without rejection. | `UserManager.java:41-60` |
| Medium | Dashboard/feedback API failures can leave a skeleton visible because controllers call `fail()` without replacing `#page-content`. | `student.js:64-66`; `staff.js:57-59`; `admin.js:88-90`, `:787-789` |
| Medium | A non-401 `/api/auth/me` failure calls `setAlert()` before `renderShell()` creates `#page-alerts`, leaving a blank page. | `app.js:550-577`, `:128-137` |
| Low | Staff creation form lacks a specialty error span and sets `maxConcurrent` max to 5 while backend allows 10. | `admin.js:371-374`, `:444-497`; `UserManager.java:112-123` |
| Low | Javadoc link points to `campuscare.service.AIHelper`; actual class is `campuscare.AIHelper`. | `JsonUtil.java:7` |
| Low | `config.example.txt` says blank key tests fallback but ships `YOUR_API_KEY_HERE`, which is non-blank. | `config.example.txt:3-5` |
| Low | Missing favicon will produce a browser 404; no CSP/HSTS/CORS headers are set. | `Main.java`, `ApiRouter.java` |

## 15. Security concerns

Well implemented:

- PBKDF2WithHmacSHA256 with 120,000 iterations, 16-byte salt and 32-byte hash.
- Constant-time password comparison using `MessageDigest.isEqual`.
- 32-hex-character random session tokens; 30-minute inactivity expiry; sessions invalid on restart.
- Backend session, role and ownership checks; no frontend authorization decision controls data access.
- Generic error messages; stack traces, file paths and provider details are not returned.
- Static path traversal guard rejects `..` and `\`.
- Report type whitelist and filename path-character rejection.
- `config.txt`, `data/`, `reports/` and `build/` are Git-ignored.
- No real key pattern was found in tracked files.
- Frontend escapes backend-derived text before `innerHTML` insertion.

Needs attention before public deployment:

- Loopback-only bind means the public host cannot reach the app until host/port support is changed.
- No HTTPS in process; TLS must be terminated by the hosting platform.
- Bearer tokens are in `localStorage`, readable by scripts on the origin; no CSP is configured.
- No CORS, HSTS, Referrer-Policy or Cache-Control headers.
- AI key currently comes from `config.txt`; a host secret/environment mechanism is required.
- Fictional test credentials are documented in `docs/TEST_PLAN.md` and the verification harness. They are not real credentials, but they should not be used on a public deployment.
- The AI-analysis ownership gap above needs reproduction and likely a backend guard.
- Public administrative routes are protected by role checks, but anyone can reach the login page; production seed accounts must be controlled.

## 16. Deployment blockers

1. **Loopback bind:** `Main.java:41`, `:150-151` binds to `127.0.0.1`. A PaaS container must usually bind `0.0.0.0` and the provider-assigned `PORT`.
2. **No environment configuration:** no `System.getenv` call exists; `PORT`, secrets and data directory cannot be supplied by a host.
3. **Working-directory coupling:** `config.txt`, `frontend/`, `data/` and `reports/` are relative paths.
4. **No runtime definition:** no `Dockerfile`, `.dockerignore`, `Procfile`, manifest, start script or CI workflow exists.
5. **Text persistence on ephemeral storage:** free PaaS filesystems are commonly ephemeral; `.txt` data must not depend on an ephemeral container filesystem.
6. **HTTPS:** the Java process does not terminate TLS; the selected host must provide HTTPS.
7. **Production API URL:** frontend uses same-origin root-relative paths, which is good, but production configuration and documentation are absent.
8. **Public seed data:** current local data is fictional test data; a clean, controlled production seed strategy is needed.
9. **Provider key handling:** the AI key must be injected as a protected host secret, never committed or placed in frontend source.
10. **Single-threaded server:** the built-in `HttpServer` uses its default executor; a slow AI call can block other requests. Not a deployment blocker by itself, but it affects public responsiveness.
11. **Documentation drift:** `ARCHITECTURE.md` lists some old frontend filenames and `docs/README.md` references placeholder screenshot paths; these should be corrected before public release.
12. **No public verification:** no public URL exists, so Phase 9 cannot be performed yet.

## 17. Initial conclusion

The existing application is a complete local implementation with strong evidence and no evidence of committed secrets. It is suitable as a basis for public deployment without architectural redesign. The smallest safe path is to add deployment-only configuration support around the existing Java process, preserve the array/`.txt` model, and select a free host only after confirming that both the Java backend and persistent text storage are genuinely supported on the free plan.

The next phase is **Phase 3: verify all hackathon and functional requirements individually**, followed by actual build/HTTP/browser/persistence/AI tests in Phase 4. No requirement will be marked PASS in the final test report without an executed test or a clearly cited, re-run evidence artifact.

## 18. Phase 3 — requirement-by-requirement source verification

The statuses below are **source-level verification results only**. They state what the actual code implements at the Phase 3 snapshot. Runtime PASS/FAIL will be assigned in `TEST_REPORT.md` only after Phase 4 executes suitable tests. Rows annotated **now closed on 2026-11-30** retain the original finding and record the later implemented, tested state; the 2026-11-30 API/state evidence is `docs/evidence/2026-11-30_full_api_output.txt` (78 PASS / 0 FAIL).

### 18.1 Java syllabus topics

| Topic | Actual source evidence | Source status |
|---|---|---|
| Java fundamentals | Named constants in `FileManager.java:26-58`, `SessionManager.java:19-28`, `AppConfig.java:18-19`; ID formatting in `UserManager.java:376-391`, `IssueManager.java:700-708`; arithmetic counts in `ReportGenerator.java:376-412`. | Verified |
| Flow of structure | `switch` in `AppConfig.java:81-104` and `JsonUtil.java:27-46`; routing chains in `ApiRouter.java:156-212`; search loops in all managers; `while` loops in `SessionManager.java:45-59` and `ReportGenerator.java:178-181`; console menu loop in `Main.java:201-210`. | Verified |
| Arrays | Seven object arrays plus counters in `UserManager.java:26-27`, `IssueManager.java:37-45`, `AssignmentManager.java:35-36`, `SessionManager.java:33-34`; add/search loops in each manager. | Verified |
| File input/output | `FileManager.readLines` `:85-107`, `saveLines` `:116-139`, `appendLine` `:148-157`, `backup` `:325-335`, `pruneBackups` `:342-375`; `ReportGenerator.writeReport` `:350-365`. | Verified |
| Classes | Ten models, five managers, two services, five exceptions, six core classes; 28 Java files total. | Verified |
| Java methods | `AIHelper.ask` `AIHelper.java:53-113`; `InputValidator.requireLength` `:158-166`; `FileManager.splitFields` `:260-288`; `ReportGenerator.computeAnalytics` `:98-106`; many manager CRUD/search helpers. | Verified |
| Inheritance and polymorphism | Abstract `User` `User.java:10-113`; `Student.java:50-63`, `MaintenanceStaff.java:50-63`, `Administrator.java:50-63` override `getDashboardRoute`, `getPermissions`, `describeRole`; base-type `User[]` dispatch in `ApiRouter.java:1658-1667`, `:709-717`; `instanceof` in `UserManager.java:285-297`, `:353-365`. | Verified |
| Exception handling | Five custom checked exceptions; throws in validators/managers/`AIHelper`; catches and JSON error mapping in `ApiRouter.java:117-144`; AI fallback in `ApiRouter.java:940-949` and `ReportGenerator.java:230-241`. | Verified |

### 18.2 Core Java implementation requirements

| Requirement | Actual source evidence | Source status |
|---|---|---|
| At least 10 meaningful Java classes | 28 Java source files. | Verified |
| Working Scanner console menu | `Main.java:61-64` branch, `:181-247` menu, `:199` `new Scanner(...)`; evidence `P3_console_output.txt`. | Verified; runtime rerun pending |
| Ordinary arrays for records | All seven stores are arrays. | Verified |
| Separate `int` counter per array | `userCount`, `issueCount`, `historyCount`, `feedbackCount`, `analysisCount`, `recordCount`, `sessionCount`. | Verified |
| Loops for add/search/delete | Add/search loops present in all managers; shift-left delete only in `SessionManager.removeSessionAt` `:166-172`. | Historical: partially verified — application-record deletion absent; **now closed on 2026-11-30** by shift-left loops in `IssueManager` and `AssignmentManager`, verified by TC-ARR-04 (no user-delete loop) |
| No prohibited collections | No prohibited collection types found in `src/main/java`. | Verified |
| Required data saved to `.txt` | Seven data files plus append-only logs; save-after-mutation in managers. | Verified |
| Existing data loaded on restart | `Main.java:72-79` calls `loadAll()` for users, issues and assignments; `IssueManager.loadAll` `:61-66` loads four stores. | Verified; runtime rerun pending |
| Generated reports saved to files | `ReportGenerator.generate` `:117-133`, `writeReport` `:350-365`; three report types. | Verified; runtime rerun pending |
| Clear naming and indentation | PascalCase classes, camelCase methods, UPPER_SNAKE_CASE constants; 4-space style observed. | Verified by review |
| Comments on classes/key methods | Class-level Javadoc in all inspected classes; key methods documented with `@param`/`@return`/`@throws`. | Verified with minor link defect |
| Compiles and runs in standard Java IDE | Plain Java 17 layout, no external dependencies; documented `javac --release 17 -Xlint:all`. | Source compatible; actual compile pending Phase 4 |

### 18.3 AI integration requirements

| Requirement | Actual source evidence | Source status |
|---|---|---|
| Every AI request through `AIHelper` | Only `AIHelper.java` opens `HttpURLConnection`; `ApiRouter.java:931` and `ReportGenerator.java:220` call `ask`. | Verified |
| Exact signature | `AIHelper.java:53`: `public String ask(String prompt) throws AIServiceException`. | Verified |
| `HttpURLConnection` | `AIHelper.java:68-82`, `:184`. | Verified |
| Response read as text | Bounded UTF-8 `BufferedReader` in `AIHelper.readResponse` `:184-204`. | Verified |
| Manual JSON | `JsonUtil.quote`/`escape` and `AIHelper.extractReplyText` `:124-159`; no external JSON library. | Verified |
| Key from config | `AppConfig.read()` `:47-61`; `AIHelper` reads from config object. | Verified |
| Missing key throws `AIServiceException` | `AIHelper.java:57-59`. | Verified; runtime fallback rerun pending |
| Internet failures handled | `IOException` → `AIServiceException` in `AIHelper.java:104-107`. | Verified; runtime rerun pending |
| Invalid responses handled | Non-2xx, empty body and no extractable text throw in `AIHelper.java:90-103`, `:124-159`. | Verified; runtime rerun pending |
| Failure does not crash app | `ApiRouter.java:940-949` returns fallback JSON; `ReportGenerator.java:230-241` returns narrative. | Verified with noted storage-exception risk |
| Useful fallback message | `FALLBACK_MESSAGE` at `ApiRouter.java:77-78`; `FALLBACK_NARRATIVE` at `ReportGenerator.java:59-60`. | Verified |
| Displayed replies saved in AI log | `ApiRouter.java:934`, `:941`; `ReportGenerator.java:227-228`, `:232-233`. | Verified |
| Secrets never logged | `FileManager.appendAiLog` `:169-178` logs status and reply/error only; key is not passed. | Verified by source; runtime scan pending |
| AI used meaningfully | Six advisory features plus `ai-summary` report. | Verified |
| Provider format matches code | Gemini OpenAI-compatible endpoint/model in `config.example.txt`; Bearer auth and chat-completions body in `AIHelper`. | Source-consistent; live re-test pending Phase 4 |

### 18.4 CampusCare functionality

| Role / feature | Actual source evidence | Source status |
|---|---|---|
| Student registration | `POST /api/auth/register`, role forced to `STUDENT` in `ApiRouter.java:264-286`; `UserManager.addStudent` `:74-98`. | Verified |
| Student login/logout | `ApiRouter.java:297-318`, `:327-331`. | Verified |
| View profile | `GET /api/profile` `ApiRouter.java:359-366`; no frontend caller found. | Backend verified; UI missing at audit time; **now closed on 2026-11-30** (`frontend/profile.html`) |
| Submit issue | `POST /api/issues` `ApiRouter.java:768-793`; `IssueManager.submitIssue` `:80-101`. | Verified |
| View submitted issues | `GET /api/issues/mine` `ApiRouter.java:805-853`. | Verified |
| Track status / view updates | `GET /api/issues/{id}` and `/history` `ApiRouter.java:1283-1339`. | Verified |
| Edit/withdraw eligible reports | No endpoint and no UI found at the Phase 3 snapshot. | Historical: Missing; **now closed on 2026-11-30** by `PUT`/`DELETE /api/issues/{id}`, owner and `SUBMITTED`-only Java guards, and student detail controls (TC-STU-07a/b/c) |
| Submit feedback | `POST /api/issues/{id}/feedback` `ApiRouter.java:1356-1390`. | Verified |
| Staff login/logout | Shared auth endpoints with role-based dashboard route. | Verified |
| View assigned issues | `GET /api/staff/issues` `ApiRouter.java:1414-1431`. | Verified |
| Accept/decline | `ApiRouter.java:1489-1505`. | Verified |
| Progress/actions/resolve/remarks | `ApiRouter.java:1506-1532`. | Verified |
| Admin login/logout | Shared auth endpoints. | Verified |
| View/review issues | `GET /api/admin/issues` and `/issues/{id}` `ApiRouter.java:580-647`. | Verified |
| Assign staff | `POST /api/admin/issues/{id}/assign` `ApiRouter.java:662-678`; `AssignmentManager.assign` `:99-138`. | Verified with rollback concern |
| Change priority | `PUT /api/admin/issues/{id}/priority` `ApiRouter.java:649-661`. | Verified |
| Manage users / deactivate | `GET/POST /api/admin/users` and `PUT /api/admin/users/{id}/status` `ApiRouter.java:465-547`. | Verified for staff; admin creation absent at audit time; **now closed on 2026-11-30** by admin-only `POST /api/admin/administrators` with role forced to `ADMINISTRATOR`, password confirmation, duplicate-email and clearance 1–5 validation, plus the admin-staff.html form (TC-ADM-02c) |
| Analytics | `GET /api/admin/analytics` `ApiRouter.java:1136-1146`; `ReportGenerator.computeAnalytics` `:98-106`. | Verified |
| Reports | `GET/POST /api/admin/reports` `ApiRouter.java:1165-1192`; three report types. | Verified; download endpoint absent at audit time; **now closed on 2026-11-30** by admin-token `GET /api/admin/reports/{fileName}`, `File.list()` whitelist, UTF-8 `text/plain` attachment with `nosniff`/`no-store`, traversal/missing/wrong-method rejection and a Download button (TC-ADM-09b, TC-SEC-04) |
| Recurring trends | `/api/ai/insights`, `/api/ai/campus-summary` and stored analysis history. | Verified |

### 18.5 Business rules and lifecycle

| Rule | Actual source evidence | Source status |
|---|---|---|
| Students cannot register as staff/admin | Registration role forced to `STUDENT` `ApiRouter.java:264-286`; `POST /api/admin/users` ignores client role and calls `addMaintenanceStaff` `:481-494`. | Verified |
| Unique email | Case-insensitive check in `UserManager.addStudent` `:84-86` and `findByEmail` `:189-196`. | Verified on create; loaded duplicates not rejected |
| Only admins create staff/admin | Role guard at `ApiRouter.java:414-423`; staff creation present, admin creation absent at audit time. | Historical: partially implemented; **now closed on 2026-11-30** by admin-only `POST /api/admin/administrators` (TC-ADM-02c) |
| Inactive accounts cannot log in | `ApiRouter.verify` `:1677-1683` checks `isActive`; `requireSession` also checks active `:1629-1632`. | Verified |
| Students access only own issues | `canAccessIssue` `:1580-1588`; `/api/issues/mine` filters by reporter; feedback ownership `:1375-1379`. | Verified; AI-analysis attach gap noted (fixed in Phase 5, §20) |
| Student edit/withdraw limited to own `SUBMITTED` issue | No such rule or endpoint at the Phase 3 snapshot. | **Added and verified on 2026-11-30:** Java ownership and `SUBMITTED`-only checks; no `WITHDRAWN` status; withdrawal deletes the issue and its history, feedback, AI analyses and assignment records with plain-array shift-left loops (TC-STU-07a/b/c) |
| Report download requires an administrator session | No download route at the Phase 3 snapshot. | **Added and verified on 2026-11-30:** bearer-token guard, `File.list()`-based filename whitelist, UTF-8 attachment, `nosniff`/`no-store`, traversal/missing/wrong-method rejection (TC-ADM-09b, TC-SEC-04) |
| Staff manage only assigned issues | `requireAssignedIssue` `:1478-1483`; staff queues filter by `session.userId`. | Verified |
| Admin access permitted functions | Role guard at `ApiRouter.java:417-423`. | Verified |
| Invalid status transitions rejected | `InputValidator.isValidTransition` `:104-124`; enforced in `IssueManager.transition` `:166-183`. | Verified |
| AI does not override administrator | Responses include `advisory:true`; AI never calls priority/status setters. | Verified |
| Data consistent after restart | Save-after-mutation + reload; shutdown saves in `Main.java:156-166`. | Verified with assignment-state concerns |
| `SUBMITTED → UNDER_REVIEW|REJECTED` | `InputValidator.java:105-110`. | Verified in source |
| `UNDER_REVIEW → ASSIGNED|REJECTED` | `InputValidator.java:111-113`. | Verified in source |
| `ASSIGNED → IN_PROGRESS|UNDER_REVIEW` | `InputValidator.java:114-116`. | Verified in source |
| `IN_PROGRESS → RESOLVED|ASSIGNED` | `InputValidator.java:117-119`. | Verified in source |
| `RESOLVED → CLOSED|IN_PROGRESS` | `InputValidator.java:120-122`. | Verified in source |
| `CLOSED`/`REJECTED` terminal | `InputValidator.java:123-124`. | Verified in source |

**Phase 3 conclusion:** most syllabus, architecture, AI and role-workflow requirements are implemented in source. The clear source-level gaps are application-record deletion, student edit/withdraw, profile UI, administrator creation, report download, and the AI-analysis ownership guard. Each of these will be classified and either reproduced or recorded honestly in Phase 5.

**2026-11-30 status:** the AI-analysis ownership guard was fixed in Phase 5 (§20), the profile
UI was added earlier on 2026-11-30, and application-record deletion, student edit/withdraw,
administrator creation and report download are now closed (§21). No active gap remains from
this Phase 3 list.

## 19. Phase 4 executed verification

Phase 4 re-executed the application rather than relying on pre-audit evidence. All runs
used isolated data/config directories; the real key was never printed or committed.

| Harness | Result | Evidence |
|---|---|---|
| `javac --release 17 -Xlint:all` | Exit 0, no warnings | `docs/evidence/PHASE4_api_output.txt` (build section) |
| Full API, persistence, security and static-file harness | 54 passed / 0 failed | `docs/evidence/PHASE4_api_output.txt` |
| Scanner console menu | 7 passed / 0 failed | `docs/evidence/PHASE4_console_output.txt` |
| AI failure matrix (controlled fake endpoint) | 13 passed / 0 failed | `docs/evidence/PHASE4_ai_failures_output.txt` |
| Real-provider Gemini verification (redacted) | 21 passed / 0 failed | `docs/evidence/P8_real_ai_output.txt` |
| Real browser journeys for all three roles | No console errors; no failed API calls | `docs/evidence/PHASE4_browser_desktop.png` |
| Responsive checks at 390/768/1024 px via same-origin iframes | No horizontal overflow; mobile nav toggle visible at 390 px; sidebar visible at 768/1024 px | Browser session observation |
| 2026-11-30 gap-closure re-test | 78 passed / 0 failed isolated API/state run; fresh GUI journeys, static gates and console run | `docs/evidence/2026-11-30_full_api_output.txt`, `2026-11-30_gap_gui_output.txt`, `2026-11-30_static_gaps_output.txt`, `2026-11-30_console_output.txt` |

Two harness defects were found and corrected before any application defect was classified:
the PowerShell harness sent `''` as a GET body (causing `Cannot send a content-body with
this verb-type`), and the isolated run initially omitted `frontend/`. Neither was an
application bug.

## 20. Phase 5 reproduced defects and fixes

Three high-priority defects were reproduced with executed evidence and repaired in the
Java backend. One additional consistency defect and one defensive rollback defect were
fixed without a separate pre-fix run.

| ID | Reproduced defect | Fix | Verification |
|---|---|---|---|
| D-SEC-AI | Student A could attach a `SUMMARY` analysis to student B's issue via `POST /api/ai/summary?issueId`; the analysis was stored with A's ID (`PHASE4_bug_repro_output.txt`) | `ApiRouter.handleAi` now checks `canUseIssueForAi` before consuming quota, returns 403 for foreign issues, and stores/logs replies through guarded helpers | 403 returned; no cross-user row; owner still succeeds (`PHASE5_fix_verification_output.txt`) |
| D-AUTH-PW | Registration with `" Campus123 "` stored the trimmed password; raw spaced login returned 401 while trimmed login returned 200 (`PHASE4_bug_repro_output.txt`) | `ApiRouter.login` and `Main.consoleLogin` now trim the password before verification, matching the registration validator | Spaced login now 200 (`PHASE5_fix_verification_output.txt`) |
| D-STATE-ASSIGN | Admin moved `ISS0013` to `IN_PROGRESS` while its `REC0002` row stayed `COMPLETED` (`PHASE4_status_repro_output.txt`) | `AssignmentManager.syncStatusTransition` is called after every admin status change; reopened work becomes `ACCEPTED` with cleared completion fields | Assignment row is `ACCEPTED`, not `COMPLETED` (`PHASE5_fix_verification_output.txt`) |
| D-CAP-ROLLBACK | Capacity check ran after mutating the active record during reassignment | `AssignmentManager.assign` now checks staff capacity before any state change | Over-capacity reassign 400 with original assignment intact (`PHASE5_fix_verification_output.txt`) |
| D-AI-STORE | A storage failure while saving an AI analysis could break the success response | `ApiRouter.storeSuccessfulAnalysis` catches validation/storage failures, logs to `server.log`, and still returns the advisory reply | Source review; fallback matrix remained 13/0 (`PHASE4_ai_failures_output.txt`) |

After all fixes the project rebuilt cleanly and every harness was re-executed with zero
failures: API 54/0, console 7/0, AI failures 13/0, fixes 10/0 and real provider 21/0.
No public deployment has been attempted or claimed.

## 21. Source-level gaps (Phase 5 classification with later status)

The following items were real at the Phase 2/3 snapshot but are not defects in the already-tested
flows. They are recorded honestly so the FOP report does not overstate coverage. The Decision
column preserves the historical classification; items marked **now closed on 2026-11-30** were
implemented and retested in the current working tree, with 78 PASS / 0 FAIL in
`docs/evidence/2026-11-30_full_api_output.txt` (superseding the earlier 71/71 run) and fresh
browser/static/console evidence under `docs/evidence/2026-11-30_*.txt`. These choices were
implementation-derived and tested; they are not recorded as a new user decision.

| Gap | Impact | Decision / current status |
|---|---|---|
| No frontend profile screen | `GET/PUT /api/profile` exists but students cannot view/edit their profile in the GUI | Fixed on 2026-11-30 (`frontend/profile.html`); see `TEST_REPORT.md` §9 |
| No student edit/withdraw endpoint or UI | Students cannot edit or withdraw an eligible report; syllabus mapping listed this as a feature gap | Historically deferred; lifecycle remained admin/staff driven. **Now closed on 2026-11-30:** `PUT`/`DELETE /api/issues/{id}` enforce student ownership and `SUBMITTED`-only state in Java, with detail-page edit/withdraw controls and a "Report withdrawn." banner on My issues. No `WITHDRAWN` status; withdrawal deletes the issue, history, feedback, AI analyses and assignment records via plain-array shift-left loops (TC-STU-07a/b/c) |
| No administrator account creation endpoint | `POST /api/admin/users` only creates maintenance staff | Historically deferred; admin accounts were seeded in data. **Now closed on 2026-11-30:** admin-only `POST /api/admin/administrators` forces `ADMINISTRATOR`, validates password confirmation, duplicate email and clearance 1–5, with a GUI form on admin-staff.html (TC-ADM-02c) |
| No report download endpoint | Reports are saved to `reports/*.txt` and listed by filename, but there is no authenticated download route | Historically deferred; files were directly inspectable on the server. **Now closed on 2026-11-30:** admin bearer-token `GET /api/admin/reports/{fileName}` uses a `File.list()` whitelist, returns UTF-8 `text/plain` attachment with `nosniff`/`no-store`, rejects traversal/missing files/wrong methods, and has a Download button on admin-reports.html (TC-ADM-09b, TC-SEC-04) |
| Application-record delete loops | Only `SessionManager` demonstrates shift-left deletion; application records are not deleted in normal flows | Historically kept as-is. **Now closed on 2026-11-30:** `IssueManager` and `AssignmentManager` use array/counter shift-left deletion; no user-delete loop was added |
| Malformed percent in query string returns 200 | `URLDecoder.decode` did not reject a stray `%` in the pre-fix run | Hardened on 2026-11-30; raw malformed URI now receives HTTP 400; see `TEST_REPORT.md` §9 |

**Remaining status:** no functional gap from this table is open. Q7 (group details), Q8
(image-only AI PDF text) and Q9 (video platform) remain deferred and do not block the local
build. Public deployment is CANCELLED / NOT IN PLAN; real-provider Gemini success is not
re-claimed in this engagement (the redacted 21/21 evidence remains historical).

## 22. Phases 6–9: production readiness, host research and preparation

**Phase 6 — security review.** `docs/SECURITY_CHECKLIST.md` §15 records source-confirmed
controls (PBKDF2-HMAC-SHA256 with 120,000 iterations and 16-byte salt, constant-time compare,
random non-persistent session tokens with 30-minute expiry, backend role/ownership guards,
safe error envelopes and key-only-from-`config.txt`) and eight blocking gaps for a public
release: loopback-only bind, no TLS/security headers in the process, `localStorage` bearer
tokens, need for persistent storage, secret injection, seeded demo accounts, single-threaded
HTTP executor and the absence of any public verification.

**Phase 7 — free host research.** Five credible options were compared against seven hard
constraints in `docs/DEPLOYMENT_ARCHITECTURE.md`. Render, Koyeb and Google Cloud Run were
rejected because their free tiers have no persistent filesystem. Fly.io was rejected because
persistent volumes are paid and its free credit can roll into billing. Oracle Cloud Always
Free is the only option meeting all constraints, with honest trade-offs: card and identity
verification, possible idle reclamation of Always Free compute, self-managed TLS and manual
GitHub-driven updates.

**Phase 8 — architecture proposal.** A single ARM VM with an attached block volume, Caddy
TLS edge, Java bound to loopback by default (D-08 unchanged), secret injection into a
gitignored `config.txt`, separate persistent paths for `data/` and `reports/`, and a
`git pull` + rebuild + restart update path. D-22 was later WITHDRAWN by the user on
2026-11-28 because card/identity verification was unacceptable; the project is local-only by
explicit choice. No account, billing instrument, DNS record, VM, volume, certificate or public
URL has been created.

**Phase 9 — reversible local artifacts.** `Dockerfile`, `deploy/entrypoint.sh`,
`deploy/docker-compose.yml`, `deploy/Caddyfile`, `deploy/deploy.env.example`,
`deploy/vm-setup.sh`, `tools/verify-public.ps1`, `.dockerignore` and the `deploy/deploy.env`
ignore rule were added. `AppConfig` gained an opt-in `bindHost` key that defaults to
`127.0.0.1`, and `Main` binds to the configured address. The deployment-preparation harness
passed 14/0 including an all-interface bind reachable on the host IP; the API harness still
passed 54/0 afterwards. Docker, shell and Caddy are not installed here, so container build,
compose startup, certificate issuance and public URL testing are explicitly **not executed**.
See `docs/evidence/PHASE9_deploy_prep_output.txt`.

**Final decision:** Phase 10 was cancelled by the user on 2026-11-28. Oracle's card/phone
identity verification was rejected and the local-only setup was retained. The prepared
artifacts are unused and reversible; no public deployment has been performed or claimed.
**Current status (2026-11-30):** D-22 is CANCELLED / NOT IN PLAN; deployment phases, tasks and
public test cases were removed from the plan, and the retired artifacts must not be executed.

