# REQUIREMENTS.md — CampusCare

This is the single requirements source of truth. It consolidates the user brief, the uploaded `FOP_Project_Report_Template.pdf` (Part A §§1–4), the AI integration requirements and the agreed CampusCare decisions. Where sources conflict, the stricter academic requirement is followed and the conflict is recorded in `DECISIONS_AND_CONSTRAINTS.md`.

## 1. Source hierarchy

1. User brief in this conversation (highest specificity for stack, roles, AI, arrays).
2. `FOP_Project_Report_Template.pdf`, Part A §§1–4 (mandatory academic rules and submission/video rules).
3. Additional AI integration requirements from the user brief.
4. CampusCare project description and decisions in `DECISIONS_AND_CONSTRAINTS.md`.

No lecturer name, team member identity, matric number, API key or external service may be invented. Unknowns are listed as open decisions in `DECISIONS_AND_CONSTRAINTS.md` §4.

## 2. Functional requirements by role

### 2.1 Student (`STUDENT`)

| ID | Requirement | Backend responsibility | Data touched | Validation / rule | Test |
|---|---|---|---|---|---|
| FR-S-01 | Register an account | `UserManager.registerStudent` hashes password, assigns `STU0001`-style ID, saves users file | `User[]`, `users.txt` | Unique email + matric; password ≥8 chars with letter and digit; role forced to `STUDENT` | TC-AUTH-01 |
| FR-S-02 | Log in / log out | `ApiRouter` + `SessionManager` issue/expire bearer token | `Session[]` | Email/password match; active account only | TC-AUTH-02, TC-AUTH-03 |
| FR-S-03 | View/update own profile | `UserManager.findById` + bounded update; `frontend/profile.html` calls `/api/profile` | `users.txt` | Only own profile; email/matric immutable; name/college editable | TC-STU-01, TC-UI-10 |
| FR-S-04 | Submit maintenance complaint | `IssueManager.submitIssue` creates `CampusIssue`, logs history, saves | `CampusIssue[]`, `history.txt` | Category whitelist; title 5–120; description 10–2000; location 3–120; status starts `SUBMITTED`; priority defaults `MEDIUM` (D-10) | TC-STU-02 |
| FR-S-05 | View own complaints | `IssueManager.findByReporter` loop | `issues.txt` | Only `reporterId == session.userId` | TC-STU-03, TC-SEC-02 |
| FR-S-06 | Search/filter own complaints | `GET /api/issues/mine` query filters over `IssueManager.findByReporter` | `issues.txt` | Same ownership filter; keyword/category/status validated in Java; empty result returns `[]`, not error | TC-STU-04 |
| FR-S-07 | Track issue status and updates | `IssueManager.findHistoryByIssue` loop | `history.txt` | Only own issue history | TC-STU-05 |
| FR-S-08 | View AI analysis | `IssueManager.findAnalysisForIssue` loop | `ai_analysis.txt` | Only analyses attached to own issues; advisory label required | TC-AI-05 |
| FR-S-09 | Submit feedback after resolution | `IssueManager.addFeedback` | `feedback.txt` | Only when issue status `RESOLVED` or `CLOSED`; one feedback per issue; rating 1–5 | TC-STU-06 |
| FR-S-10 | Edit own submitted report | `PUT /api/issues/{id}` + `IssueManager.editOwnIssue`; `frontend/student-issue-detail.html` with `js/student.js` provides Edit report | `issues.txt`, `history.txt` | Student role and `reporterId == session.userId`; status must remain `SUBMITTED`; title 5–120, description 10–2000, category whitelist and location 3–120 validated in Java; updates `updatedAt` and records `EDIT` history | TC-STU-07a, TC-STU-07b, TC-UI-11 |
| FR-S-11 | Withdraw own submitted report | `DELETE /api/issues/{id}` + `IssueManager.withdrawOwnIssue` and shift-left child deletion; `ApiRouter` calls `AssignmentManager.removeByIssue`; detail page confirms, list shows `?withdrawn=1` notice | `issues.txt`, `history.txt`, `feedback.txt`, `ai_analysis.txt`, `assignments.txt` | Same role/ownership/`SUBMITTED` guards; withdrawal deletes the whole issue rather than adding a status; GUI confirmation required | TC-STU-07b, TC-STU-07c, TC-ARR-04, TC-UI-11 |

### 2.2 Maintenance Staff (`MAINTENANCE_STAFF`)

| ID | Requirement | Backend responsibility | Data touched | Validation / rule | Test |
|---|---|---|---|---|---|
| FR-M-01 | Log in / log out | Same auth flow as students | `Session[]` | Role check on every staff endpoint | TC-AUTH-02, TC-SEC-03 |
| FR-M-02 | View assigned issues | `GET /api/staff/issues` filters `IssueManager.findAll` by assigned staff | `issues.txt` | Only records with `assignedStaffId == session.userId` | TC-STF-01 |
| FR-M-03 | View issue details | `IssueManager.findById` + ownership check | `issues.txt` | Assigned staff or admin only | TC-STF-02 |
| FR-M-04 | Accept assignment | `AssignmentManager.accept` | `assignments.txt`, `history.txt` | Record must be assigned to caller and not accepted; issue becomes `IN_PROGRESS` | TC-STF-03 |
| FR-M-05 | Decline with reason | `AssignmentManager.decline` | `assignments.txt`, `history.txt` | Reason 10–500 chars; issue returns to `UNDER_REVIEW`; admin can reassign | TC-STF-04 |
| FR-M-06 | Update work progress | `AssignmentManager.updateProgress` | `assignments.txt` | Progress 10–1000 chars; only accepted assignments | TC-STF-05 |
| FR-M-07 | Record maintenance actions | `AssignmentManager.addAction` | `assignments.txt` | Action 10–1000 chars; appended to actions field with `\n` escape | TC-STF-06 |
| FR-M-08 | Submit resolution remarks | `AssignmentManager.resolve` | `assignments.txt`, `issues.txt`, `history.txt` | Remarks 10–2000; status `IN_PROGRESS` → `RESOLVED` only | TC-STF-07 |
| FR-M-09 | View completed work / own history | `AssignmentManager.findCompletedByStaff` loop | `assignments.txt` | Only caller's records with `COMPLETED` state | TC-STF-08 |

### 2.3 Administrator (`ADMINISTRATOR`)

| ID | Requirement | Backend responsibility | Data touched | Validation / rule | Test |
|---|---|---|---|---|---|
| FR-A-01 | Log in / log out | Same auth flow | `Session[]` | Role check | TC-AUTH-02 |
| FR-A-02 | Manage users and accounts | `UserManager.getAll`, `setActive` with router guards | `users.txt` | Cannot deactivate self or last administrator | TC-ADM-01 |
| FR-A-03 | Create maintenance staff accounts | `UserManager.addMaintenanceStaff` | `users.txt` | Email unique; specialty required; role forced to staff | TC-ADM-02 |
| FR-A-04 | Review all reported issues | `IssueManager.findAll` | `issues.txt` | Admin-only | TC-ADM-03 |
| FR-A-05 | Search/filter complaints | `GET /api/admin/issues` query filters over `IssueManager.findAll` | `issues.txt` | Keyword/category/status/priority filters; loops; values validated in Java | TC-ADM-04 |
| FR-A-06 | Set/modify priority | `IssueManager.setPriority` | `issues.txt`, `history.txt` | Priority in `LOW/MEDIUM/HIGH/CRITICAL`; AI suggestion is advisory only | TC-ADM-05, TC-AI-06 |
| FR-A-07 | Assign/reassign maintenance staff | `AssignmentManager.assign` | `assignments.txt`, `issues.txt`, `history.txt` | Target must be active staff; issue status `UNDER_REVIEW` for first assignment or `IN_PROGRESS` for reassignment; previous record becomes `REASSIGNED`; one active assignment per issue | TC-ADM-06 |
| FR-A-08 | Monitor issue status | `IssueManager.transition` | `issues.txt`, `history.txt` | Only transitions in `DATA_SCHEMA.md` §5 | TC-ADM-07 |
| FR-A-09 | View analytics/statistics | `ReportGenerator.computeAnalytics` | all arrays | Counts by status/category/priority; tabular numbers | TC-ADM-08 |
| FR-A-10 | Generate reports | `ReportGenerator.generate` | `reports/*.txt` | Report written to file; admin-only; list reports via `File.list()` array | TC-ADM-09 |
| FR-A-11 | View AI insights/history | `IssueManager.findAllAnalyses` + AI endpoints | `ai_analysis.txt`, `ai_log.txt` | Admin-only; fallback flagged when AI unavailable | TC-AI-07 |
| FR-A-12 | Review student feedback | `IssueManager.findAllFeedback` | `feedback.txt` | Admin-only read/review; no separate annotation endpoint in MVP | TC-ADM-10 |
| FR-A-13 | Create administrator accounts | `POST /api/admin/administrators` behind the shared admin guard; `UserManager.addAdministrator` hashes with PBKDF2; `frontend/admin-staff.html` with `js/admin.js` provides the form | `users.txt`, `User[]` | Body fields `fullName`, `email`, `password`, `confirmPassword`, `department`, `clearanceLevel`; role forced to `ADMINISTRATOR`; confirmation match; department 2–100; clearance 1–5; duplicate email rejected | TC-ADM-02c, TC-UI-12 |
| FR-A-14 | Download a saved report | `GET /api/admin/reports/{fileName}` with bearer token; `ReportGenerator.readReport` whitelists names from `listReports()`; `frontend/admin-reports.html` with `js/admin.js` provides Download | `reports/*.txt` | Admin session required; empty, traversal (`..`, `/`, `\`) and unlisted names rejected; UTF-8 `text/plain` attachment with `nosniff` and `no-store` headers | TC-ADM-09b, TC-SEC-04, TC-UI-13 |

### 2.4 AI-assisted features (all roles where indicated)

| ID | Feature | Caller | Purpose | Test |
|---|---|---|---|---|
| FR-AI-01 | Recommend category | Student during submission | Suggest one of eight categories; student/admin still chooses | TC-AI-01 |
| FR-AI-02 | Recommend priority | Admin review | Suggest priority; admin decides final value | TC-AI-02 |
| FR-AI-03 | Summarise complaint | Student/Staff/Admin | Short neutral summary of title + description | TC-AI-03 |
| FR-AI-04 | Identify possible duplicates | Admin | Compare up to 20 issue summaries; advisory IDs only | TC-AI-04 |
| FR-AI-05 | Generate maintenance insights | Admin | Aggregate patterns from stats string | TC-AI-07 |
| FR-AI-06 | Generate campus issue summary | Admin | High-level summary for reports | TC-AI-07 |
| FR-AI-07 | Fallback + logging | Every AI endpoint | `AIServiceException` caught, clear message, app continues, log entry written | TC-AI-08 |

## 3. Non-functional requirements

| ID | Requirement | Target / evidence | Test |
|---|---|---|---|
| NFR-01 | Java-only backend | All logic in `src/main/java/campuscare` | TC-API-01 |
| NFR-02 | GUI connected to backend | Browser screens use `fetch` only; no business logic in JS | TC-UI-01 |
| NFR-03 | No collections | Static grep for forbidden types returns zero in object stores | TC-ARR-01 |
| NFR-04 | Restart durability | 100% of saved domain records reloaded | TC-FIO-02, TC-REG-01 |
| NFR-05 | Safe file handling | Missing/corrupt files do not crash startup | TC-FIO-03, TC-FIO-04 |
| NFR-06 | Backend authorization | 401/403 for wrong role or wrong owner, including edit/withdraw, administrator creation and report download | TC-SEC-01..03, TC-STU-07b/c, TC-ADM-02c, TC-SEC-04 |
| NFR-07 | Secret safety | No key in source/Git; config example has placeholder | TC-SEC-04a |
| NFR-08 | AI resilience | AI failure never blocks non-AI features | TC-AI-08 |
| NFR-09 | Input safety | Invalid input returns 400, never 500 | TC-API-02 |
| NFR-10 | Capacity safety | Full array throws `StorageException`, no overwrite | TC-ARR-02 |
| NFR-11 | Compilation | `javac --release 17 -Xlint:all` passes | TC-REG-02 |
| NFR-12 | Accessibility | WCAG 2.1 AA basics: labels, focus, contrast, `aria-live` | TC-UI-02 |
| NFR-13 | Documentation consistency | Registry change rule in `DECISIONS_AND_CONSTRAINTS.md` §5 | Doc review |

## 4. Exact Java course topic mapping

These are the exact topic names supplied by the user. No additional weekly labels or invented syllabus topics are used.

| Topic name | Java concept demonstrated | CampusCare feature using it | Relevant Java classes and methods | Planned test case | Evidence to include in final project report |
|---|---|---|---|---|---|
| Java Fundamentals | Variables, primitive/reference types, operators, expressions, `String`, `if`, arithmetic for IDs/counts | ID generation (`"STU" + (userCount + 1)`), rating checks, analytics totals, counters | All managers; `UserManager.nextUserId()`, `IssueManager.nextIssueId()`, `ReportGenerator.computeAnalytics()` | TC-ARR-03, TC-ADM-08 | Code snippets of ID generation and analytics arithmetic; screenshot of analytics screen |
| Flow of Structure | `if/else`, `switch`, `for`, `while`, `do-while`, menu/navigation processing | Role-based routing, linear searches, status transition switch, optional console menu, edit/withdraw status guard and report filename whitelist | `ApiRouter.route()`, `IssueManager.transition()`, `InputValidator.isValidTransition()`, `IssueManager.editOwnIssue()/withdrawOwnIssue()`, `ReportGenerator.readReport()`, `Main.runConsoleMenu()` | TC-CON-01, TC-ADM-07, TC-STU-04, TC-STU-07a/b, TC-SEC-04 | Console menu screenshot; code snippet of transition `switch`; loop search and guard snippets |
| Array | Plain object arrays, separate `int` counters, add with duplicate-check `for` loop, search loop, update, delete shifting | All object stores: users, issues, history, feedback, analyses, assignments, sessions; withdrawal removes an issue and its child rows by shift-left | `UserManager.users/userCount`, `IssueManager.issues/issueCount`, `AssignmentManager.records/recordCount`, `SessionManager.sessions/sessionCount`, `IssueManager.removeIssueById()/removeHistoriesByIssue()/removeFeedbackByIssue()/removeAnalysesByIssue()/shiftLeft()`, `AssignmentManager.removeByIssue()` | TC-ARR-01, TC-ARR-02, TC-ARR-04, TC-STU-07c | Class diagram showing arrays; snippet of add loop/delete shift; capacity-limit error screenshot |
| Files Input and Output | `BufferedReader`, `BufferedWriter`, `Files`, try-with-resources, `IOException` | Save/load all records, backups, reports, AI log | `FileManager.readLines()`, `writeLines()`, `appendLine()`, `backup()`, `ReportGenerator.generate()` | TC-FIO-01..05, TC-ADM-09 | `data/` and `reports/` file listings; restart-before/after screenshots |
| Class | Fields, constructors, encapsulation, model and service classes | Domain models and managers | `User`, `Student`, `MaintenanceStaff`, `Administrator`, `CampusIssue`, `MaintenanceRecord`, `Feedback`, `IssueHistory`, `AIAnalysis`, `Session`, all managers | TC-OOP-01 | Class diagram and class-description table in Part B §2.2 |
| Java Methods | Parameters, return values, overloading, modular decomposition | Every manager method, validators, JSON helpers, owned edit/withdraw and report-read helpers | `AIHelper.ask(String)`, `InputValidator.requireText(String,int,int)`, `JsonUtil.escape(String)`, `FileManager.writeLines(String,String[])`, `IssueManager.editOwnIssue(...)/withdrawOwnIssue(...)`, `AssignmentManager.removeByIssue(String)`, `ReportGenerator.readReport(String)` | TC-API-02, TC-AI-01, TC-STU-07a/c, TC-ADM-09b | Key-method table in Part B §3.2 with explanation and snippet |
| Inheritance and Polymorphism | `abstract` parent, `extends`, `@Override`, upcasting, dynamic dispatch | `User` hierarchy with role-specific dashboard and permission behaviour | `User` abstract; `Student`, `MaintenanceStaff`, `Administrator` override `getDashboardRoute()`, `getPermissions()`, `describeRole()`; `ApiRouter` iterates `User[]` as `User` | TC-OOP-02 | Class diagram inheritance arrows; snippet of `User current = users[i]; current.getDashboardRoute();` |
| Exception Handling | `try/catch/finally`, `throw`, custom checked exceptions, recovery | Custom exceptions for validation, auth, not-found, storage, AI; fallback keeps app alive | `ValidationException`, `AuthorizationException`, `NotFoundException`, `StorageException`, `AIServiceException`; caught in `ApiRouter` | TC-OOP-03, TC-AI-08, TC-ARR-02 | Exception table in Part B §3.3; screenshot of deliberate invalid input and fallback message |

## 5. Academic requirements traceability matrix

| # | Academic requirement (source) | Implementation location (planned) | Planned test | Evidence |
|---|---|---|---|---|
| 1 | Java backend, all logic in Java (template §2) | `src/main/java/campuscare/**` | TC-API-01 | Source tree screenshot |
| 2 | Frontend connected to backend (template §2, §3) | `frontend/**` + `ApiRouter` | TC-UI-01 | GUI screenshot + network request |
| 3 | GUI compulsory, not console-only (template §3) | HTML/CSS/JS served by `Main` | TC-UI-01 | Main screen screenshot |
| 4 | Text menu with `Scanner` (brief) | `Main.runConsoleMenu()` behind `--console` | TC-CON-01 | Console screenshot |
| 5 | At least 10 meaningful classes | `ARCHITECTURE.md` §4 registry | TC-OOP-01 | Class diagram |
| 6 | Comments on every class/key method | All Java files Javadoc | Doc/code review | Code snippets |
| 7 | Plain arrays + separate counters | All managers | TC-ARR-01 | Code snippet + class diagram |
| 8 | Loops for add/search/delete | Manager methods | TC-ARR-04 | Code snippet |
| 9 | No Java Collections for object storage | Global rule | TC-ARR-01 | Grep result in report |
| 10 | Inheritance hierarchy / abstract parent / ≥2 subclasses | `User` → 3 subclasses | TC-OOP-02 | Class diagram |
| 11 | Overridden methods, runtime polymorphism | `getDashboardRoute`, `getPermissions`, `describeRole` | TC-OOP-02 | Code snippet |
| 12 | Custom exceptions thrown and caught | Five exception classes | TC-OOP-03 | Exception table + screenshot |
| 13 | All data saved to `.txt` | `FileManager`, `data/*.txt` | TC-FIO-01 | File listing |
| 14 | Reload on restart | `Main.loadAll()` at startup | TC-FIO-02, TC-REG-01 | Before/after screenshots |
| 15 | Reports saved to file | `ReportGenerator` → `reports/*.txt` | TC-ADM-09 | Report file content |
| 16 | Missing/empty/corrupt files safe | `FileManager.load*()` | TC-FIO-03, TC-FIO-04 | Error-handling screenshot |
| 17 | One `AIHelper` with `ask(String)` | `AIHelper` | TC-AI-01..08 | Code snippet |
| 18 | `HttpURLConnection` | `AIHelper.ask` | TC-AI-01 | Code snippet |
| 19 | Manual JSON with `indexOf`/`substring` | `AIHelper.buildRequestBody`, `extractReplyText` | TC-AI-01 | Code snippet |
| 20 | Key read from `config.txt` | `AppConfig`, `config.example.txt` | TC-SEC-04a | Config setup instructions |
| 21 | No hardcoded real key | `.gitignore` + `AppConfig` | TC-SEC-04a | Git grep result |
| 22 | `AIServiceException` on key/network/service failure | `AIHelper.ask` | TC-AI-08 | Fallback screenshot |
| 23 | Catch, clear fallback, app still usable | `ApiRouter` AI handlers | TC-AI-08 | Fallback + subsequent successful action |
| 24 | AI used in useful feature | Six AI generation endpoints plus fallback/logging | TC-AI-01..09 | AI analysis screenshot |
| 25 | Every displayed AI reply logged | `FileManager.appendLine(ai_log.txt)` | TC-AI-09 | `ai_log.txt` content |
| 26 | Backend authorization | `ApiRouter.authorize()` + `SessionManager` | TC-SEC-01..03 | 403 screenshot |
| 27 | Invalid input handled without crash | `InputValidator` + handlers | TC-API-02 | 400 screenshot |
| 28 | Issue categories/statuses as specified | `DATA_SCHEMA.md` §2/§5 | TC-STU-02, TC-ADM-07 | Dropdown screenshot |
| 29 | Validated status transitions | `InputValidator.isValidTransition()` | TC-ADM-07 | Invalid transition error |
| 30 | Testing: normal/invalid/unauthorized/missing/corrupt/capacity/AI/restart | `docs/TEST_PLAN.md` | All TC IDs | Signed test-result table |

## 6. Full requirements traceability matrix (strict audit)

This matrix is the audit answer for the second review request. It covers FOP Part A §§1–4, the core brief, AI integration, arrays, OOP, persistence, frontend/backend, auth/authorization, AI failure handling and testing. “Documented” means the blueprint and test are specified; the Status column states the actual implementation and verification reached through P7 and the 2026-11-30 gap-closure re-test.

| Requirement ID | Requirement | Mandatory or recommended | Planned implementation | Relevant class/file | Test case | Status |
|---|---|---|---|---|---|---|
| REQ-FOP-01 | Choose one track: Track 2 – Campus Life & Student Services | Mandatory | Project defined as Track 2 issue reporting; users/menus/rules documented before build | `PROJECT_MASTERPLAN.md`, `docs/PRD.md` §§1–6 | Doc review | Documented and implemented through P7; scope unchanged |
| REQ-FOP-02 | Java backend only; all logic, rules, storage, file I/O and exceptions in Java | Mandatory | All backend under `src/main/java/campuscare`; frontend presentation only | `ARCHITECTURE.md` §§2, 5; `Main.java`, managers | TC-API-01, TC-UI-09 | P2–P7 implemented: server/config/API, managers, handlers and role GUI; source scan found no JS business rules |
| REQ-FOP-03 | Frontend must use Java backend for all processing | Mandatory | `fetch` to `/api`; no business rules in JS | `frontend/js/api.js`, `ApiRouter.java`, `docs/API_SPEC.md` | TC-UI-00, TC-UI-01, TC-UI-04..09 | P7 complete and 2026-11-30 re-verified: 17 role screens plus landing/sign-in/register and the shared AI page use `fetch`; backend remains the only rule/authority source |
| REQ-FOP-04 | GUI compulsory; console-only not accepted | Mandatory | HTML/CSS/JS GUI is default; console is optional extra | `Main.java`, `frontend/`, `docs/DESIGN_SYSTEM.md` | TC-UI-01, TC-CON-01 | P7 complete: responsive GUI is default for all roles; Scanner console remains optional under D-01 |
| REQ-FOP-05 | No Java Collections Framework classes to store objects | Mandatory | Hard ban, grep release check, arrays only | `AGENTS.md` §§5, 7; all managers | TC-ARR-01 | P2 implemented; final source scan found no forbidden collection or helper |
| REQ-FOP-06 | Plain arrays with a separate `int` counter per array | Mandatory | Seven named stores and counters defined | `docs/DATA_SCHEMA.md` §7 | TC-ARR-01 | P2 implemented; seven arrays and counters verified by final source scan |
| REQ-FOP-07 | Inheritance hierarchy: abstract parent with at least two subclasses | Mandatory (D-21) | Abstract `User` with three concrete subclasses | `User.java`, `Student.java`, `MaintenanceStaff.java`, `Administrator.java` | TC-OOP-02 | P2 implemented; subclass rebuild verified on reload |
| REQ-FOP-08 | Overridden methods and runtime polymorphism | Mandatory (D-21) | Three overrides; upcast in `ApiRouter` | `User` subclasses, `ApiRouter.java` | TC-OOP-02 | P2 implemented in managers; router upcast verified in P3–P7 API responses |
| REQ-FOP-09 | Custom exceptions thrown and caught correctly | Mandatory (D-21) | Five custom exceptions caught in router | `exception/*.java`, `ApiRouter.java` | TC-OOP-03 | P2 implemented; thrown in managers and mapped to safe HTTP envelopes in P3–P7 |
| REQ-FOP-10 | All data saved to `.txt` and reloaded on restart | Mandatory | Load at startup, save after every mutation | `FileManager.java`, `data/*.txt`, `docs/DATA_SCHEMA.md` §§8–11 | TC-FIO-02 | P2 implemented and verified by load → mutate → save → reload harness |
| REQ-FOP-11 | Users, menus/screens and business rules defined | Mandatory | Role FR tables, screen inventory, transition table | `REQUIREMENTS.md` §2, `docs/PRD.md` §§5–6, `docs/API_SPEC.md` §5 | TC-ADM-07 | P7 implemented: three role menus/screens, 17 GUI screens and Java business rules verified |
| REQ-FOP-12 | Submission ZIP `GroupNo_TrackNo_ProjectName` with source, frontend, data and run instructions | Mandatory | `G<No>_T2_CampusCare.zip` procedure defined | `docs/DEPLOYMENT_GUIDE.md` §7, `PROJECT_MASTERPLAN.md` §10 | Release checklist | Deferred Q7; group number not code-blocking |
| REQ-FOP-13 | FOP report template Part B filled | Mandatory | Section-by-section evidence mapping provided | FOP template, `ARCHITECTURE.md` §13 | Doc review | Deferred Q7; identities not code-blocking |
| REQ-FOP-14 | 5–7 minute video: intro, code, demo, files/restart, invalid input, contributions | Mandatory | Evidence targets registered in master plan and test plan | `PROJECT_MASTERPLAN.md` §10, `docs/TEST_PLAN.md` | Doc review | Deferred Q9; video platform not code-blocking |
| REQ-CORE-01 | At least 10 meaningful Java classes | Mandatory | 28 planned (18 user-proposed + 10 justified) | `ARCHITECTURE.md` §4 | TC-OOP-01 | P2–P7 implemented: the justified class set is present and used by the API, GUI and reports |
| REQ-CORE-02 | Text menu that reads input with `Scanner` | Mandatory | `Main --console` diagnostic menu; GUI remains default | `Main.java`, `docs/DEPLOYMENT_GUIDE.md` §5.2 | TC-CON-00, TC-CON-01 | P3 complete; sign-in, current user, own issues and sign-out verified in console |
| REQ-CORE-03 | Use loops for searching, adding and deleting | Mandatory | Add duplicate-check loop; search loop; delete shift-left loop | `AGENTS.md` §7, `docs/DATA_SCHEMA.md` §7, all managers | TC-ARR-04, TC-STU-07c | P2 implemented; 2026-11-30 re-test confirms shift-left withdrawal removes the issue plus history, feedback, analysis and assignment rows without gaps; 78/78 in `docs/evidence/2026-11-30_full_api_output.txt` |
| REQ-CORE-04 | Save generated reports to file | Mandatory | `ReportGenerator` writes `reports/*.txt` with unique D-14 names | `service/ReportGenerator.java`, `docs/DATA_SCHEMA.md` §8.10 | TC-ADM-09, TC-ADM-09b, TC-SEC-04 | P6 implemented: all three report types saved, listed via `File.list()` and retained after restart; 2026-11-30 re-test adds authenticated UTF-8 text-attachment download from the `File.list()` whitelist; 78/78 evidence |
| REQ-CORE-05 | Clear names, consistent indentation, comments on every class/key method | Mandatory | Naming, 4-space indent and Javadoc rules | `AGENTS.md` §6 | TC-REG-02, doc review | P1–P7 source follows rules; final source review clean |
| REQ-CORE-06 | Compiles and runs in NetBeans/other IDE | Mandatory | Plain `javac --release 17 -Xlint:all`, NetBeans-compatible layout | `docs/DEPLOYMENT_GUIDE.md` §4 | TC-REG-02 | P1–P7 compile clean with plain `javac`; NetBeans GUI run not independently executed |
| REQ-AI-01 | One `AIHelper` with `String ask(String prompt)` | Mandatory | Sole AI gateway; signature includes `throws AIServiceException` | `AIHelper.java` | TC-AI-01 | P5 implemented; sole `HttpURLConnection` owner verified by source review |
| REQ-AI-02 | Use `java.net.HttpURLConnection` | Mandatory | Only AI HTTP connection inside `AIHelper` | `AIHelper.java` | TC-AI-01 | P5 implemented; no other class opens an AI connection |
| REQ-AI-03 | Read AI reply as text | Mandatory | UTF-8 stream read into `String` | `AIHelper.java` | TC-AI-01 | P5 implemented; bounded UTF-8 `BufferedReader` in `readResponse` |
| REQ-AI-04 | Build/parse JSON with `indexOf`/`substring`, no external JSON library | Mandatory | `buildRequestBody`, `extractReplyText`; `JsonUtil` only for API JSON | `AIHelper.java`, `JsonUtil.java` | TC-AI-01b | P5 implemented; 9/9 extraction harness checks passed |
| REQ-AI-05 | Key read from `config.txt`; never hardcoded/committed | Mandatory | `AppConfig` + gitignore + example file | `AppConfig.java`, `config.example.txt`, `.gitignore` | TC-SEC-04a | P5 verified: placeholder key used locally, `config.txt` absent from tree, no key in logs |
| REQ-AI-06 | Throw `AIServiceException` when key/internet/service unavailable | Mandatory | Blank key, non-2xx, empty reply or IO error throws | `AIHelper.java`, `AIServiceException.java` | TC-AI-08 | P5 implemented; blank-key fallback verified over HTTP |
| REQ-AI-07 | Catch exception, show clear fallback, keep app working | Mandatory | Router returns `aiAvailable:false` with HTTP 200 | `ApiRouter.java`, `docs/DESIGN_SYSTEM.md` §13 | TC-AI-08 | P5 verified: all six endpoints fell back 200; submit/review/assign still worked |
| REQ-AI-08 | AI output used in a useful feature | Mandatory | Six advisory AI generation features | `REQUIREMENTS.md` §2.4, `docs/API_SPEC.md` §11 | TC-AI-01..07 | P5 implemented with a historical local mock; P8 passed 21/21 with selected Gemini free tier (D-06) |
| REQ-AI-09 | Save every displayed AI reply in `ai_log.txt` | Mandatory | Append on first generation/display; fallback logged too | `FileManager.java`, `docs/DATA_SCHEMA.md` §8.7 | TC-AI-09 | P5 verified: OK and FALLBACK lines logged, no key; one entry per reply (Q10) |
| REQ-AI-10 | AI advisory; administrator retains final control | Mandatory | `advisory:true`, no auto-apply | `ApiRouter.java`, `docs/PRD.md` §6 | TC-AI-06 | P5 verified: AI suggested `CRITICAL`, stored priority stayed `HIGH` |
| REQ-AI-11 | Six AI features: category, priority, summary, duplicates, insights, campus summary | Mandatory | Six endpoints listed in API spec | `docs/API_SPEC.md` §5 | TC-AI-01..07 | P5 mock verification retained; P8 real Gemini verification passed; key remains local-only |
| REQ-ARR-01 | Separate counter for every object array | Mandatory | Seven counters listed | `docs/DATA_SCHEMA.md` §7 | TC-ARR-01 | P2 implemented; all seven stores use arrays plus explicit counters |
| REQ-ARR-02 | No `ArrayList`, `LinkedList`, `HashMap` or any other collection | Mandatory | Prohibited types listed; release grep gate | `AGENTS.md` §5 | TC-ARR-01 | P2 verified; no forbidden collection in `src/main/java` |
| REQ-ARR-03 | Array capacity handled without crash or overwrite | Mandatory derived | `StorageException` at full capacity | All managers, `StorageException.java` | TC-ARR-02 | P2 verified; 501st issue throws `StorageException`, count stays 500 |
| REQ-ARR-04 | Temporary `String[]` parsing buffers clarified | Recommended | `split`/`File.list` arrays allowed; no `java.util.Arrays` helper | `AGENTS.md` §7, `docs/DATA_SCHEMA.md` §7 | TC-ARR-01 | Documented; clarification added this audit |
| REQ-DATA-01 | Every file format documented | Mandatory | Format + example line for each file | `docs/DATA_SCHEMA.md` §8 | Doc review | Documented |
| REQ-DATA-02 | Missing/empty/corrupt files handled safely | Mandatory | Skip corrupt lines, log warning, continue startup | `FileManager.java`, `docs/DATA_SCHEMA.md` §10 | TC-FIO-03, TC-FIO-04 | P2 verified; missing files empty, corrupt line skipped with WARN |
| REQ-DATA-03 | Backup and recovery procedure | Recommended | `.tmp` write, timestamped backup, manual restore | `FileManager.java`, `docs/DATA_SCHEMA.md` §§11–12 | TC-FIO-06 | P2 implemented; timestamped backups written and pruned to five |
| REQ-DATA-04 | All saved records reload after restart | Mandatory | `Main.loadAll()` before bind | `Main.java`, managers | TC-FIO-02, TC-REG-01 | P2 implemented; P3 restart confirmed users/issues/profile edits survive |
| REQ-FE-01 | HTML5/CSS3/vanilla JavaScript only | Mandatory by brief | No frameworks/CDN in planned frontend | `docs/DESIGN_SYSTEM.md`, `docs/API_SPEC.md` §13 | TC-UI-00, TC-UI-01, TC-UI-09, TC-UI-11..13 | P7 complete and 2026-11-30 re-verified: 17 role screens plus public and shared pages use vanilla HTML/CSS/JS with no framework or CDN; new edit/withdraw, administrator creation and report download controls use the same stack |
| REQ-FE-02 | Backend serves frontend and API in one application | Mandatory | `HttpServer` contexts `/` and `/api` | `Main.java`, `ARCHITECTURE.md` §9 | TC-UI-00, TC-UI-01, TC-UI-09, TC-UI-11..13 | P7 complete: auth screens, role dashboards and the full lifecycle API are served by one Java process; 2026-11-30 re-test adds edit/withdraw, administrator creation and authenticated report download through that process; 78/78 API |
| REQ-FE-03 | All validation/business rules in Java | Mandatory | `InputValidator` + managers; frontend checks advisory only | `InputValidator.java`, all managers | TC-API-02, TC-UI-09, TC-STU-07a/b, TC-ADM-02c | P2–P7 implemented; final source scan found no JS business rule or authorization decision; 2026-11-30 re-test keeps validation, role and ownership guards in Java for all new controls; 78/78 evidence |
| REQ-AUTH-01 | Register/login/logout for every role | Mandatory | Auth endpoints and role-forced creation | `ApiRouter.java`, `UserManager.java` | TC-AUTH-01..03 | P3 implemented and verified: 201/409 register, 200/401 login, 200/401 logout |
| REQ-AUTH-02 | Role-based authorization enforced in backend | Mandatory | `ApiRouter.authorize()` before handlers | `ApiRouter.java`, `docs/SECURITY_CHECKLIST.md` §3 | TC-SEC-03, TC-STU-07b, TC-ADM-02c, TC-SEC-04 | P3 implemented; 401 missing token and 403 wrong role verified over HTTP; 2026-11-30 re-test covers student-only edit/withdraw, admin-only creation and admin-only report download; 78/78 evidence |
| REQ-AUTH-03 | Object ownership checks in backend | Mandatory | Reporter/staff ID filters | `IssueManager.java`, `AssignmentManager.java` | TC-SEC-02, TC-STU-07a, TC-STU-07c | P3 router guard verified: owner/assigned-staff/admin reads, 403 for others; 2026-11-30 re-test confirms reporter ownership for edit and withdrawal with 403 for other students; 78/78 evidence |
| REQ-AUTH-04 | Password hashing | Recommended security | PBKDF2WithHmacSHA256 + salt | `SecurityUtil.java`, `docs/DATA_SCHEMA.md` §8.1 | TC-SEC-05 | P2 implemented; P3 confirmed no plaintext and generic 401 for bad password |
| REQ-AUTH-05 | Session handling and expiry | Recommended security | `SecureRandom` hex token, 30-minute expiry | `SessionManager.java`, `Session.java` | TC-SEC-01, TC-AI-10 | P2 implemented; P3 verified revocation and restart invalidation |
| REQ-TEST-01 | Normal, invalid, unauthorized, missing, corrupt, capacity, AI and restart tests | Mandatory | 73+ test cases defined | `docs/TEST_PLAN.md` | All TC IDs, incl. TC-STU-07a/c, TC-ADM-02c, TC-ADM-09b, TC-SEC-04/04a | P2: 30; P3: 35 HTTP + console; P4: 50 HTTP; P5: 25 fallback + 15 mock-success + 9 extraction + 7 fault; P6: 31 HTTP; P7: 50 HTTP plus browser journeys, all zero failures; 2026-11-30 full re-test: 78 PASS / 0 FAIL (`docs/evidence/2026-11-30_full_api_output.txt`) |
| REQ-TEST-02 | GUI testing | Mandatory | Role journeys, accessibility, states | `docs/TEST_PLAN.md` §12 | TC-UI-01..09, TC-UI-11..13 | P7 complete: all role journeys, validation, filters, AI fallback and management screens verified in browser; 2026-11-30 gap GUI run adds edit/withdraw, administrator creation and report download journeys with zero uncaught JavaScript errors (`docs/evidence/2026-11-30_gap_gui_output.txt`) |
| REQ-TEST-03 | Compile/run gate | Mandatory | `javac --release 17 -Xlint:all` clean | `docs/DEPLOYMENT_GUIDE.md` §4 | TC-REG-02 | P1–P7 compile clean; P3/P4/P5/P6 and final restart checks passed |
| REQ-DOC-01 | Create all required documentation files | Mandatory by user task | 15 root/docs files created | All root `*.md` and `docs/*.md` | Doc review | Complete and kept consistent through P7 |

## 7. Acceptance criteria (summary)

A feature is accepted when:

1. It is reachable from the GUI for its allowed role(s).
2. The backend performs the operation and returns the documented response.
3. All validation and authorization rules pass their positive and negative tests.
4. Data is saved and survives restart where applicable.
5. If AI is involved, both success and fallback paths are demonstrated and logged.
6. The relevant traceability row is marked implemented with evidence captured.
