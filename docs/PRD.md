# PRD.md — CampusCare Product Requirements Document

## 1. Product overview

CampusCare is a web-based university campus issue reporting and management system. Students submit maintenance complaints about teaching blocks, residential colleges and campus facilities. Administrators review, prioritise and assign those complaints to maintenance staff. Staff accept or decline work, record progress and actions, and submit resolution remarks. AI assists with classification, priority suggestions, summaries, possible duplicates and operational insights, but every decision remains with a human user.

The product is built for a Fundamentals of Programming hackathon and must demonstrate Java backend programming with plain arrays, text-file persistence and a GUI connected to the backend.

| Attribute | Value |
|---|---|
| Name | CampusCare |
| Full title | AI-Powered University Campus Issue Reporting and Management System |
| Track | 2 – Campus Life & Student Services |
| Primary SDG | 11 – Sustainable Cities and Communities |
| Secondary SDG | 16 – Peace, Justice and Strong Institutions |
| Roles | Student, Maintenance Staff, Administrator |
| Platform | Browser GUI + single Java HTTP server |
| Release type | MVP for course assessment and hackathon demo |

## 2. Problem statement

Campus maintenance issues are currently reported through scattered channels (email, messaging apps, word of mouth). This causes:

- Students cannot see whether a report was received or resolved.
- Administrators lack a consolidated queue and reliable prioritisation.
- Maintenance staff lack a clear task list and history of actions.
- Duplicate reports are handled repeatedly.
- There is no durable audit trail or report generation for management.

CampusCare provides one role-based system with persistent records, validated workflows and optional advisory AI.

## 3. Project goals

1. Let any registered student submit and track a maintenance issue in under a minute.
2. Give administrators a single queue to review, prioritise, assign and monitor all issues.
3. Give maintenance staff a focused work queue with acceptance, progress and resolution records.
4. Preserve every issue, transition and feedback record in plain `.txt` files across restarts.
5. Demonstrate mandatory FOP concepts in working code: arrays/counters, inheritance, polymorphism, custom exceptions and file I/O.
6. Provide useful AI assistance that degrades gracefully when unavailable.
7. Enforce all authorization in Java, independent of UI visibility.

## 4. Target users

| User | Context | Needs | Success criterion |
|---|---|---|---|
| Student | Lives/studies on campus; hits a broken facility | Quick report, status visibility, feedback after fix | Sees their issue from submission to closure |
| Maintenance Staff | Assigned to campus repairs | Clear assignments, ability to accept/decline with reason, progress log | Completes work with recorded actions and remarks |
| Administrator | Oversees campus services | Full queue, user control, analytics, reports, AI insight | Can triage and generate evidence reports |

Out of scope users: general public, unregistered guests (except landing page), external contractors, lecturers as a separate role.

## 5. User journeys

### 5.1 Student journey — report to feedback

1. Open landing page → choose “Create student account”.
2. Enter name, university email, password, confirm password, matric number, residential college.
3. Backend validates, hashes password, creates `STUDENT`, saves `users.txt`.
4. Sign in → redirected to `/student-dashboard.html` (polymorphic route from `User`).
5. Choose “Submit report”; optionally click “Suggest category” (AI advisory).
6. Enter title, description, category, location; submit.
7. Backend creates issue with status `SUBMITTED`, default priority `MEDIUM`, writes history + `issues.txt`.
8. Student opens “My issues”, filters by status, views detail and history.
9. After admin/staff mark `RESOLVED`/`CLOSED`, student submits rating 1–5 and comment.
10. Admin later reviews feedback.

**Error paths:** duplicate email/matric → 400; invalid category → 400; file full → 413 `StorageException`; AI down → banner, report still submit-able.

### 5.2 Staff journey — assignment to resolution

1. Sign in → `/staff-dashboard.html`.
2. View “Assigned to me”; backend filters records by staff ID.
3. Open issue detail; see issue text and advisory AI summary/analysis if available.
4. Accept (status → `IN_PROGRESS`) or decline with 10–500 char reason (status → `UNDER_REVIEW`).
5. Add progress notes and maintenance actions; each appends to `assignments.txt` with escaped newline.
6. Submit resolution remarks → status `RESOLVED`, completed timestamp recorded.
7. View “Completed work” / own history.

**Error paths:** accepting someone else's assignment → 403; resolving before accepting → 400; invalid transition → 400.

### 5.3 Administrator journey — triage to report

1. Sign in → `/admin-dashboard.html`.
2. Create maintenance staff account (role forced server-side).
3. Review all issues; search/filter by keyword, category, status, priority.
4. Optionally request AI priority/category/duplicates/insights; AI result clearly labelled advisory.
5. Set final priority; assign an active staff member (status → `ASSIGNED`), or reassign from `IN_PROGRESS` to another active staff member.
6. Monitor status; if needed apply a legal transition or reassign.
7. View analytics; generate a `.txt` report saved under `reports/`.
8. Review AI history and student feedback.

**Error paths:** assign inactive staff → 400; invalid status jump `SUBMITTED → RESOLVED` → 400; deactivate self/last admin → 400.

## 6. Core features

| Feature | Purpose | Role | Backend owner | Data | Validation | Error handling | Test |
|---|---|---|---|---|---|---|---|
| Registration | Create student account | Student | `UserManager.registerStudent` | `User[]`, `users.txt` | Email format, unique email/matric, password ≥8 with letter+digit | `ValidationException` → 400 | TC-AUTH-01 |
| Auth/session | Identify user | All | `ApiRouter`, `SessionManager` | `Session[]` | Active account, token expiry 30 min | `AuthorizationException` → 401 | TC-AUTH-02/03 |
| Issue submission | Report problem | Student | `IssueManager.submit` | `CampusIssue[]`, `history.txt` | Whitelisted category, length limits | `ValidationException`, `StorageException` | TC-STU-02 |
| Own issue tracking | See status/updates | Student | `IssueManager` loops | `issues.txt`, `history.txt` | Ownership check | `NotFoundException`/403 | TC-STU-03..05 |
| Feedback | Rate resolution | Student | `IssueManager.addFeedback` | `feedback.txt` | Resolved/closed, one per issue, rating 1–5 | 400/409 | TC-STU-06 |
| Assignment queue | See assigned work | Staff | `AssignmentManager` | `assignments.txt` | Owner filter | 403 | TC-STF-01 |
| Work updates | Record progress/resolution | Staff | `AssignmentManager` | `assignments.txt`, `issues.txt` | Accepted record, legal transition | 400 | TC-STF-03..07 |
| Admin triage | Prioritise/assign | Admin | `IssueManager`, `AssignmentManager` | all | Active staff, status rules | 400 | TC-ADM-05/06 |
| Analytics/reports | Management evidence | Admin | `ReportGenerator` | arrays → `reports/*.txt` | Admin-only, safe filename | 403/400 | TC-ADM-08/09 |
| AI assist | Advisory support | All/Admin | `AIHelper` | `ai_analysis.txt`, `ai_log.txt` | Prompt bounds, rate cap | `AIServiceException` fallback | TC-AI-01..09 |

## 7. MVP scope

**Included:** the three role journeys above; eight categories; seven statuses with transition table; plain arrays with counters; text-file load/save/restart; reports; six AI generation features with fallback/logging; GUI served by Java; optional `Scanner` console mode; documentation and test plan.

**Not included in MVP:** email/SMS notifications, file uploads/images, real-time push, maps, payments, external identity providers, multi-language, mobile native app, database, cloud deployment.

## 8. Functional requirements

Full FR IDs are in `REQUIREMENTS.md` §2. Summary:

- **FR-S-01..09** Student registration, auth, profile, submit, view/search/track own issues, view AI, feedback.
- **FR-M-01..09** Staff auth, assigned queue, details, accept/decline, progress, actions, resolution, completed history.
- **FR-A-01..12** Admin auth, user management, create staff, full review/search, priority, assignment, monitoring, analytics, reports, AI history, feedback review.
- **FR-AI-01..07** Category, priority, summary, duplicates, insights, campus summary, fallback+logging.

All operations require backend validation and authorization; frontend checks are convenience only.

## 9. Non-functional requirements

| Category | Requirement |
|---|---|
| Performance | API responses for array sizes in `DECISIONS_AND_CONSTRAINTS.md` D-05 under 2 seconds on localhost; linear scans acceptable. |
| Reliability | Missing/corrupt `.txt` files skipped with log; app still starts. |
| Security | PBKDF2 hashes, bearer sessions, backend role/ownership checks, no secret leakage. |
| Compatibility | Java 17 target; VS Code and NetBeans compile; Windows path handling. |
| Maintainability | Javadoc on classes/key methods; consistent 4-space indentation; docs co-located. |
| Accessibility | WCAG 2.1 AA basics: labelled inputs, visible focus, contrast, `aria-live` alerts. |
| Auditability | Issue history and `ai_log.txt` record meaningful events. |
| Academic | No Collections Framework object storage, no frameworks, GUI + Scanner mode. |

Detailed NFR IDs: `REQUIREMENTS.md` §3.

## 10. Acceptance criteria

A release is accepted only when:

1. Each FR has a positive test passing and a negative test where a rule exists.
2. All three role journeys complete in the GUI with backend data.
3. Restart preserves users, issues, assignments, history, feedback and AI analyses.
4. Reports and `ai_log.txt` are created on disk with documented formats.
5. AI fallback is demonstrated with blank key and the app remains functional.
6. `javac -Xlint:all` has no correctness warnings.
7. Traceability matrix in `REQUIREMENTS.md` §5 is updated with evidence.
8. No forbidden collection/framework appears in a repository grep.

## 11. SDG contribution

### 11.1 SDG 11 — Sustainable Cities and Communities (primary)

CampusCare makes campus infrastructure issues visible and traceable. Faster repair of lighting, plumbing, cleanliness and internet faults improves safe, inclusive and sustainable campus living. Analytics and reports help management identify recurring problems and allocate maintenance resources better.

### 11.2 SDG 16 — Peace, Justice and Strong Institutions (secondary)

The system strengthens institutional processes through role-based access, an auditable issue history, transparent status transitions, documented feedback review and consistent rules applied to every user. No user can bypass priority or assignment decisions through the interface.

## 12. Dependencies and assumptions

- Evaluator supplies `config.txt` with an AI endpoint/model/key or leaves key blank to test fallback.
- No real student records are shipped; sample data is fictional.
- Group identity fields in the FOP report are placeholders until the user supplies them.
- AI provider response shape is unknown; `AIHelper` supports several common text keys and raw-body fallback.
