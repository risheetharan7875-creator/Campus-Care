# TEST_PLAN.md — CampusCare

## 1. Testing objectives

Verify that every mandatory academic requirement and every CampusCare feature works, fails safely, survives restart and is demonstrable in the FOP report/video. No feature is claimed complete until its test case below is executed and recorded.

## 2. Test environment and data

| Item | Value |
|---|---|
| JDK | Java 17 (or 21) |
| IDE | VS Code; verify compile in NetBeans |
| Browser | Chrome/Edge current |
| Base URL | `http://localhost:8080` |
| Config for success tests | `config.txt` with working endpoint/model/key (supplied by evaluator) |
| Config for fallback tests | `config.txt` with `apiKey=` blank, or network disabled |
| Data reset | Delete `data/*.txt`, `data/backup/*`, `reports/*` before a clean run |

D-06 selects Gemini free tier with model `gemini-3.5-flash-lite`, approved by the user
on 2026-11-28. P5 success evidence remains the historical local-mock proof; fallback
evidence used a blank key and provider faults. P8 real-provider success used the
evaluator's local Gemini key in gitignored `config.txt` and the redacted runbook in
`docs/REAL_AI_VERIFICATION.md`. Never commit that file.

Fictional test accounts (never real data):

| ID | Role | Email | Password |
|---|---|---|---|
| `STU0001` | STUDENT | ahmad@student.edu.my | Campus123 |
| `STU0002` | STUDENT | meera@student.edu.my | Campus123 |
| `STF0001` | MAINTENANCE_STAFF | ravi@staff.edu.my | Campus123 |
| `ADM0001` | ADMINISTRATOR | admin@campus.edu.my | Campus123 |

Fictional issue: `ISS0001` — “Lamp out in Block A corridor”, Electrical, Block A Level 2, description ≥10 chars.

## 3. Test types

| Type | Scope | Automated/manual |
|---|---|---|
| Unit | Individual manager/validator methods via small Java test harness | Manual Java `main` harness (no JUnit dependency) |
| Integration | Manager + `FileManager` + arrays | Manual harness |
| API | HTTP requests via `curl` or browser devtools | Manual/scripted |
| GUI | Browser journeys per role | Manual |
| Persistence | Save/load/restart/corrupt/missing files | Manual |
| Security | Auth/authorization/secrets/path traversal | Manual |
| AI | Success, fallback, logging, rate limit | Manual |
| Regression | Re-run after each phase | Manual |
| UAT | Four-member role walkthrough | Manual |

## 4. Unit and integration tests

| ID | Area | Scenario | Steps | Expected result |
|---|---|---|---|---|
| TC-ARR-01 | Arrays | All seven stores use plain arrays + counters | Inspect source and run harness add/search/delete | Zero forbidden collection types; add loops for duplicate check then `count` increases by 1; search/delete use `for` loops |
| TC-ARR-02 | Arrays | Capacity full | Fill `issues` to 500, submit 501st | `StorageException`; `issueCount` stays 500; no overwrite |
| TC-ARR-03 | Java Fundamentals | ID generation with counters | Register 3 students | IDs `STU0001`, `STU0002`, `STU0003`; arithmetic expression correct |
| TC-ARR-04 | Arrays | Application delete shift-left | Withdraw a `SUBMITTED` issue, check its child rows, then revoke a middle session | Issue/history/feedback/analysis/assignment counters decrement with no gaps and tail slots null; remaining sessions keep order after shift-left |
| TC-OOP-01 | Class | Model constructors/getters | Instantiate all 10 models | Fields accessible; no null required fields |
| TC-OOP-02 | Inheritance/polymorphism | Upcast each subclass to `User`, call overrides | `User u = new Student(...); u.getDashboardRoute()` | Correct route/permissions/description per runtime type |
| TC-OOP-03 | Exceptions | Throw/catch each custom exception | Harness calls invalid ops inside try/catch | Each exception caught, message clear, no crash |
| TC-FIO-01 | File I/O | Encode/decode escaping | Write text containing `|`, `\`, newline | Read back identical string |
| TC-FIO-05 | Config | Parse `config.txt` with comments/blank lines | Load config | Correct port/dataDir/endpoint/key; missing key returns blank |

## 5. API tests

| ID | Endpoint | Scenario | Request | Expected |
|---|---|---|---|---|
| TC-API-01 | `/api/health` | Positive GET | GET | 200 `{"status":"OK"}` |
| TC-API-02 | `/api/issues` | Invalid JSON field | title = `""` | 400 `VALIDATION_ERROR`, `field:"title"` |
| TC-API-03 | `/api/issues/{id}` | Unknown ID | `ISS9999` | 404 `NOT_FOUND` |
| TC-API-04 | `/api/admin/issues` | Wrong method | GET to assign endpoint | 405 `METHOD_NOT_ALLOWED` |
| TC-API-05 | `/api/issues/mine` | Malformed percent escape | Raw `?keyword=%ZZ` | HTTP 400 with no stack trace or provider detail |
| TC-AUTH-01 | `/api/auth/register` | Valid student | §6.1 of API_SPEC | 201 with `STU0003`; password hashed in file |
| TC-AUTH-01b | `/api/auth/register` | Duplicate email | Same email twice | 409 `CONFLICT` |
| TC-AUTH-02 | `/api/auth/login` | Valid | correct credentials | 200 token/role/dashboardRoute |
| TC-AUTH-02b | `/api/auth/login` | Wrong password | wrong password | 401 generic message |
| TC-AUTH-03 | `/api/auth/logout` | Valid then reuse token | logout, then `/api/auth/me` | First 200; second 401 |

## 6. Student role tests

| ID | Scenario | Steps | Expected |
|---|---|---|---|
| TC-STU-01 | View/update profile | GET then PUT name/college | 200; email/matric unchanged; saved to file |
| TC-STU-02 | Submit issue | Valid payload from §6.2 API_SPEC | 201, status SUBMITTED, priority MEDIUM, history entry |
| TC-STU-02b | Invalid category | category `Magic` | 400, no issue created |
| TC-STU-02c | Boundary title | 4 chars / 5 chars / 120 / 121 chars | 400, 201, 201, 400 |
| TC-STU-03 | View own issues | GET `/api/issues/mine` as STU0001 | Only STU0001 issues returned |
| TC-STU-04 | Search/filter | keyword `lamp`, category `Electrical`, status `SUBMITTED` | Matching own issues only; no match → `[]` 200 |
| TC-STU-05 | Track status/history | Submit then admin transitions | History shows SUBMIT → UNDER_REVIEW etc. |
| TC-STU-06 | Feedback | Before resolution and after CLOSED | Before: 400; after: 201 rating 1–5; second attempt 409 |
| TC-STU-07a | Edit own report | PUT valid fields while status is `SUBMITTED` | 200; title/description/category/location and `updatedAt` saved; `EDIT` history row; invalid category 400 |
| TC-STU-07b | Protected edit/withdraw | Non-owner, wrong role and any status other than `SUBMITTED` | 403 for non-owner/wrong role; 400 after review status change; no mutation |
| TC-STU-07c | Withdraw own report | DELETE an owner's `SUBMITTED` issue | 200; issue and child rows removed; other student denied; later GET 404; no `WITHDRAWN` status |

## 7. Staff role tests

| ID | Scenario | Steps | Expected |
|---|---|---|---|
| TC-STF-01 | Assigned queue | GET as STF0001 | Only assigned records |
| TC-STF-02 | Issue detail | GET assigned issue | 200 with text; unassigned issue → 403 |
| TC-STF-03 | Accept | POST accept on ASSIGNED issue | record accepted=true, state ACCEPTED, issue IN_PROGRESS |
| TC-STF-04 | Decline | Reason 9, 10, 500, 501 chars | 400, 201, 201, 400; issue returns UNDER_REVIEW |
| TC-STF-05 | Progress | PUT 10-char and 1000-char notes | 200; longer than 1000 → 400 |
| TC-STF-06 | Actions | POST two actions | Both present in `actions` field with escaped newline |
| TC-STF-07 | Resolve | Valid remarks on IN_PROGRESS | issue RESOLVED, completedAt set; before accept → 400 |
| TC-STF-08 | Completed work/history | GET work-history | Only own COMPLETED records |

## 8. Administrator role tests

| ID | Scenario | Steps | Expected |
|---|---|---|---|
| TC-ADM-01 | User list/status | GET users; deactivate STF0001; deactivate self; deactivate last admin | No hashes returned; staff deactivated; self/last-admin → 400 |
| TC-ADM-02 | Create staff | Valid payload; duplicate email; role spoof `ADMINISTRATOR` in body | 201 STF0002; 409; role forced to MAINTENANCE_STAFF |
| TC-ADM-02c | Create administrator | POST valid body; role spoof; mismatch; duplicate; student caller | 201 forced `ADMINISTRATOR`; 400/409 as applicable; student 403; no escalation |
| TC-ADM-03 | Review all issues | GET `/api/admin/issues` | All issues across students |
| TC-ADM-04 | Search/filter | Combine category + status + priority | Correct subset; invalid filter value → 400 |
| TC-ADM-05 | Priority | Set CRITICAL; set `URGENT` | 200; 400 |
| TC-ADM-06 | Assign/reassign | Active staff; inactive staff; issue in SUBMITTED; double assign; issue in IN_PROGRESS reassigned to another active staff | 201 ASSIGNED; 400; 400; 409; 201 with old record `REASSIGNED` |
| TC-ADM-07 | Status transitions | Legal path and illegal `SUBMITTED → CLOSED` | Legal 200; illegal 400 with transition message |
| TC-ADM-08 | Analytics | Seed 12 issues | Counts match arrays; tabular format |
| TC-ADM-09 | Reports | Generate and list | `.txt` in `reports/`; list shows filename; restart retains it |
| TC-ADM-09b | Authenticated report download | GET listed filename with admin bearer token | 200 UTF-8 `text/plain` attachment with `nosniff`/`no-store`; body matches saved report |
| TC-ADM-10 | Feedback review | GET feedback after TC-STU-06 | Feedback visible with rating/comment |

## 9. AI tests

| ID | Scenario | Setup | Expected |
|---|---|---|---|
| TC-AI-01 | Category suggestion | Working key | 200 `aiAvailable:true`, one valid category, `analysisId`, log entry |
| TC-AI-01b | Manual JSON extraction | Mock reply with nested `"content"` and `"text"` | Correct text extracted using `indexOf`/`substring` |
| TC-AI-02 | Priority suggestion | Working key | One of four priorities; admin still changes final value |
| TC-AI-03 | Summary | 2000-char description | Short summary; prompt ≤4000 chars |
| TC-AI-04 | Duplicates | Two similar issues with IDs | Advisory list; no automatic merge |
| TC-AI-05 | View AI analysis | Student owner vs non-owner | Owner 200; non-owner 403 |
| TC-AI-06 | AI advisory only | AI says CRITICAL | Issue priority unchanged until admin acts |
| TC-AI-07 | Insights + campus summary + history | Admin endpoints | Replies generated; admin history lists all analyses |
| TC-AI-08 | Fallback | Blank key, then no network, then HTTP 500 provider | Each returns 200 `aiAvailable:false`, clear fallback, no crash; subsequent submit/assign works |
| TC-AI-09 | AI logging | Every shown reply + fallback | `ai_log.txt` has matching `OK`/`FALLBACK` lines; no key in log |
| TC-AI-10 | Rate limit | 11 AI calls in 10 minutes | 11th → 429 `RATE_LIMITED` |

## 10. Persistence and restart tests

| ID | Scenario | Steps | Expected |
|---|---|---|---|
| TC-FIO-02 | Full restart | Create users/issues/assignments/feedback/AI; stop; restart; query | All records reappear with correct IDs and counters |
| TC-FIO-03 | Missing files | Delete `data/*.txt`, start | Empty stores, no crash, `server.log` INFO lines |
| TC-FIO-04 | Corrupt file | Add `garbage` line and truncated line to `users.txt`, start | Valid lines load; corrupt skipped + WARN; app usable |
| TC-FIO-06 | Backup | Overwrite `issues.txt` | `data/backup/<timestamp>_issues.txt` exists; latest 5 kept |
| TC-REG-01 | Regression after restart | Re-run TC-STU-02, TC-STF-03, TC-ADM-09 after restart | All pass; no duplicate IDs |

## 11. Security tests

| ID | Scenario | Steps | Expected |
|---|---|---|---|
| TC-SEC-01 | No token | Call `/api/auth/me` without header | 401 `AUTH_REQUIRED` |
| TC-SEC-02 | Ownership | STU0002 GET `ISS0001` (owned by STU0001) | 403 `FORBIDDEN` |
| TC-SEC-03 | Role | Student GET `/api/admin/users` | 403 |
| TC-SEC-04 | Authenticated report access | Download with admin token, no token, wrong role, traversal, missing name and wrong method | 200 text attachment; 401/403/400/404/405 respectively; no path escape |
| TC-SEC-04a | Secret hygiene | Inspect config, logs, API responses and source for key material | No real key; only `config.example.txt` tracked |
| TC-SEC-05 | Password storage | Inspect `users.txt`, login with wrong password | No plaintext; constant-time compare; 401 |
| TC-SEC-06 | Path traversal | Static `/../config.txt`, report name `../../x` | 404/400; no file outside allowed dirs |

## 12. GUI tests

| ID | Scenario | Expected |
|---|---|---|
| TC-UI-00 | P1 static shell | `/` loads the health screen from `frontend/` with correct CSS/JS MIME types; status shows OK after `fetch('/api/health')` |
| TC-UI-01 | All role journeys in browser | Landing → register → student → staff → admin paths complete; network tab shows `fetch` to backend |
| TC-UI-02 | Accessibility | Labels, focus rings, aria-live errors, keyboard navigation, contrast |
| TC-UI-03 | States | Loading, empty, error, 401 redirect, AI fallback banner all render correctly |
| TC-UI-04 | P7 shell and role routing | Login redirects to the Java `dashboardRoute`; each role sees only its own navigation; direct cross-role navigation is rejected by the presentation guard while the backend remains authoritative |
| TC-UI-05 | P7 student GUI journey | Invalid submit fields are highlighted; valid submit creates an issue; AI fallback banner appears; issue detail/history and shared AI results render; My issues filter/clear works; duplicate feedback shows the 409 message |
| TC-UI-06 | P7 admin triage GUI | Issue review applies `UNDER_REVIEW`, final `HIGH` priority and assignment to an active staff member; history records each action and AI advisory buttons show the fallback without changing priority |
| TC-UI-07 | P7 staff task GUI | Accepted assignment shows progress/action notes immediately; resolve sets `RESOLVED`; Completed filter shows only completed rows and backend still blocks non-owners |
| TC-UI-08 | P7 admin management GUI | User list, staff create with validation, report generation/list, AI insights fallback and feedback review all render from backend data |
| TC-UI-09 | P7 layout and states | 17 role screens plus landing/sign-in/register and the shared AI page load over HTTP; responsive CSS, labels, loading/empty/error/fallback states and client-side validation mirror are present; no JS business rules |
| TC-UI-10 | Student profile GUI | `/profile.html` loads from the student nav; GET shows name, college, email and matric; PUT saves name/college through `/api/profile` |
| TC-UI-11 | Student edit/withdraw GUI | Submit a report, edit title/description/category/location on the detail page, see the `EDIT` row, then withdraw through confirmation and see the success banner and empty list |
| TC-UI-12 | Administrator creation GUI | On `/admin-staff.html`, create an administrator with matching passwords; see the success alert and the new active `ADMINISTRATOR` row in `/admin-users.html` |
| TC-UI-13 | Report download GUI | Generate a report on `/admin-reports.html`, click Download, and receive a UTF-8 `.txt` attachment through the authenticated endpoint |
| TC-CON-00 | P1 Scanner diagnostic menu | `java ... Main --console` reads a choice with `Scanner`; configuration and launch-information options print safely; exit works; GUI remains default |
| TC-CON-01 | Scanner console | `java ... Main --console` shows text menu; login/list/generate report work after P3; GUI still default |

## 13. Boundary and negative summary

| Boundary | Values tested |
|---|---|
| Title | 4 / 5 / 120 / 121 chars |
| Description | 9 / 10 / 2000 / 2001 chars |
| Decline reason | 9 / 10 / 500 / 501 |
| Rating | 0 / 1 / 5 / 6 |
| Array capacity | capacity-1 / capacity / capacity+1 |
| Session expiry | 29 min / 31 min inactivity |
| AI window | 10 / 11 requests |
| File state | missing / empty / corrupt lines / valid |

## 14. Regression and UAT

- Run TC-API-01, TC-STU-02, TC-STU-07a/07b/07c, TC-ADM-02c, TC-ADM-06, TC-ADM-09b, TC-SEC-04, TC-AI-08 and TC-FIO-02 after each later merge (TC-REG-01/02).
- UAT: each of four members walks one role journey and signs a result table.
- Compile gate: `javac --release 17 -Xlint:all` with no correctness warnings (TC-REG-02).

## 15. Expected result recording template

| Test ID | Date | Tester | Result (Pass/Fail) | Evidence file/screenshot | Notes |
|---|---|---|---|---|---|
| TC-REG-02 | 2026-11-27 | OpenCode agent | Pass | `javac --release 17 -Xlint:all` output | No errors or warnings. |
| TC-FIO-05 | 2026-11-27 | OpenCode agent | Pass | Startup console output | Missing `config.txt` used defaults with blank key. |
| TC-API-01 | 2026-11-27 | OpenCode agent | Pass | `Invoke-WebRequest` response | 200 and `{"status":"OK","project":"CampusCare"}`. |
| TC-UI-00 | 2026-11-27 | OpenCode agent | Pass | `Invoke-WebRequest` responses | `/`, `/css/styles.css`, `/js/api.js` returned 200 with correct MIME types. |
| TC-CON-00 | 2026-11-27 | OpenCode agent | Pass | Console transcript | Menu read choices 1, 2 and 0 with `Scanner`. |
| TC-SEC-06 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P6_http_output.txt` | Static `%2e%2e%2f` path was verified during P1 startup checks; `reportType=../evil` returned 400 with `field:"reportType"`. |
| TC-ARR-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` + source grep | All stores use plain arrays/counters; no forbidden collection found. |
| TC-ARR-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | 500 issues loaded; 501st submit threw `StorageException`, count stayed 500. |
| TC-ARR-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | `STU0001`, `STU0002`, `STF0001`, `STF0002`, `ADM0001` generated. |
| TC-ARR-04 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Middle session revoked; remaining sessions kept order after shift-left. Application-record loops were added and re-tested on 2026-11-30 in the gap-closure rows below. |
| TC-OOP-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Reload rebuilt `Student`, `MaintenanceStaff` and `Administrator` from file. |
| TC-OOP-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Three `User` overrides returned correct dashboard routes. |
| TC-OOP-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | `ValidationException` and `NotFoundException` caught without crash. |
| TC-FIO-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | `|`, `\` and newline survived escape/save/reload unchanged. |
| TC-FIO-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Fresh managers reloaded 5 users, 2 issues, 3 records, 10 history, 1 feedback, 1 analysis. |
| TC-FIO-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Missing files produced empty stores and no crash. |
| TC-FIO-04 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` + `server.log` | Corrupt `issues.txt` line skipped; valid records loaded; WARN logged. |
| TC-FIO-06 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Timestamped backup files created before overwrite. |
| TC-AUTH-01b | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Duplicate email rejected with field `email`. |
| TC-SEC-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Token resolved for correct role, rejected for wrong role and bad token. |
| TC-SEC-05 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | No plaintext password; correct password verified, wrong password rejected. |
| TC-STU-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Issue created `SUBMITTED`/`MEDIUM` with initial history entry. |
| TC-STU-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Only the reporter's issue returned. |
| TC-STU-05 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | History recorded real `fromStatus` for assign and reassignment. |
| TC-STU-06 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Feedback accepted after resolution; second attempt rejected. |
| TC-STF-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Accept set issue `IN_PROGRESS` and record `ACCEPTED`. |
| TC-STF-06 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Action text stored on the assignment record. |
| TC-STF-07 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Short remarks rejected; valid resolution set `RESOLVED`/`COMPLETED`. |
| TC-ADM-06 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | First assign `ASSIGNED`/`PENDING`; reassign marked old record `REASSIGNED`. |
| TC-ADM-07 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | `RESOLVED → SUBMITTED` rejected by transition table. |
| TC-AI-09 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Analysis stored with requester, feature, reply and availability flag. |
| TC-AI-10 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | 11th AI request in the window refused. |
| TC-API-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P2_harness_output.txt` | Missing issue threw `NotFoundException`; HTTP mapping pending P3. |
| TC-AUTH-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | POST register returned 201 with `STU0003`; hash stored, no plaintext. |
| TC-AUTH-01b | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Duplicate email returned 409 `CONFLICT`, `field:"email"`. |
| TC-AUTH-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Student/admin/staff login returned token, role and dashboard route. |
| TC-AUTH-02b | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Wrong password and inactive account both returned generic 401. |
| TC-AUTH-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Logout returned 200; reused token returned 401. |
| TC-SEC-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Missing token returned 401; `/api/auth/me` returned own record without secrets. |
| TC-SEC-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Non-owner student GET `/api/issues/ISS0001` returned 403. |
| TC-SEC-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Student GET `/api/admin/users` and `/api/issues/mine` returned 403 for the latter. |
| TC-SEC-05 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Registered password absent from `users.txt`; wrong password rejected. |
| TC-STU-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Profile GET/PUT returned 200; edited name survived restart. |
| TC-STU-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Owner detail and `/api/issues/mine` returned only own issues. |
| TC-STU-05 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Owner history GET returned the issue trail. |
| TC-STF-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Assigned staff detail 200; unassigned staff detail 403. |
| TC-ADM-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Admin user list returned 200 without password hash or salt. |
| TC-API-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Empty body returned 400 `VALIDATION_ERROR`; 9 KB body returned 400 `field:"body"`. |
| TC-API-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Unknown issue returned 404 `NOT_FOUND`. |
| TC-API-04 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Wrong methods on auth/admin endpoints returned 405 `METHOD_NOT_ALLOWED`. |
| TC-UI-00 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | `/login.html`, `/register.html`, `/js/api.js` and `/js/auth.js` returned 200. |
| TC-FIO-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_http_output.txt` | Restart invalidated tokens; users, issues and profile edits survived. |
| TC-CON-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P3_console_output.txt` | Scanner sign-in, current user, own issues and sign-out worked; GUI stays default. |
| TC-STU-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Two issues submitted 201 with `SUBMITTED`/`MEDIUM` and initial history. |
| TC-STU-02b | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Category `Magic` returned 400 with `field:"category"`. |
| TC-STU-02c | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Four-character title returned 400 with `field:"title"`. |
| TC-STU-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | `/api/issues/mine` returned only the reporter's two issues. |
| TC-STU-04 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Keyword/category filters returned one issue; invalid status filter 400. |
| TC-STU-05 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | History showed SUBMIT, PRIORITY, ASSIGN, ACCEPT, RESOLVE and CLOSED events. |
| TC-STU-06 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Feedback 201 with rating 5; second attempt 409 `CONFLICT`. |
| TC-STF-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Staff queue returned only the assigned issue. |
| TC-STF-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Assigned detail 200; unassigned detail 403. |
| TC-STF-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Accept 201 set `IN_PROGRESS`; a second accept was rejected 400. |
| TC-STF-04 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Short decline reason 400; reason validation exercised through manager harness. |
| TC-STF-05 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | 10-char and 1000-char notes 200; 1001 chars 400. |
| TC-STF-06 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Both maintenance actions were recorded with 201. |
| TC-STF-07 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Short remarks 400; valid remarks 201 set `RESOLVED`. |
| TC-STF-08 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Work history listed only the completed assignment. |
| TC-ADM-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Staff deactivated 200; self-deactivation 400; no hashes returned. |
| TC-ADM-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Staff created 201 as `MAINTENANCE_STAFF` despite role spoof; duplicate 409. |
| TC-ADM-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Admin list returned issues from the student across all statuses. |
| TC-ADM-04 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Combined filters returned one issue; invalid filter 400. |
| TC-ADM-05 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | `CRITICAL` 200; `URGENT` 400 with `field:"priority"`. |
| TC-ADM-06 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Inactive staff 400; first assign 201; duplicate assign 409. |
| TC-ADM-07 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Illegal `SUBMITTED → CLOSED` 400; legal transitions 200 through `CLOSED`. |
| TC-API-04 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Wrong methods on staff action and admin list returned 405. |
| TC-SEC-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Second student denied 403 for detail and feedback on another owner's issue. |
| TC-FIO-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P4_http_output.txt` | Work history and issue history reloaded after restart; old token 401. |
| TC-AI-01 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P5_success_output.txt` | Category returned `Electrical`, `aiAvailable:true`, `advisory:true`, `analysisId`; historical local mock provider, no real key (D-06 was later set to Gemini). |
| TC-AI-01b | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P5_ai_extract_output.txt` | 9/9 checks: flat, nested `output`, nested `choices`, raw, escaped, empty and null bodies. |
| TC-AI-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P5_success_output.txt` | Priority suggestion returned `CRITICAL` with `analysisId`. |
| TC-AI-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P5_success_output.txt` | 2000-char description summarised; all stored prompts ≤4000 characters. |
| TC-AI-04 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P5_success_output.txt` | Duplicate suggestion returned `ISS0003`; issue priority untouched. |
| TC-AI-05 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P5_fallback_output.txt` | Owner got 200 for `/api/issues/{id}/ai`; second student got 403; success run listed stored analyses. |
| TC-AI-06 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P5_success_output.txt` | AI suggested `CRITICAL` while stored priority remained `HIGH`. |
| TC-AI-07 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P5_success_output.txt` | Insights and campus summary returned replies; admin history listed ≥6 analyses; student history 403. |
| TC-AI-08 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P5_fallback_output.txt`, `docs/evidence/P5_provider_fault_output.txt` | Blank key, unreachable endpoint, HTTP 500, empty body and no-text JSON each returned 200 `aiAvailable:false`; submit/review/assign worked afterwards. |
| TC-AI-09 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P5_fallback_output.txt`, `docs/evidence/P5_success_output.txt` | `ai_log.txt` had matching `FALLBACK` and `OK` lines; no key or bearer header in the log. |
| TC-AI-10 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P5_fallback_output.txt` | Ten calls returned 200; the 11th returned 429 `RATE_LIMITED`. |
| TC-ADM-08 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P6_http_output.txt` | 12 seeded issues produced exact status/category/priority strings; report file repeated the counts. |
| TC-ADM-09 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P6_http_output.txt` | Three report types saved as unique D-14 `.txt` files, listed by `File.list()`, rejected missing/traversal types, and survived restart. |
| TC-ADM-10 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P6_http_output.txt` | Admin feedback list returned the owner's rating 5 and comment; student access returned 403. |
| TC-FIO-05 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P6_http_output.txt` | `reportType=../evil` returned 400 with `field:"reportType"`; no file escaped `reports/`. |
| TC-SEC-03 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P6_http_output.txt` | Student/staff denied admin analytics; student denied report generate/list and feedback review. |
| TC-API-04 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P6_http_output.txt` | POST analytics and POST feedback list returned 405 `METHOD_NOT_ALLOWED`. |
| TC-FIO-02 | 2026-11-27 | OpenCode agent | Pass | `docs/evidence/P6_http_output.txt` | Report files, analytics counts and feedback reloaded after restart; old session token was rejected. |
| TC-UI-01 | 2026-11-28 | OpenCode agent | Pass | `docs/evidence/P7_http_output.txt`; `P7_student_dashboard.png`, `P7_staff_dashboard.png`, `P7_admin_dashboard.png` | Student, staff and admin journeys completed in the browser; all 17 screens and seven scripts served 200; `fetch` calls observed through backend-driven data. |
| TC-UI-02 | 2026-11-28 | OpenCode agent | Pass | `docs/evidence/P7_*.png`; source review | Labels, `aria-live` alerts, focus-visible styles, semantic landmarks and responsive breakpoints present across the shell and role screens. |
| TC-UI-03 | 2026-11-28 | OpenCode agent | Pass | `docs/evidence/P7_submit_ai_fallback.png`, `P7_admin_ai.png`, `P7_http_output.txt` | Loading, empty, validation error, duplicate feedback 409, 401 redirect and AI fallback states rendered without console exceptions. |
| TC-UI-04 | 2026-11-28 | OpenCode agent | Pass | `docs/evidence/P7_http_output.txt`; browser session | Login returned the documented dashboard route for each role; role-specific navigation and presentation guard worked; backend role checks still enforced. |
| TC-UI-05 | 2026-11-28 | OpenCode agent | Pass | `docs/evidence/P7_student_dashboard.png`, `P7_submit_ai_fallback.png`, `P7_student_issue_detail.png`, `P7_student_feedback.png` | Invalid fields highlighted; valid `ISS0002` submitted; AI fallback shown; detail/history, shared AI results, filter/clear and duplicate feedback 409 verified. |
| TC-UI-06 | 2026-11-28 | OpenCode agent | Pass | `docs/evidence/P7_admin_issue_management.png` | `SUBMITTED → UNDER_REVIEW → ASSIGNED`, priority set to `HIGH`, `STF0001` assigned, history written, AI fallback advisory did not alter final priority. |
| TC-UI-07 | 2026-11-28 | OpenCode agent | Pass | `docs/evidence/P7_staff_task_resolved.png`; browser session | Accept, progress, action and resolve worked; notes appeared immediately; `IN_PROGRESS → RESOLVED` recorded; Completed filter showed only `RESOLVED` rows. |
| TC-UI-08 | 2026-11-28 | OpenCode agent | Pass | `docs/evidence/P7_admin_users.png`, `P7_admin_staff.png`, `P7_admin_reports.png`, `P7_admin_ai.png`, `P7_admin_feedback.png` | User/staff lists and staff create (including digit-in-name rejection) worked; analytics report saved to a unique D-14 file; AI fallback and both feedback rows visible. |
| TC-UI-09 | 2026-11-28 | OpenCode agent | Pass | `docs/evidence/P7_http_output.txt`; `node --check` and source scans | 17 screens, shared shell and shared AI page served; responsive/error states and validation mirror verified; prohibited collections and JS business-rule scan clean. |
| TC-AI-01..07, TC-AI-09 | 2026-11-28 | OpenCode agent | Pass | `docs/evidence/P8_real_ai_output.txt` | Real-provider success with a local free-tier key: 21/21 checks, six `OK` log lines, six stored analyses, unchanged administrator `HIGH` priority, restart retention and no credential material in evidence. |
| Build gate (latest) | 2026-11-30 | OpenCode agent | Pass | `docs/evidence/2026-11-30_static_gaps_output.txt` | `javac --release 17 -Xlint:all -encoding UTF-8` compiled all 28 sources with exit 0 and 29 classes; `node --check` clean for all seven frontend scripts; zero forbidden collection declarations/imports. |
| TC-API-01..05, TC-AUTH-01..03, TC-STU-01..07c, TC-STF-01..08, TC-ADM-01..10 plus 02c/09b, TC-AI-05/07..10, TC-FIO-02/04/05/06, TC-SEC-01..06/04a, TC-FIX-01..03, TC-ARR-04, TC-REG-01, BOUND-* | 2026-11-30 | OpenCode agent | Pass | `docs/evidence/2026-11-30_full_api_output.txt` | Latest isolated full run: **78/78 checks passed**, blank AI key, six-endpoint fallback matrix, 10-call quota 429, restart persistence, corrupt-line recovery and no credential leakage. Supersedes the earlier 71/71 total. |
| TC-STU-07a/07b/07c, TC-ARR-04, TC-ADM-02c, TC-ADM-09b, TC-SEC-04/04a | 2026-11-30 | OpenCode agent | Pass | `docs/evidence/2026-11-30_full_api_output.txt` | Gap-closure API checks: owner edit with `EDIT` history, post-review mutation blocked, withdrawal and child-row shift-left, forced `ADMINISTRATOR` role, authenticated UTF-8 report download, and rejection of unauthorised/unsafe access. |
| TC-UI-00/01/02/04/05/06/07/08/09/10 | 2026-11-30 | OpenCode agent | Pass | `docs/evidence/2026-11-30_browser_gui_output.txt` | Landing health OK; student/staff/admin login and role-guard journeys; student submit with validation, history, feedback and AI fallback; admin triage/assignment/reports/AI insights/feedback review; staff accept/progress/action/resolve and Completed filter; profile GUI read/update persisted; 390 px iframe had no horizontal overflow; zero browser console errors after fixes. |
| TC-UI-11/12/13 | 2026-11-30 | OpenCode agent | Pass | `docs/evidence/2026-11-30_gap_gui_output.txt`, `docs/evidence/2026-11-30_downloaded_report.txt` | Fresh browser run: submitted, edited and withdrew a report with success banner; created an administrator and saw the new active row; generated and downloaded a 370-byte UTF-8 report; no uncaught JavaScript errors. |
| TC-CON-00/01 | 2026-11-30 | OpenCode agent | Pass | `docs/evidence/2026-11-30_console_output.txt` | Scanner menu showed config, launch instructions, sign-in, current user, own issues, sign-out and clean exit; GUI remains the default mode. |

### 15.1 Conditional real-provider execution

TC-AI-01..07 and TC-AI-09 are conditionally repeated against a real provider using the
local `config.txt`. This does not replace the P5 mock-success evidence; it adds the
real-provider success path required by D-06. The run is described in
`docs/REAL_AI_VERIFICATION.md` and writes redacted evidence to
`docs/evidence/P8_real_ai_output.txt`. On 2026-11-28 an evaluator-supplied local free-tier
Gemini key produced `FINAL RESULT: PASS` (21/21 checks). The key was never committed, and
the user subsequently approved Gemini free tier and `gemini-3.5-flash-lite` as D-06.

## 16. Definition of done

A test suite is done when:

- Every TC ID above has a recorded result.
- All positive, negative and boundary cases pass or have an approved fix.
- Restart and AI fallback evidence captured.
- Compiler clean.
- `REQUIREMENTS.md` traceability updated with evidence.
- No untested feature is described as working in the FOP report or video.

## 17. Re-audit regression and defect-fix tests (2026-11-28)

These cases were added after the full project audit. Each one was executed against
a clean `javac --release 17 -Xlint:all` build using isolated data/config directories
and a controlled fake AI endpoint; no real key was used in the negative tests.

| ID | Area | Scenario | Expected result | Evidence |
|---|---|---|---|---|
| TC-FIX-01 | Security / AI | Student A sends `POST /api/ai/summary` with student B's `issueId` | 403 `FORBIDDEN`; no analysis row attributed to A is stored on B's issue; B's own AI request still succeeds | `docs/evidence/PHASE5_fix_verification_output.txt`, `docs/evidence/PHASE4_bug_repro_output.txt` |
| TC-FIX-02 | Auth | Register with password `" Campus123 "`, then log in with the same spaced password | Registration 201; login 200 because backend trims the password on the verify path; console login trims too | `docs/evidence/PHASE5_fix_verification_output.txt`, `docs/evidence/PHASE4_bug_repro_output.txt` |
| TC-FIX-03 | Consistency | Administrator reopens a `RESOLVED` issue to `IN_PROGRESS` | Issue status 200; the latest `assignments.txt` record for that issue changes from `COMPLETED` to `ACCEPTED` with cleared completion fields | `docs/evidence/PHASE5_fix_verification_output.txt`, `docs/evidence/PHASE4_status_repro_output.txt` |
| TC-FIX-04 | Assignment | Try to reassign an `IN_PROGRESS` issue to a staff member already at `maxConcurrent` | 400 validation error; the original active assignment stays `ACCEPTED` and is never changed to `REASSIGNED` | `docs/evidence/PHASE5_fix_verification_output.txt` |
| TC-FIX-05 | AI resilience | A successful AI reply cannot be stored (storage failure) | The API still returns the advisory reply with `aiAvailable:true`; the failure is logged to `data/server.log` and does not crash the request | Source review of `ApiRouter.storeSuccessfulAnalysis`; failure variant exercised in `docs/evidence/PHASE4_ai_failures_output.txt` |

### 17.1 Recorded re-audit execution totals

All runs below were executed on 2026-11-28 after the fixes, with compiler exit 0 and
no warnings.

| Harness | Checks | Result | Evidence |
|---|---|---|---|
| Full API + persistence + security harness | 54 | 54 passed / 0 failed | `docs/evidence/PHASE4_api_output.txt` |
| Scanner console menu harness | 7 | 7 passed / 0 failed | `docs/evidence/PHASE4_console_output.txt` |
| AI failure matrix (blank/invalid key, bad JSON, rate limit, 5xx, network down) | 13 | 13 passed / 0 failed | `docs/evidence/PHASE4_ai_failures_output.txt` |
| Fix-verification harness (TC-FIX-01..04) | 10 | 10 passed / 0 failed | `docs/evidence/PHASE5_fix_verification_output.txt` |
| Real-provider Gemini verification (redacted) | 21 | 21 passed / 0 failed | `docs/evidence/P8_real_ai_output.txt` |
| Real browser journeys, three roles + responsive iframes | manual | No console errors or failed API calls; 390/768/1024 px no horizontal overflow | `docs/evidence/PHASE4_browser_desktop.png` |

Pre-fix reproductions remain as evidence of the original defects:
`docs/evidence/PHASE4_bug_repro_output.txt` (AI ownership leak, password trim mismatch)
and `docs/evidence/PHASE4_status_repro_output.txt` (status/assignment inconsistency).

## 18. Retired deployment tests

Deployment-preparation and public URL test cases were removed from this plan on
2026-11-30 because public deployment was cancelled. Historical artifact evidence remains in
`docs/evidence/PHASE9_deploy_prep_output.txt` and is discussed in `TEST_REPORT.md` §5.1;
it is not an active test target.
