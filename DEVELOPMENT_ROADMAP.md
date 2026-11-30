# DEVELOPMENT_ROADMAP.md — CampusCare

## 1. How to use this roadmap

Work strictly in phase order. A phase may not start until the previous phase's exit gate is met. Every phase maps to a `PROJECT_MASTERPLAN.md` milestone and to test IDs in `docs/TEST_PLAN.md`. Do not begin implementation before the user approves P0.

## 2. P0 — Documentation and approval

**Status:** complete. User approval was recorded on 2026-11-27.

| Task | Output | Owner seat |
|---|---|---|
| Read brief, FOP template, AI requirements | This doc set | All |
| Resolve Scanner vs GUI conflict | D-01 | Lead |
| Define arrays, files, API, status rules | `docs/DATA_SCHEMA.md`, `docs/API_SPEC.md` | Domain |
| Define UI tokens and screen inventory | `docs/DESIGN_SYSTEM.md`, `docs/PRD.md` | Frontend |
| Define tests and traceability | `docs/TEST_PLAN.md`, `REQUIREMENTS.md` | QA |
| Cross-check consistency | Registry rule §5 | Lead |
| User approval | Explicit message in chat | User |

**Exit gate:** user approved the architecture and Q1–Q6/Q10 on 2026-11-27; Q7–Q9 remain deferred and non-blocking.

## 3. P1 — Skeleton, config and one-process launch

**Status:** complete on 2026-11-27; smoke tests passed.

| Task | Files | Test |
|---|---|---|
| Create package skeleton and empty class stubs with Javadoc | `src/main/java/campuscare/**` | TC-REG-02 |
| Add `config.example.txt` and gitignore rule | root | TC-SEC-04a |
| Implement `AppConfig` parser (`key=value`) | `AppConfig.java` | TC-FIO-05 |
| Implement `Main` server startup + static file handler | `Main.java` | TC-UI-00 |
| Add `Scanner` diagnostic menu stub (`--console`) | `Main.java` | TC-CON-00 |
| Add minimal `index.html` health screen | `frontend/index.html`, `frontend/css/styles.css`, `frontend/js/api.js` | TC-UI-00 |
| Implement `JsonUtil.escape/build/parseFlat` | `JsonUtil.java` | TC-API-02 |
| Implement `GET /api/health` | `ApiRouter.java` | TC-API-01 |

**Exit gate:** `http://localhost:8080/` loads; `/api/health` returns `{"status":"OK"}`; `javac --release 17 -Xlint:all` clean.

**P1 verification (2026-11-27):** `javac --release 17 -Xlint:all` produced no warnings; `/` returned 200 HTML; CSS and JS returned 200 with correct MIME types; `/api/health` returned 200 with `{"status":"OK","project":"CampusCare"}`; unknown API path returned the documented JSON error envelope; encoded static traversal returned 404; `--console` accepted choices 1, 2 and 0 via `Scanner`; `data/` and `reports/` were created at startup.

## 4. P2 — Models, arrays and file I/O

**Status:** complete on 2026-11-27; persistence harness and server smoke test passed.

| Task | Files | Test |
|---|---|---|
| Implement abstract `User` + three subclasses with overrides | `model/` | TC-OOP-02 |
| Implement remaining models | `model/` | TC-OOP-01 |
| Implement `FileManager` encode/decode/read/write/append/backup | `FileManager.java` | TC-FIO-01, 03, 04 |
| Implement `UserManager` with `User[]`/`userCount` | `manager/` | TC-ARR-01, 03 |
| Implement `IssueManager` with four arrays/counters | `manager/` | TC-ARR-01, 04 |
| Implement `AssignmentManager` with record array/counter | `manager/` | TC-ARR-02 |
| Implement `SessionManager` with session array/counter | `manager/` | TC-SEC-01 |
| Implement exception classes | `exception/` | TC-OOP-03 |
| Implement `SecurityUtil` PBKDF2 | `SecurityUtil.java` | TC-SEC-05 |
| Wire managers into `Main` startup/shutdown and inject into `ApiRouter` | `Main.java`, `ApiRouter.java` | TC-FIO-02 |

**Exit gate:** load → mutate → save → restart → reload verified with sample `.txt` files; capacity full throws `StorageException`.

**P2 verification (2026-11-27):** `javac --release 17 -Xlint:all` produced no errors or warnings after fixing the `StandardCopyOption` import and the `NotFoundException` signatures in `AssignmentManager`. A temporary harness against `build/p2test/data` executed 30 checks across 19 documented test IDs with zero failures (evidence: `docs/evidence/P2_harness_output.txt`): missing files start empty; sequential IDs and subclass overrides; PBKDF2 with no plaintext and duplicate-email rejection; issue submit, ownership filter and escaping round trip; assignment, acceptance, actions and resolution; feedback and AI analysis storage; reassignment marks the old record `REASSIGNED` and writes `IN_PROGRESS` as the history `fromStatus`; illegal transition and missing issue rejected; session role check, AI rate limit and shift-left revocation; backups written; corrupt line skipped with a WARN; all stores reloaded with correct counters after a fresh manager instance; 501st issue throws `StorageException` while the count stays at 500. After wiring, the server still returned 200 HTML at `/`, 200 JSON at `/api/health`, and 404 for encoded static traversal.

## 5. P3 — Authentication and authorization

| Task | Endpoint(s) | Test |
|---|---|---|
| Student self-registration | `POST /api/auth/register` | TC-AUTH-01 |
| Login + token issue | `POST /api/auth/login` | TC-AUTH-02 |
| Logout + token removal | `POST /api/auth/logout` | TC-AUTH-03 |
| Current user | `GET /api/auth/me` | TC-SEC-01 |
| Role/ownership guard in `ApiRouter` | all | TC-SEC-02, 03 |
| Profile read/update + admin user list | `GET`/`PUT /api/profile`, `GET /api/admin/users` | TC-STU-01, TC-ADM-01 |
| Read-only issue ownership slice | `GET /api/issues/mine`, `GET /api/issues/{id}`, `GET /api/issues/{id}/history` | TC-STU-03, TC-STU-05, TC-STF-02 |
| Browser sign-in and registration screens | `login.html`, `register.html`, `js/api.js`, `js/auth.js` | TC-UI-00, TC-UI-01 |
| Required `Scanner` console menu | `Main --console` | TC-CON-00, TC-CON-01 |

**Exit gate:** unauthenticated 401; wrong role 403; student cannot read another student's issue; console menu demonstrated.

**P3 verification (2026-11-27):** `javac --release 17 -Xlint:all` is clean and `node --check` passes for `frontend/js/api.js`, `frontend/js/auth.js` and `frontend/js/app.js`. A 35-check HTTP run against the running server passed with zero failures (evidence: `docs/evidence/P3_http_output.txt`): registration returns 201/`STU0003` and 409 on duplicate email with `field:"email"`; passwords are hashed in `users.txt`; login returns a token, role and dashboard route and rejects wrong passwords/inactive accounts with a generic 401; missing or revoked tokens return 401; profile PUT persists; admin user list omits password hash and salt; 400/401/403/404/405 error envelopes map correctly; student-owned, assigned-staff and admin issue reads follow the ownership rule while another student's issue returns 403; `/login.html`, `/register.html` and the auth JavaScript load as static files; a restart invalidates old tokens while users and issues reload. The Scanner menu sign-in, current user, own-issues and sign-out actions passed with evidence at `docs/evidence/P3_console_output.txt`. The issue mutation endpoints followed in P4 and the role dashboards in P7; both are now complete.

## 6. P4 — Issue lifecycle

| Task | Endpoint(s) | Test |
|---|---|---|
| Submit issue + initial history | `POST /api/issues` | TC-STU-02 |
| Own issues/search/history | `/api/issues/mine`, `/api/issues/{id}`, `/api/issues/{id}/history` | TC-STU-03..05 |
| Admin user create/status guards | `POST /api/admin/users`, `PUT /api/admin/users/{id}/status` | TC-ADM-01, 02 |
| Admin review/search/priority | `/api/admin/issues*`, `PUT .../priority` | TC-ADM-03..05 |
| Assignment + accept/decline | `/api/admin/issues/{id}/assign`, `/api/staff/issues/{id}/accept|decline` | TC-ADM-06, TC-STF-03, 04 |
| Progress/actions/resolve | `/api/staff/issues/{id}/progress|actions|resolve` | TC-STF-05..07 |
| Status transition validation | shared | TC-ADM-07 |
| Feedback after resolution | `POST /api/issues/{id}/feedback` | TC-STU-06, TC-ADM-10 |

**Exit gate:** full happy path SUBMITTED → UNDER_REVIEW → ASSIGNED → IN_PROGRESS → RESOLVED → CLOSED works; invalid transitions rejected.

**P4 verification (2026-11-27):** `javac --release 17 -Xlint:all` is clean, and a 50-check HTTP run passed with zero failures (evidence: `docs/evidence/P4_http_output.txt`). It drove two new submissions through the full lifecycle: invalid title/category were rejected with the correct `field`, admin filters (keyword/category/status/priority) returned the right subset and an unknown filter returned 400, `SUBMITTED → CLOSED` was rejected while `SUBMITTED → UNDER_REVIEW` and `RESOLVED → CLOSED` succeeded, priority `CRITICAL` was accepted and `URGENT` rejected, inactive staff and duplicate assignment returned 400/409, and role-spoofed staff creation was forced to `MAINTENANCE_STAFF` with self-deactivation rejected. Staff accept/progress/actions/resolve worked with 10/1000/1001-character boundaries; the owner submitted feedback once (409 on the second attempt) while a second student was refused 403. History and completed work-history both persisted across a restart, and old tokens were invalid. The P2 harness (30/30) and P3 HTTP run (35/35) were re-run after the changes and still pass.

**2026-11-30 gap-closure addendum (post-P8):** after the original P4 verification,
`PUT /api/issues/{id}` and `DELETE /api/issues/{id}` added reporter-owned edit and
withdrawal while the status remains `SUBMITTED`; withdrawal deletes the issue and
its history, feedback, analysis and assignment rows with shift-left loops and adds
no `WITHDRAWN` status. `POST /api/admin/administrators` was also added with forced
`ADMINISTRATOR` role and Java-side confirmation, department and clearance checks.
`TC-STU-07a/b/c`, `TC-ARR-04` and `TC-ADM-02c` passed in the 2026-11-30 re-test
(78 PASS / 0 FAIL, `docs/evidence/2026-11-30_full_api_output.txt`). The original
P4 scope is unchanged.

## 7. P5 — AI integration

| Task | Files / endpoint | Test |
|---|---|---|
| Implement `AIHelper.ask` + manual JSON | `AIHelper.java` | TC-AI-01 |
| Implement `extractReplyText` fallbacks | `AIHelper.java` | TC-AI-01 |
| Category + priority suggestions | `/api/ai/category`, `/api/ai/priority` | TC-AI-01, 02 |
| Complaint summary | `/api/ai/summary` | TC-AI-03 |
| Duplicate identification | `/api/ai/duplicates` | TC-AI-04 |
| Store `AIAnalysis` + append `ai_log.txt` | `IssueManager`, `FileManager` | TC-AI-09 |
| Insights + campus summary | `/api/ai/insights`, `/api/ai/campus-summary` | TC-AI-07 |
| Fallback with blank key and no network | all AI endpoints | TC-AI-08 |
| Stored analyses by issue + admin history | `GET /api/issues/{id}/ai`, `GET /api/admin/ai/history` | TC-AI-05, 07 |
| Role guard and 10-per-10-minute session limit | all AI endpoints | TC-AI-10, TC-SEC-03 |

**Exit gate:** all six AI generation features produce logged replies when configured; with `apiKey=` blank, fallback shown and submit/view/assign still work.

**P5 verification (2026-11-27):** `javac --release 17 -Xlint:all` is clean. A 9-check extraction harness (`docs/evidence/P5_ai_extract_output.txt`) confirmed the manual JSON parser handles flat `text`/`content`, nested `output`, nested `choices`, raw text, escaped newlines, unrecognised JSON, empty and null bodies without a library. With no `config.txt`, a 25-check HTTP run (`docs/evidence/P5_fallback_output.txt`) showed all six endpoints returning HTTP 200 with `aiAvailable:false`, an empty `reply`, an empty `analysisId`, `advisory:true` and the documented fallback message; a student calling the admin-only priority endpoint got 403, a `GET` got 405, a blank description was rejected before any AI call, the 11th request in a fresh session got 429 `RATE_LIMITED`, issue/admin analysis reads enforced ownership, 16 FALLBACK lines were logged with no key, and submit/review/assign plus a restart still worked. A 15-check success run (`docs/evidence/P5_success_output.txt`) used a **local mock provider and a placeholder key** (D-06; no real credential) to verify all six features return logged replies with `analysisId`, stored prompts stay ≤4000 characters, issue and admin history list the analyses, and an AI suggestion of `CRITICAL` left the stored priority at `HIGH`. A 7-check fault run (`docs/evidence/P5_provider_fault_output.txt`) covered an unreachable endpoint, HTTP 500, an empty body and JSON with no extractable text; each returned the documented 200 fallback and a `FALLBACK` log line with no key. The P2 harness (30/30), P3 HTTP (35/35) and P4 HTTP (50/50) were re-run afterwards and still pass. At the end of P5, real-provider verification remained blocked; the approved P8 run later passed with a local Gemini key (§10).

## 8. P6 — Reports, analytics and feedback

| Task | Endpoint(s) | Test |
|---|---|---|
| Compute analytics by status/category/priority | `/api/admin/analytics` | TC-ADM-08 |
| Generate report file | `POST /api/admin/reports` | TC-ADM-09 |
| List saved reports via `File.list()` array | `GET /api/admin/reports` | TC-ADM-09 |
| Admin feedback review | `GET /api/admin/feedback` | TC-ADM-10 |

**Exit gate:** report `.txt` appears in `reports/` with correct counts and survives restart.

**P6 verification (2026-11-27):** `javac --release 17 -Xlint:all` is clean, and a 31-check HTTP run passed with zero failures (`docs/evidence/P6_http_output.txt`). Twelve seeded issues produced exact analytics counts by status, category and priority, and role guards/wrong-method checks returned 403/405. All three report types saved files with unique D-14 names; the issue report contained the tabular count sections and issue list, the analytics report contained the same counts, and the `ai-summary` report used a safe fallback narrative with the blank key and logged one `CAMPUS_SUMMARY|FALLBACK` line without any key material. `../evil` and a missing `reportType` returned 400 with `field:"reportType"`, student report access returned 403, and a rapid repeat report kept a different file name. After driving one issue through assign/accept/resolve, `GET /api/admin/feedback` returned the rating and comment while student access returned 403. Reports, analytics counts and feedback all survived a restart, and sessions were re-authenticated. The P2 harness (30/30), P3 HTTP (35/35), P4 HTTP (50/50) and all P5 runs were re-run afterwards and still pass. P7 role dashboards are now complete; P8 real-provider AI verification later passed with Gemini, while ZIP/report/video were excluded by the user.

**2026-11-30 gap-closure addendum (post-P8):** `GET /api/admin/reports/{fileName}`
was implemented after the original P6 verification. It requires an admin bearer
session, accepts only names already returned by the `File.list()`-based
`listReports()` whitelist via `ReportGenerator.readReport`, and returns UTF-8
`text/plain` as an attachment with `nosniff` and `no-store` headers. `TC-ADM-09b`
and `TC-SEC-04` passed in the 78 PASS / 0 FAIL re-test
(`docs/evidence/2026-11-30_full_api_output.txt`); the downloaded copy is retained
as `docs/evidence/2026-11-30_downloaded_report.txt`. The original P6 scope is
unchanged.

## 9. P7 — Frontend completion

**Status:** complete on 2026-11-28. The user approved the 17-screen plan, the shared
`ai-results.html` screen, the Staff management vs User management split and the
client-side-only Active/Completed staff filter.

| Task | Screen group | Test |
|---|---|---|
| Landing, sign-in, register, role redirect | `index.html`, `login.html`, `register.html`, `js/auth.js` | TC-UI-01, TC-UI-04 |
| Student dashboard, issues, submit, detail, feedback | `student-*.html`, `submit-issue.html`, `feedback.html` | TC-UI-05, TC-STU-02..06 |
| Staff dashboard, assigned issues, task, completed work | `staff-*.html` | TC-UI-07, TC-STF-01..08 |
| Admin dashboard, issues, users, staff, feedback, reports, AI | `admin-*.html` | TC-UI-06, TC-UI-08, TC-ADM-01..10 |
| Shared advisory AI screen | `ai-results.html`, `js/ai.js` | TC-UI-05, TC-AI-08 |
| Shared `api.js` fetch wrapper + token handling | `js/api.js` | TC-SEC-01 |
| Shared shell, route guard and role navigation | `js/app.js` | TC-UI-02, TC-UI-04 |
| Design tokens, responsive CSS, accessibility | `css/styles.css` | TC-UI-02, TC-UI-09 |
| Loading/empty/error/fallback/validation states | all pages | TC-UI-03, TC-UI-09 |

**P7 verification (2026-11-28):** `node --check` passed for every frontend JavaScript file
and `javac --release 17 -Xlint:all` exited 0 with no warnings. A 50-check HTTP run passed
with zero failures (`docs/evidence/P7_http_output.txt`): all 17 screens and seven script
assets serve as 200 HTML/JavaScript, encoded static traversal is rejected, login returns
the three documented dashboard routes, protected routes still require a token, and the
full submit → triage → assign → accept → progress → action → resolve → feedback →
feedback-review chain works through the same endpoints as the API harnesses. Browser
verification covered student validation and AI fallback, issue `ISS0002` submission and
detail/history, shared AI results, My issues filter/clear, duplicate feedback 409,
staff login and Active/Completed filter, admin triage/priority/assignment with AI fallback,
staff acceptance/progress/action/resolution, feedback review, user and staff management
(including a new `STF0003`), report generation and AI insights fallback. Screenshots are
in `docs/evidence/P7_*.png`. P7 added no backend endpoint, no AI provider key and no
frontend authorization decision; the only late code fix was the client-side `PAGES`
entry for `ai-results.html` and immediate display of saved staff progress/action notes.

**2026-11-30 addendum:** a student profile screen (`profile.html`) was added to close the
FR-S-03 GUI gap; `GET`/`PUT /api/profile` now return/show `matricNumber` and
`residentialCollege` for students. A browser null-safety crash on the redesigned landing page
was also fixed. Both changes passed the 2026-11-30 re-test in `TEST_REPORT.md` §9.

**2026-11-30 gap-closure addendum (post-P8):** the student detail page gained Edit
report and Withdraw report controls while the issue is `SUBMITTED`, with confirmation
and a “Report withdrawn.” notice on `student-issues.html`; `admin-staff.html` gained
a Create administrator form and `admin-reports.html` a Download button. `api.js`
gained `deleteJson` and `getText`. Browser IDs `TC-UI-11`, `TC-UI-12` and `TC-UI-13`
cover these journeys in `docs/evidence/2026-11-30_gap_gui_output.txt`: all controls
completed with zero uncaught JavaScript errors and expected 404s only for withdrawn
or missing issue IDs. The matching API re-test was 78 PASS / 0 FAIL. The original
P7 screen inventory and scope are unchanged.

**Exit gate:** every role journey completes in the browser with backend-driven data; no
business logic or authorization decision in JS; backend ownership and transition rules
still apply. Achieved on 2026-11-28 and re-verified on 2026-11-30. P8 real-provider AI
verification later passed with local Gemini; ZIP, report and video were excluded by the user.

## 10. P8 — Test, fix, package

**Status:** complete for the user-approved limited scope on 2026-11-28. The user
approved P8 but explicitly excluded the submission ZIP, FOP report, video link/MP4,
Q7 details and Q9 platform. The completed work is real-provider AI success verification
with a local evaluator-supplied `config.txt`; the user subsequently approved Gemini free
tier with model `gemini-3.5-flash-lite` as D-06, and no real key is committed.

| Task | Output | Test |
|---|---|---|
| Prepare redacted real-provider verification | `tools/verify-real-ai.ps1`, `docs/REAL_AI_VERIFICATION.md` | TC-AI-01..07, TC-AI-09 |
| Clean build with `-Xlint:all` | Build log in redacted evidence | TC-REG-02 |
| Restart persistence after real AI calls | Redacted evidence | TC-FIO-02 |
| Remove real key from working tree | Git grep and evidence redaction check | TC-SEC-04a |
| Submission ZIP / FOP report / video | Not requested in current scope | Deferred by user |

**Exit gate for approved scope:** passed on 2026-11-28. Real-provider success was verified
with a local free-tier key, no key was committed, and all P0–P7 harnesses remain green.
Redacted evidence: `docs/evidence/P8_real_ai_output.txt` (`FINAL RESULT: PASS`, 21/21
checks). The original full-deliverable exit gate remains documented but out of scope by
user direction.

## 11. Suggested week-by-week allocation (four members)

This is a planning suggestion, not a lecturer requirement.

| Week | Focus | Parallel work |
|---|---|---|
| 1 | P0 approval + P1 skeleton | Lead config, Frontend hello page, QA test skeleton |
| 2 | P2 models/arrays | Domain persistence, Lead router stubs, Security hashing |
| 3 | P3 auth + console | QA auth tests, Frontend login/register |
| 4 | P4 issue submission/review | Frontend student screens, QA lifecycle tests |
| 5 | P4 assignment/resolution | Frontend staff screens, QA transition tests |
| 6 | P5 AI success path | Frontend AI states, QA prompt/log tests |
| 7 | P5 fallback + P6 reports | Frontend admin screens, QA failure tests |
| 8 | P7 integration polish | Accessibility, responsive, screenshots |
| 9 | P8 full regression | ZIP/report/video prep |
| 10 | Submission rehearsal | Video recording and final checks |

## 12. Definition of done per task

- Compiles and runs.
- Matching test case executed and recorded.
- Commented code.
- All affected docs updated.
- Evidence screenshot/file captured for FOP report.
- No forbidden collection or framework introduced.

## 13. Post-P8 local audit workstream (2026-11-28 to 2026-11-30)

These phases are a separate local audit and verification workstream, not additional
implementation milestones. Phase numbering below is local to `PROJECT_AUDIT_REPORT.md`.

| Audit phase | Output | Status / gate |
|---|---|---|
| 1 — read-only inspection | Source, docs, config structure and data inventory | Complete |
| 2 — initial audit | `PROJECT_AUDIT_REPORT.md` | Complete |
| 3 — requirement matrix | Source-level evidence for every requirement | Complete |
| 4 — executed verification | 54/0 API, 7/0 console, 13/0 AI failures, 21/0 real provider, browser journeys | Complete |
| 5 — defect fixes | AI ownership, password trim, status/assignment consistency, capacity rollback, guarded AI storage; 10/0 fix harness | Complete |
| 6 — local security review | `docs/SECURITY_CHECKLIST.md` §15 | Complete |
| 7 — gap closure and retest | Student edit/withdraw, administrator creation, authenticated report download; addenda in P4/P6/P7 above | Complete — 78 PASS / 0 FAIL in `docs/evidence/2026-11-30_full_api_output.txt`; browser `docs/evidence/2026-11-30_gap_gui_output.txt`; clean static gates in `docs/evidence/2026-11-30_static_gaps_output.txt` |

Public deployment was cancelled and removed from the plan on 2026-11-30. The implementation
milestones P0–P8 remain complete. No external resource has been created.
