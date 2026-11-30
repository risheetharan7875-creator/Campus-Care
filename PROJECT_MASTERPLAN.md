# PROJECT_MASTERPLAN.md — CampusCare

## 1. Purpose

This is the top-level plan for the four-person Fundamentals of Programming group project **CampusCare — AI-Powered University Campus Issue Reporting and Management System**. It defines the vision, scope, delivery phases, team structure, milestones and quality gates. Detailed rules live in `REQUIREMENTS.md`; technical structure lives in `ARCHITECTURE.md`; day-to-day task sequencing lives in `DEVELOPMENT_ROADMAP.md`.

## 2. Vision and identity

| Item | Value |
|---|---|
| Project name | CampusCare |
| Full title | AI-Powered University Campus Issue Reporting and Management System |
| Track | Track 2 – Campus Life & Student Services |
| Primary SDG | 11 – Sustainable Cities and Communities |
| Secondary SDG | 16 – Peace, Justice and Strong Institutions |
| Primary users | Students, Maintenance Staff, Administrators |
| Core value | One trusted place to report, triage, assign and resolve campus maintenance issues, with advisory AI assistance that never overrides staff decisions. |

## 3. Problem statement

Campus maintenance reports are often scattered across emails, chats and informal conversations. Students cannot see progress, administrators cannot prioritise reliably, and maintenance staff lack a clear work queue. CampusCare replaces this with a single role-based web application backed by Java, with persistent text-file storage and optional AI assistance for classification, summarisation and insight.

## 4. Scope summary

### 4.1 In scope (MVP)

- Student registration, login/logout, profile, issue submission, own-issue tracking, edit/withdraw of own `SUBMITTED` reports, feedback.
- Staff login, assigned-issue queue, accept/decline, progress/actions/resolution, work history.
- Admin login, user management including administrator account creation, full issue review, priority/assignment/status control, analytics, reports with authenticated downloads, AI history and feedback review.
- Eight issue categories, seven issue statuses with validated transitions.
- Plain arrays with counters and shift-left delete loops for application records, custom exceptions, `.txt` persistence, restart reload.
- Six AI-assisted generation features plus mandatory fallback/logging through one `AIHelper`.
- HTML/CSS/JS GUI served by the Java backend.
- Optional `Scanner` diagnostic console mode to satisfy the original brief (D-01).

**Current status (2026-11-30):** the student edit/withdraw, administrator account creation,
authenticated report download and application-record delete/shift-left capabilities above are
implemented and tested in the local build; the latest isolated API/state run passed
78 passed / 0 failed (`docs/evidence/2026-11-30_full_api_output.txt`, superseding 71/71), with GUI, static
and console evidence under `docs/evidence/2026-11-30_*.txt`. Withdrawal deletes the related
history, feedback, AI analyses and assignment records; there is no `WITHDRAWN` status and no
user-delete loop. Q7, Q8 and Q9 remain deferred. Public deployment remains explicitly out of
scope (§4.2); this is local-only by user choice.

### 4.2 Out of scope

See `docs/PRD.md` §7. Notable exclusions: real email/SMS notifications, mobile app, payments, databases/cloud hosting, third-party login, real-time chat, map/geolocation, multiplayer editing and automated AI decisions. Public deployment was cancelled on 2026-11-30 and is not a phase, milestone or deliverable in this plan; CampusCare is local-only.

## 5. Team structure (four members)

Names and matric numbers are intentionally **not** invented; fill them in the FOP report. Work is divided by responsibility, not by person until the user assigns identities.

| Seat | Primary responsibility | Secondary responsibility |
|---|---|---|
| Member 1 — Lead / backend core | `Main`, `AppConfig`, `ApiRouter`, `SessionManager` | Integration and launch checklist |
| Member 2 — Domain & persistence | Models, `UserManager`, `IssueManager`, `AssignmentManager`, `FileManager` | Restart/recovery tests |
| Member 3 — AI, validation & reports | `AIHelper`, `AIServiceException`, `InputValidator`, `ReportGenerator`, `JsonUtil` | AI fallback tests, report files |
| Member 4 — Frontend & QA | HTML/CSS/JS screens, `fetch` integration, `docs/TEST_PLAN.md` execution | Accessibility, screenshots for report |

All members review each other's commits. No member may weaken an academic restriction.

## 6. Delivery phases and milestones

| Phase | Name | Exit criteria | Roadmap section |
|---|---|---|---|
| P0 | Documentation & approval | All required docs exist, cross-checked, user approves D-01..D-15 | `DEVELOPMENT_ROADMAP.md` §2 |
| P1 | Skeleton & config | Project compiles, `Main` starts `HttpServer`, static GUI loads, `config.txt`/example work | §3 |
| P2 | Models, arrays, file I/O | All models/managers compile; load/save/restart tests pass | §4 |
| P3 | Auth & authorization | Register/login/logout/session/role checks pass backend tests | §5 |
| P4 | Issue lifecycle | Submit, review, assign, progress, resolve, close, reject with transition validation | §6 |
| P5 | AI integration | Single `AIHelper`, six advisory features, fallback + `ai_log.txt` verified | §7 |
| P6 | Reports, analytics, feedback | Report files saved; analytics and feedback review working | §8 |
| P7 | Frontend completion | Every role journey usable from GUI; no frontend-only security | §9 |
| P8 | Test, fix, package | Full `TEST_PLAN.md` passed; ZIP + report + video were explicitly excluded by the user and are out of scope | §10 |

## 7. Architecture at a glance

- One Java process: `Main` → `HttpServer` → `ApiRouter` → managers → `FileManager`.
- Java serves static files from `frontend/` and API under `/api`.
- Browser uses `fetch`; all decisions made in Java.
- Object stores: `User[]`, `CampusIssue[]`, `IssueHistory[]`, `Feedback[]`, `AIAnalysis[]`, `MaintenanceRecord[]`, `Session[]`, each with its own counter.
- AI calls: `ApiRouter` → `AIHelper.ask(prompt)` → `HttpURLConnection` → parse with `String` methods → log → respond.
- See `ARCHITECTURE.md` for full detail.

## 8. Quality gates

1. **Compile gate:** `javac -Xlint:all` with zero correctness warnings.
2. **Restart gate:** create data, stop, restart, confirm all records reappear.
3. **Security gate:** unauthorised role/ownership requests return 401/403; passwords never appear in files or responses.
4. **Array gate:** capacity-full behaviour throws `StorageException` and is tested.
5. **AI gate:** with no key/internet, AI endpoints return clear fallback and the rest of the app works.
6. **GUI gate:** every required role journey is reachable and functional through the browser.
7. **Docs gate:** any changed name/format/endpoint is updated in all affected documents.

## 9. Risks and mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Collections accidentally used | Academic penalty | Code review + `AGENTS.md` never-do + grep check before submission. |
| Scanner requirement forgotten | Mark loss | Explicit console mode in D-01 and test TC-CON-01. |
| AI key leaked | Security/academic failure | `.gitignore`, `config.example.txt`, no key in logs/source. |
| File corruption on crash | Data loss | `.tmp` write + `REPLACE_EXISTING` move + backups + skip-corrupt-line loader. |
| AI provider unavailable | Feature failure | Mandatory `AIServiceException` fallback; app remains usable. |
| Frontend hidden buttons mistaken for security | Security failure | Backend authorization in `ApiRouter` for every endpoint. |
| Scope creep with frameworks | Stack violation | Change-control rule in `DECISIONS_AND_CONSTRAINTS.md` §5. |

## 10. Deliverables for FOP submission

Per FOP template Part A §5–6:

1. One ZIP named `G<GroupNo>_T2_CampusCare.zip` containing source, frontend, `.txt` data files and run instructions.
2. Filled project report (Part B of the template) with class diagram, class descriptions, inheritance explanation, file formats, arrays, exceptions, AI feature, screenshots and requirements checklist.
3. 5–7 minute video covering introduction, code walkthrough, implementation, live demo, output files/restart, deliberate invalid input and individual contributions.

Documentation in this repository supplies the evidence targets for all three deliverables.

**Current scope note (2026-11-28):** the user narrowed P8 to real-provider AI success
verification only. The three deliverables above remain documented blueprint requirements
but are not being produced in this P8 work phase; see `DEVELOPMENT_ROADMAP.md` §10. The
limited real-provider verification was completed on 2026-11-28 with a local free-tier
Gemini key and redacted evidence. The user subsequently approved Gemini free tier with
`gemini-3.5-flash-lite` as D-06; that result does not create the ZIP, report or video.

**2026-11-30 note:** the gap-closure re-test (78 PASS / 0 FAIL plus GUI, static and console
evidence) added no deployment phase, public URL or new deliverable; D-22 remains CANCELLED /
NOT IN PLAN.
