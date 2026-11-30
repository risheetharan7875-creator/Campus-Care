# TEST_REPORT.md — CampusCare executed verification

**Report date:** 2026-11-30 (latest full re-test; historical 2026-11-28 sections retained below)
**Scope:** full re-audit of the current local implementation, then targeted fixes and regression runs.  
**Rule applied:** no result is recorded as PASS unless it was executed in this engagement and has an evidence artifact. Pre-audit evidence is cited only where it was re-executed. The 2026-11-30 execution is recorded in §9 and supersedes the historical conclusion in §8 where they differ.

---

## 1. Build verification

| Check | Command | Result | Evidence |
|---|---|---|---|
| Clean compile, all 28 Java sources | `javac --release 17 -Xlint:all -encoding UTF-8 -d build <all sources>` | **PASS** — exit code 0, no warnings | `docs/evidence/PHASE4_api_output.txt` (build section), `docs/evidence/P8_real_ai_output.txt` (clean-build section) |
| JavaScript syntax check | `node --check` on all seven scripts (pre-audit, source unchanged in this engagement) | Not re-executed; recorded as historical | `docs/evidence/P7_final_gates_output.txt` |

---

## 2. Executed harness totals

All harnesses ran against a freshly compiled build using isolated `data/`, `reports/` and
`config.txt` directories. The real API key was never printed, committed or used in a
negative test. Harness 6 is a historical local artifact check only: public deployment was
cancelled and removed from the plan on 2026-11-30.

| # | Harness | Executed checks | Passed | Failed | Result | Evidence |
|---|---|---:|---:|---:|---|---|
| 1 | Full API, persistence, security, static files | 54 | 54 | 0 | PASS | `docs/evidence/PHASE4_api_output.txt` |
| 2 | Scanner diagnostic console menu | 7 | 7 | 0 | PASS | `docs/evidence/PHASE4_console_output.txt` |
| 3 | AI failure matrix, controlled fake endpoint | 13 | 13 | 0 | PASS | `docs/evidence/PHASE4_ai_failures_output.txt` |
| 4 | Phase 5 defect-fix verification | 10 | 10 | 0 | PASS | `docs/evidence/PHASE5_fix_verification_output.txt` |
| 5 | Real Gemini free-tier provider (redacted) | 21 | 21 | 0 | PASS | `docs/evidence/P8_real_ai_output.txt` |
| 6 | Historical bind-host/artifact regression (deployment retired) | 14 | 14 | 0 | PASS | `docs/evidence/PHASE9_deploy_prep_output.txt` |
| | **Total executed scripted checks** | **119** | **119** | **0** | **PASS** | — |

### 2.1 What each harness covered

1. **API harness (54):** health, all three role logins, registration role forcing and duplicate email, wrong password, missing token, role denial, issue create/validation/ownership, legal and illegal status transitions, priority, assignment and duplicate assignment, staff accept/progress/action/resolve, feedback and duplicate feedback, analytics, all three report types, report path traversal rejection, method-not-allowed, static frontend files, restart persistence, session invalidation and corrupt-line recovery.
2. **Console harness (7):** isolated config port, launch instructions, login, current-user display, owned issue list, sign-out enforcement and clean exit.
3. **AI failure harness (13):** missing/invalid key, invalid JSON shape, rate limit, server error, unreachable endpoint, fallback logged to `ai_log.txt`, `aiAvailable:false` returned, application still healthy after each failure and no key material in the log.
4. **Fix harness (10):** AI issue-ownership 403, no cross-user analysis, owner still functional after denial, spaced-password login, status/assignment consistency, over-capacity reassign rollback and staff creation setup.
5. **Real-provider harness (21):** live Gemini calls for category/priority/summary/duplicates/insights/campus-summary, advisory flag, stored analyses, `ai_log.txt` OK lines, administrator priority unchanged, restart retention, session invalidation, ignored config and no credential material in evidence.
6. **Historical bind-host/artifact harness (14):** loopback default preserved, opt-in `0.0.0.0` bind reachable on the host IP, Java 17 strict build in the Dockerfile, no embedded key, `0600` runtime config generation, persistent volume layout, no public Java port, proxy security headers, placeholder-only env template and static-file exclusions. These artifacts are retired and are not part of the plan.

---

## 3. Executed browser verification

Performed in the in-app Chromium browser against an isolated local server on port 8097.

| Check | Result | Evidence |
|---|---|---|
| Landing page, login, registration, three role dashboards load with 200 and no console errors | PASS | Browser session; `docs/evidence/PHASE4_browser_desktop.png` |
| Student registration produces a signed-in student dashboard | PASS | Browser session, observed API calls `/api/auth/me` and `/api/issues/mine` 200 |
| Student submits issue `ISS0014`, sees detail/history and an AI fallback message | PASS | Browser session, observed `/api/ai/summary` 200 with `aiAvailable:false` |
| Admin changes `ISS0014` to `UNDER_REVIEW`, sets `HIGH`, assigns `STF0001`; history updated | PASS | Browser session, observed admin API calls 200 |
| Staff accepts, records progress and action, resolves `ISS0014` to `RESOLVED` | PASS | Browser session, observed staff API calls 200 |
| Student submits feedback on `ISS0014` | PASS | Browser session, success alert rendered |
| Admin generates `issues_20261128_104132.txt`, which appears in Saved reports | PASS | Browser session, observed `POST /api/admin/reports` 201 |
| Role guard: admin session opened in a staff page is denied | PASS | Browser session showed "You do not have permission to view this page." |
| Responsive layout at 390, 768 and 1024 px via same-origin iframes | PASS — no horizontal overflow; mobile toggle at 390 px; sidebar from 768 px | Browser session; native viewport resize was unavailable, so this used iframes |

Native viewport resizing was not exposed by the browser tool. The iframe method exercises the
same CSS media queries but is not a full device-emulation test; this limitation is recorded
rather than presented as complete mobile device testing.

---

## 4. Defects reproduced before the fix

These runs are evidence of the original problems, not passing tests.

| Defect | Result | Evidence |
|---|---|---|
| Student A could attach a `SUMMARY` AI analysis to student B's issue | **Reproduced** — 200 and row attributed to `STU0001` on B's issue | `docs/evidence/PHASE4_bug_repro_output.txt` |
| Password registered with surrounding spaces could not be logged in with the same input | **Reproduced** — raw spaced login 401, trimmed login 200 | `docs/evidence/PHASE4_bug_repro_output.txt` |
| Admin moved `ISS0013` to `IN_PROGRESS` while `REC0002` stayed `COMPLETED` | **Reproduced** | `docs/evidence/PHASE4_status_repro_output.txt` |
| Malformed `%` in a query string returned 200 | **Reproduced** — low impact, not fixed | `docs/evidence/PHASE4_bug_repro_output.txt` |

---

## 5. Fixes verified

Each fix was re-executed after rebuilding; see `docs/evidence/PHASE5_fix_verification_output.txt`.

| Fix | Verification |
|---|---|
| AI issue-ownership guard before quota consumption | 403 for foreign issue; no stored cross-user analysis; owner's request still 200 |
| Password trimming on both HTTP and console login paths | Spaced registration 201 and spaced login 200 |
| `AssignmentManager.syncStatusTransition` on admin status change | Reopened issue's assignment row `ACCEPTED`, not `COMPLETED`, with cleared completion fields |
| Capacity check before reassignment mutation | Over-capacity reassign 400 and original assignment still `ACCEPTED` |
| Guarded AI analysis storage and logging | Source review plus AI failure matrix remained 13/0 |

No user-facing feature was hidden to achieve these results; all changes are in the Java backend.

### 5.1 Historical bind-host/artifact preparation (Phase 9, retired)

Local, reversible artifacts were added: `Dockerfile`, `deploy/entrypoint.sh`,
`deploy/docker-compose.yml`, `deploy/Caddyfile`, `deploy/deploy.env.example` and
`.dockerignore`. `AppConfig` gained an opt-in `bindHost` key that defaults to the approved
`127.0.0.1`; the full API harness remained 54/0 after the change. The comparison of free
hosts and the proposed Oracle Cloud Always Free topology are recorded in
`docs/DEPLOYMENT_ARCHITECTURE.md`.

**Not executed:** `docker build`, `docker compose up`, certificate issuance, DNS, any cloud
resource and any public URL. Docker and shell tooling are unavailable in this environment.
D-22 was withdrawn by the user on 2026-11-28 because card/identity verification was
unacceptable, so the project is local-only by explicit choice. The prepared artifacts are
unused. TC-DEP-10 in `docs/TEST_PLAN.md` is intentionally not passed.

### 5.2 User acceptance confirmation (local)

On 2026-11-28, after following the local runbook (`java -cp build campuscare.Main` and
`http://localhost:8080/`), the user reported: "i have tested the website fully and everything
is working perfectly and there is no problem actually". This is a user-executed manual
acceptance statement for the implemented local GUI/API flows; it was not produced by the
scripted harnesses above. It does not change the local-only decision or remove the documented
limitations in §6. No cloud resource, public URL or deployment was used.

---

## 6. Known issues and limitations

| Item | Severity | Status |
|---|---|---|
| Student profile screen absent (`GET/PUT /api/profile` exists) | Medium | Fixed 2026-11-30: `/profile.html` and `pages["profile"]` render and save the profile; verified in GUI and scripted runs |
| Student edit/withdraw of reports | Medium | Implemented and verified 2026-11-30: owner-only, `SUBMITTED` only, `EDIT` history, deletion on withdrawal; see §9.6 |
| Administrator account creation | Low | Implemented and verified 2026-11-30: admin-only `POST /api/admin/administrators`, forced role, GUI form; see §9.6 |
| Authenticated report download endpoint | Low | Implemented and verified 2026-11-30: bearer-protected whitelist download with UTF-8 attachment; see §9.6 |
| Application-record delete loops beyond `SessionManager` | Low | Implemented and verified 2026-11-30: issue, history, feedback, AI-analysis and assignment shift-left loops; no user-delete loop |
| Malformed percent in query string | Low | Fixed/hardened 2026-11-30: raw malformed URI receives HTTP 400 from `HttpServer`; router also catches `URLDecoder` failures as a 400 validation error |
| Single-threaded `HttpServer` executor can be blocked by a slow AI call | Medium | Known; relevant to public responsiveness, not a correctness failure |
| No HTTPS, HSTS, CSP, CORS or Referrer-Policy headers in the process | High for public release only | Not applicable to the local-only setup; no public TLS or security headers are claimed |
| Loopback-only bind and no `PORT` environment support | High for public release only | `bindHost=127.0.0.1` is the approved local default; opt-in `bindHost` exists, but no `PORT` environment override is needed locally |
| NetBeans compile not executed | Low | Environment has JDK/VS Code layout only; source is plain Java 17 with no dependencies |
| Four-member UAT not executed | Medium | FOP activity remains to be scheduled by the group; single-user local acceptance confirmed in §5.2 |

---

## 7. Requirements not yet tested or not implemented

- Public deployment: **no public URL exists and no deployment was performed**. This report does not claim public availability.
- Container build/run and TLS certificate issuance: not executed; Docker, shell and Caddy tooling are absent locally.
- NetBeans IDE build: not executed in this environment.
- UAT with all four group members: not executed; single-user local acceptance is recorded in §5.2.
- Real mobile device emulation: not executed; iframe breakpoint checks were used instead.
- Student edit/withdraw, administrator account creation, report download and application shift-left deletion were implemented and tested in the 2026-11-30 gap-closure re-test (§9.6). No product feature gap from the earlier audit remains open.
- HTTPS/TLS behaviour: not tested because the Java process does not terminate TLS.

---

## 8. Historical conclusion (2026-11-28)

All 119 executed scripted checks passed, compiler output was clean, and the executed browser
journeys showed no console errors or failed API calls. Four real defects were fixed and
verified; one low-impact query-string issue and several non-blocking feature gaps remained
explicitly documented. The user later confirmed a full local end-to-end run with no problems
(§5.2). Deployment research and local artifacts were prepared but the user withdrew D-22 and
chose a local-only deployment. The application is verified locally only; no public HTTPS
evidence exists and none is claimed. See §9 for the latest 2026-11-30 execution, which
supersedes the status of the profile GUI and query-string items.

---

## 9. Latest full re-test (2026-11-30)

### 9.1 Execution summary

| Check | Command / method | Result | Evidence |
|---|---|---|---|
| Clean Java 17 compile | `javac --release 17 -Xlint:all -encoding UTF-8 -d build_gaps <28 sources>` | **PASS** — exit 0, 29 classes, no warnings | `docs/evidence/2026-11-30_static_gaps_output.txt` |
| JavaScript syntax | `node --check` on all seven `frontend/js/*.js` files | **PASS** — all exit 0 | `docs/evidence/2026-11-30_static_gaps_output.txt` |
| Array-store static check | Source scan for forbidden collection declarations/imports | **PASS** — zero hits; only allowed `File.list()`/`split()` buffers | `docs/evidence/2026-11-30_static_gaps_output.txt` |
| Full isolated API/state harness | PowerShell HTTP harness on port 8097 with blank AI key, isolated `data/` and `reports/` | **PASS — 78/78 checks** | `docs/evidence/2026-11-30_full_api_output.txt` |
| Scanner diagnostic console | `java -cp build_gaps campuscare.Main --console` with scripted menu input | **PASS** — config, launch, login, current user, own issues, sign-out, exit | `docs/evidence/2026-11-30_console_output.txt` |
| Browser GUI journeys | In-app Chromium against isolated server on port 8093 | **PASS** — landing, three role journeys, role guard, admin triage/management, staff task, feedback and profile; no console errors after fixes | `docs/evidence/2026-11-30_browser_gui_output.txt` |
| Gap-closure browser journeys | In-app Chromium against isolated server on port 8094 | **PASS** — student edit/withdraw, admin creation, report generation/download and cross-role guards; no uncaught JavaScript errors | `docs/evidence/2026-11-30_gap_gui_output.txt`, `docs/evidence/2026-11-30_downloaded_report.txt` |

No real API key, real `config.txt`, project `data/` file or public deployment was used. The
AI success path was not re-run in this engagement because the isolated key was deliberately
blank; the AI **failure/fallback** path was exercised across all six endpoints. The historical
real-provider evidence in §2 remains valid for that separately executed condition.

### 9.2 Coverage of the 78 scripted checks

Health and static MIME/traversal; wrong-method and missing-token envelopes; student, staff and
admin login; registration, forced role, duplicate email, spaced password and logout revocation;
profile GET/PUT and persisted immutability; issue submit, history, filters, boundaries and
ownership; malformed percent escape 400; owner edit with `EDIT` history, post-review mutation
blocking, withdrawal and child-row shift-left cleanup; admin user list/deactivate/self-guard/staff
and administrator creation with forced role, mismatch, duplicate and student-caller rejection;
admin issue filters/priority/status transitions/assignment/reassignment; staff
queue/detail/accept/decline/progress/actions/resolve/work history; reopen consistency; feedback
validation, duplicate and ownership; analytics, three report types, traversal rejection and
authenticated UTF-8 report download; six AI fallbacks, fallback logging, continued non-AI
operation and 10-call quota 429; AI history and ownership; password hashing and no credential
leakage; restart persistence, session invalidation and corrupt-line recovery.

### 9.3 Defects found and fixed in this engagement

1. **Landing-page JavaScript crash (real browser defect).** The redesigned `index.html`
   removed session elements that `app.js refreshSession()` assumed existed, producing
   `TypeError: Cannot set properties of null`. Added null-safe `setHidden()`/`showSignedOut()`
   helpers; landing page then showed `API OK` with zero console errors.
2. **Student profile GUI gap.** Added `frontend/profile.html`, student navigation entry,
   page metadata and a `/api/profile` controller. `GET` shows immutable email/matric and
   editable name/college; `PUT` persists changes. `userJson()` now includes student
   `matricNumber` and `residentialCollege` so the screen can display the documented fields.
3. **Malformed query hardening.** `queryParam()` now catches `URLDecoder` failures as a
   400 validation error. A raw malformed URI is rejected by the built-in `HttpServer` with
   HTTP 400 before routing; verified with `curl --globoff`.
4. **Cross-role navigation leak (real frontend defect).** A signed-in student who forced
   `/admin-dashboard.html` correctly saw the Access restricted panel but the shell rendered
   admin navigation links. `renderShell()` now derives navigation from the signed-in role
   whenever the page guard denies access; the re-test showed only student links.
5. **Blueprint drift.** `ARCHITECTURE.md` frontend/package tree and `JsonUtil` Javadoc now
   match the actual source layout; API spec now documents profile fields and query-escape
   behaviour.
6. **Four closed product gaps.** Added student edit/withdraw, administrator account creation,
   authenticated report download and application-record shift-left deletion. All four are
   implemented in the Java backend, surfaced in the GUI and exercised by the 78-check harness.
7. **Missing withdrawal confirmation state.** The withdraw redirect sets `?withdrawn=1`, but
   the target My issues page did not display a message. Added the success banner using the
   existing `cc.alert()` helper; re-verified in the isolated browser run.
8. **Documentation drift.** API, schema, requirements, architecture, decisions, roadmap,
   audit, PRD, security, test and history documents were reconciled with the implemented
   endpoints, fixed status set and fresh evidence.

### 9.4 Current feature status

FR-S-03 (student profile view/update) and the four previously deferred gaps are now
implemented and tested: student edit/withdraw of a `SUBMITTED` report, administrator account
creation, authenticated report download and application-record shift-left deletion. Withdrawal
deletes the record rather than adding a `WITHDRAWN` status. Public deployment was cancelled
and removed from the plan on 2026-11-30. The application remains a local-only Java 17
built-in-`HttpServer` GUI with plain-array stores and `.txt` persistence; no framework,
database, cloud resource, public URL or real key was introduced.

### 9.5 Conclusion

The 2026-11-30 re-test executed 78 scripted checks, the Scanner console and full browser
journeys for student, staff and administrator roles with zero failures after the fixes above.
Compilation is clean, persistence and restart behaviour pass, authorization is enforced in the
Java backend, AI fallback keeps the application usable, and evidence is isolated from the real
API key and project data. This conclusion applies to the local-only deployment choice recorded
in D-22.

### 9.6 Gap-closure evidence detail

| Gap | Executed evidence | Result |
|---|---|---|
| Student edit/withdraw | TC-STU-07a/07b/07c in `docs/evidence/2026-11-30_full_api_output.txt`; TC-UI-11 in `docs/evidence/2026-11-30_gap_gui_output.txt` | PASS — owner edit saved four fields plus `EDIT` history; non-owner, wrong role and post-`SUBMITTED` mutations rejected; withdrawal removed the issue and child rows; GUI showed the controls and `Report withdrawn.` banner |
| Administrator account creation | TC-ADM-02c in `docs/evidence/2026-11-30_full_api_output.txt`; TC-UI-12 in `docs/evidence/2026-11-30_gap_gui_output.txt` | PASS — role forced to `ADMINISTRATOR`, mismatched password/duplicate/student caller rejected; GUI created and listed the new active administrator |
| Authenticated report download | TC-ADM-09b and TC-SEC-04 in `docs/evidence/2026-11-30_full_api_output.txt`; TC-UI-13, `docs/evidence/2026-11-30_downloaded_report.txt` | PASS — bearer-protected whitelist returned a UTF-8 attachment; missing token, wrong role, traversal, missing name and wrong method rejected; GUI downloaded a 370-byte report |
| Application delete/shift-left loops | TC-ARR-04 in `docs/evidence/2026-11-30_full_api_output.txt`; array scan in `docs/evidence/2026-11-30_static_gaps_output.txt` | PASS — issue, history, feedback, AI-analysis and assignment deletion loops kept counters contiguous and cleared vacated tail slots; no collection store was introduced |
| Credential hygiene after new endpoints | TC-SEC-04a in `docs/evidence/2026-11-30_full_api_output.txt` | PASS — no API response or server log entry exposed credential material during the gap-closure run |

The fresh 78-check total supersedes the earlier 71-check total in the same evidence file's
historical section and in the 2026-11-30 re-test summaries. The real Gemini success path was
not re-run under the blank-key constraint; the historical redacted 21/21 evidence remains cited
in §2. NetBeans compilation, four-member UAT, real-device mobile emulation and public deployment
were not executed and are not claimed.
