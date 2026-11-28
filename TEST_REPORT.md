# TEST_REPORT.md — CampusCare executed verification

**Report date:** 2026-11-28  
**Scope:** full re-audit of the current local implementation, then targeted fixes and regression runs.  
**Rule applied:** no result is recorded as PASS unless it was executed in this engagement and has an evidence artifact. Pre-audit evidence is cited only where it was re-executed.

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
negative test.

| # | Harness | Executed checks | Passed | Failed | Result | Evidence |
|---|---|---:|---:|---:|---|---|
| 1 | Full API, persistence, security, static files | 54 | 54 | 0 | PASS | `docs/evidence/PHASE4_api_output.txt` |
| 2 | Scanner diagnostic console menu | 7 | 7 | 0 | PASS | `docs/evidence/PHASE4_console_output.txt` |
| 3 | AI failure matrix, controlled fake endpoint | 13 | 13 | 0 | PASS | `docs/evidence/PHASE4_ai_failures_output.txt` |
| 4 | Phase 5 defect-fix verification | 10 | 10 | 0 | PASS | `docs/evidence/PHASE5_fix_verification_output.txt` |
| 5 | Real Gemini free-tier provider (redacted) | 21 | 21 | 0 | PASS | `docs/evidence/P8_real_ai_output.txt` |
| 6 | Deployment-preparation and bind-host regression | 14 | 14 | 0 | PASS | `docs/evidence/PHASE9_deploy_prep_output.txt` |
| | **Total executed scripted checks** | **119** | **119** | **0** | **PASS** | — |

### 2.1 What each harness covered

1. **API harness (54):** health, all three role logins, registration role forcing and duplicate email, wrong password, missing token, role denial, issue create/validation/ownership, legal and illegal status transitions, priority, assignment and duplicate assignment, staff accept/progress/action/resolve, feedback and duplicate feedback, analytics, all three report types, report path traversal rejection, method-not-allowed, static frontend files, restart persistence, session invalidation and corrupt-line recovery.
2. **Console harness (7):** isolated config port, launch instructions, login, current-user display, owned issue list, sign-out enforcement and clean exit.
3. **AI failure harness (13):** missing/invalid key, invalid JSON shape, rate limit, server error, unreachable endpoint, fallback logged to `ai_log.txt`, `aiAvailable:false` returned, application still healthy after each failure and no key material in the log.
4. **Fix harness (10):** AI issue-ownership 403, no cross-user analysis, owner still functional after denial, spaced-password login, status/assignment consistency, over-capacity reassign rollback and staff creation setup.
5. **Real-provider harness (21):** live Gemini calls for category/priority/summary/duplicates/insights/campus-summary, advisory flag, stored analyses, `ai_log.txt` OK lines, administrator priority unchanged, restart retention, session invalidation, ignored config and no credential material in evidence.
6. **Deployment-preparation harness (14):** approved loopback default preserved, opt-in `0.0.0.0` bind reachable on the host IP, Java 17 strict build in the Dockerfile, no embedded key, `0600` runtime config generation, persistent volume layout, no public Java port, proxy security headers, placeholder-only env template and static-file exclusions.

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

### 5.1 Deployment preparation (Phase 9)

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
| Student profile screen absent (`GET/PUT /api/profile` exists) | Medium | Deferred; backend requirement FR-S-03 is implemented, GUI screen is not claimed complete |
| Student edit/withdraw of reports | Medium | Not implemented; not claimed |
| Administrator account creation | Low | Not implemented; staff creation is implemented |
| Authenticated report download endpoint | Low | Not implemented; reports are saved and listed by filename |
| Application-record delete loops beyond `SessionManager` | Low | Not exercised in normal flows; array/counter pattern demonstrated elsewhere |
| Malformed percent in query string | Low | Reproduced, not fixed; documented filters remain validated |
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
- Student profile GUI, student edit/withdraw, administrator account creation and report download: not implemented, therefore not tested and not claimed.
- HTTPS/TLS behaviour: not tested because the Java process does not terminate TLS.

---

## 8. Conclusion

All 119 executed scripted checks passed, compiler output was clean, and the executed browser
journeys showed no console errors or failed API calls. Four real defects were fixed and
verified; one low-impact query-string issue and several non-blocking feature gaps remain
explicitly documented. The user later confirmed a full local end-to-end run with no problems
(§5.2). Deployment research and local artifacts were prepared but the user withdrew D-22 and
chose a local-only deployment. The application is verified locally only; no public HTTPS
evidence exists and none is claimed.
