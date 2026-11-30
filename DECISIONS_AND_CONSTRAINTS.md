# DECISIONS_AND_CONSTRAINTS.md — CampusCare

This file records every architecture/project decision, its source and its approval status. It is the canonical registry referenced by all other documents. `CONFIRMED` means the value came directly from the user brief or the FOP template. `APPROVED` means the team recommended it and the user accepted it on 2026-11-27. `OPEN` means a decision is still required. D-06 was later changed by explicit user approval on 2026-11-28; see §1 and §2.4. Section 6 records implementation-derived behaviour facts; those rows are not decisions.

## Approval record

The user gave blanket approval on 2026-11-27. All recommended defaults in this registry are now accepted for implementation, including D-02, D-05, D-06, D-08, D-09, D-10, D-11, D-12, D-13, D-14, D-15 and D-16. Q1–Q6 and Q10 are accepted with their recommended defaults. Q7 (group/matric/date details), Q8 (text of the image-only AI PDF) and Q9 (video platform) remain deferred and do not block code. On 2026-11-28 the user explicitly approved changing D-06 from its placeholder state to Gemini free tier with model `gemini-3.5-flash-lite`, following a successful redacted real-provider verification. The real AI key remains local-only in gitignored `config.txt`; never commit it.

## 1. Canonical registry

| ID | Decision | Status | Source / rationale |
|---|---|---|---|
| D-01 | Keep the HTML/CSS/JS GUI as the primary product **and** add an optional `Scanner`-driven diagnostic console mode in `Main`. | CONFLICT RESOLVED | The brief requires a text menu with `Scanner`; the FOP template requires a GUI and rejects console-only. Both are satisfied; the stricter GUI rule is never weakened. |
| D-02 | Target Java 17 LTS as the default; Java 21 is acceptable. | APPROVED default | Brief permits Java 17 or 21; user approved Java 17 on 2026-11-27. |
| D-03 | Frontend is HTML5 + CSS3 + vanilla JavaScript only. No React/Tailwind/other framework or CDN. | CONFIRMED | User explicitly prohibited introducing frameworks without approval. |
| D-04 | Backend uses built-in `HttpServer`; no Spring Boot, servlet container or database. | CONFIRMED | User technology stack and FOP restrictions. |
| D-05 | Array capacities: users 200, issues 500, history 2,000, feedback 500, AI analyses 1,000, maintenance records 500, sessions 50. | APPROVED | Needed for bounded plain arrays; must be documented and tested for limits. |
| D-06 | Selected AI provider is **Gemini free tier**, model `gemini-3.5-flash-lite`, using the OpenAI-compatible endpoint `https://generativelanguage.googleapis.com/v1beta/openai/chat/completions`. Provider, endpoint and model are read from `config.txt`; the key stays local-only. ILMUCode remains a brief recommendation only. | APPROVED 2026-11-28; real key local | User explicitly selected Gemini after the free-tier real-provider verification passed; no key was committed. |
| D-07 | Real API key lives only in gitignored `config.txt`; commit only `config.example.txt`. | CONFIRMED | Explicit AI requirement. |
| D-08 | Server listens on `http://localhost:8080` by default; port configurable in `config.txt`. | APPROVED | Local hackathon demo default. |
| D-09 | Sessions expire after 30 minutes of inactivity; AI endpoints limited to 10 requests per session per 10-minute window. | APPROVED | Security and cost control without collections. |
| D-10 | Priority values are `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`. | APPROVED | Brief requires priority management but does not enumerate values. |
| D-11 | Passwords hashed with PBKDF2WithHmacSHA256, 120,000 iterations, 16-byte random salt, 32-byte hash stored as hex. | APPROVED | Java built-in crypto; no external library. |
| D-12 | A Stitch-generated CampusCare UI pack exists in Downloads (`stitch_campuscare_sign_in_portal.zip`). Its design tokens are used as a **reference** in `docs/DESIGN_SYSTEM.md`; its Tailwind-based HTML is **not** adopted. | APPROVED (tokens only) | User approved the token-only approach on 2026-11-27; all CSS remains vanilla CSS3. |
| D-13 | Active sessions are not persisted; all users log in again after restart. | APPROVED | Sessions are runtime security state, not application data; improves restart safety. |
| D-14 | Reports named `<type>_yyyyMMdd_HHmmss.txt` under `reports/`. | APPROVED | Deterministic, sortable, avoids collisions. |
| D-15 | Additional recommended classes beyond the 18 proposed classes: `ApiRouter`, `AppConfig`, `SessionManager`, `Session`, `JsonUtil`, `SecurityUtil`, `ValidationException`, `AuthorizationException`, `NotFoundException`, `StorageException` (10 extra; 28 total). | APPROVED | Improve separation of HTTP, config, session, hashing, JSON and error concerns. Do not add classes merely to raise the count. |
| D-16 | Text files use pipe-delimited fields with backslash escaping (`\|`, `\\`, `\n`, `\r`). | APPROVED | Simple to implement with `String.split` and `StringBuilder`; no CSV library. |
| D-17 | Backend serves static frontend files and exposes the API from one process. | CONFIRMED | User requested one launchable application. |
| D-18 | Exact role names: `STUDENT`, `MAINTENANCE_STAFF`, `ADMINISTRATOR`. | CONFIRMED | Derived from the three roles in the brief. |
| D-19 | Exact categories and statuses are those in `docs/DATA_SCHEMA.md`. | CONFIRMED | Explicitly listed in the brief. |
| D-20 | AI output is advisory; administrator retains final control over priority, assignment and resolution. | CONFIRMED | Explicit AI requirement. |
| D-21 | Inheritance, polymorphism and custom exceptions beyond AI are treated as **mandatory**, despite the early brief calling them optional/rubric-only. | CONFLICT RESOLVED | The later “Mandatory academic requirements” list explicitly requires an inheritance hierarchy, overridden methods, runtime polymorphism and custom exceptions. The stricter later requirement wins. |
| D-22 | Public deployment: **cancelled and removed from the plan** on 2026-11-30. CampusCare is local-only. | CANCELLED / NOT IN PLAN | No hosting account, billing instrument, DNS record, VM, certificate or public URL will be created. Historical research artifacts are retired and must not be executed without a new explicit decision. |

## 2. Conflicts and how they were handled

### 2.1 Scanner menu vs compulsory GUI

- **Requirement A (brief):** “Use at least 10 Java classes and a text menu that reads input with `Scanner`.”
- **Requirement B (FOP template Part A §3):** “GUI required. A console-only program is not accepted.”
- **Resolution (D-01):** The default launch (`java -cp ... campuscare.Main`) starts the HTTP server and serves the GUI. An explicit flag (`--console`) starts a `Scanner` menu that demonstrates flow of structure and can perform a limited diagnostic subset (login, list issues, generate report). This keeps the GUI compulsory and still demonstrates `Scanner`. The console mode is never the only interface.

### 2.2 “Any frontend” in template vs fixed frontend stack in brief

- Template allows any frontend; the user brief fixes HTML5/CSS3/vanilla JS.
- **Resolution:** Follow the stricter, more specific brief (D-03). The Tailwind-based Stitch HTML is not adopted; only its design tokens are referenced (D-12).

### 2.3 “No `java.util.*` to store objects” vs allowed JDK utilities

- The FOP template says no Collections Framework classes to store objects.
- `String.split()` and `File.list()` return `String[]` parsing buffers; `StringBuilder`, `SecureRandom`, `LocalDateTime` are not Collections and are allowed. Session tokens use `SecureRandom` hex, not `java.util.UUID`.
- **Resolution:** Prohibit collection types as object stores; allow non-collection JDK utilities (AGENTS.md §5).

### 2.4 AI provider recommendation vs no invented credentials

- ILMUCode is recommended by the brief, but no ILMUCode key or endpoint was supplied.
- **Resolution:** Generic placeholders were used during P0–P7. On 2026-11-28 the user explicitly approved Gemini free tier with `gemini-3.5-flash-lite` and its OpenAI-compatible endpoint as the selected provider/model (D-06); the key remains local-only (D-07).

### 2.5 “Optional” OOP/exceptions vs later mandatory list

- Early brief: inheritance, polymorphism and custom exceptions beyond AI are “optional and assessed in the rubric”.
- Later mandatory list: “Implement at least one inheritance hierarchy… Override methods… Demonstrate runtime polymorphism… Implement custom exception classes.”
- **Resolution (D-21):** Treat all of them as mandatory. The later, more specific mandatory list is stricter.

## 3. Hard constraints (cannot be waived without user approval)

1. Java-only backend; all business logic in Java.
2. Plain object arrays + separate `int` counters; no Collections Framework object storage.
3. GUI connected to Java backend; no console-only submission.
4. At least 10 meaningful classes; inheritance, polymorphism, custom exceptions.
5. All data in `.txt`, reloaded on restart, reports saved to file.
6. Single `AIHelper` with `String ask(String prompt)` via `HttpURLConnection`; manual JSON; `AIServiceException` fallback; `ai_log.txt`.
7. Backend authorization for all roles.
8. No real secrets in source or Git.

## 4. Accepted and deferred decisions (non-blocking)

Q1–Q6 and Q10 were accepted with the recommended defaults on 2026-11-27. Q7–Q9 remain deferred but do not block implementation.

| # | Question | Status / default |
|---|---|---|
| Q1 | Approve D-12: use the Stitch design tokens as the official visual design, and ignore its Tailwind markup? | Accepted — keep tokens as reference, rebuild in vanilla CSS. |
| Q2 | Confirm D-10 priority values `LOW/MEDIUM/HIGH/CRITICAL`. | Accepted — use them. |
| Q3 | Confirm D-05 capacities and D-08/D-09 runtime limits. | Accepted — use proposed values. |
| Q4 | Choose/confirm the AI provider endpoint and model name for `config.example.txt` (no real key). | Accepted — originally generic placeholders; updated 2026-11-28 to the Gemini free-tier endpoint and `gemini-3.5-flash-lite` with the key still a placeholder. |
| Q5 | Confirm D-13 that sessions are intentionally lost on restart. | Accepted — yes. |
| Q6 | Confirm D-02 Java 17 as the compile target. | Accepted — Java 17. |
| Q7 | Confirm group/matric details and submission date for the FOP report cover page. | Deferred — leave placeholders; do not invent. |
| Q8 | If `AI (1).pdf` contains extra written rules beyond the brief, paste its text. | Deferred — brief is authoritative until text is supplied. |
| Q9 | Choose the video upload platform/link format for FOP §6. | Deferred — MP4 with report link placeholder. |
| Q10 | Should re-opening a stored AI analysis create a new `ai_log.txt` view entry, or is one entry per generated reply sufficient? | Accepted — one entry per generated reply; stored views reference it. |

## 5. Change-control rule

If any decision in this registry changes, update in the same commit:

- `AGENTS.md` (rules)
- `REQUIREMENTS.md` (traceability)
- `ARCHITECTURE.md` (components)
- `docs/DATA_SCHEMA.md` (fields/files/arrays)
- `docs/API_SPEC.md` (endpoints/validation)
- `docs/TEST_PLAN.md` (test IDs)
- `docs/DEPLOYMENT_GUIDE.md` (configuration)
- `config.example.txt` (non-secret endpoint/model values)
- `docs/REAL_AI_VERIFICATION.md` (verification runbook)

## 6. Implementation-derived behaviour recorded 2026-11-30 (not new decisions)

The rows below describe behaviour already implemented and tested in the local
working tree. They are recorded for documentation consistency only: they are not
user-approved decisions, they do not create a D-23, and they do not change
D-01–D-22, the seven status names, categories, role names, capacities, port or AI
limits. Q7, Q8 and Q9 remain deferred.

| ID | Recorded behaviour | Boundary preserved | Evidence |
|---|---|---|---|
| IMPL-01 | `PUT /api/issues/{id}` lets the reporter edit title, description, category and location while the issue is `SUBMITTED`; Java validates every field, refreshes `updatedAt` and writes an `EDIT` history row. | Student role and reporter ownership required; no status change; Edit report control in `student-issue-detail.html` with `js/student.js` | TC-STU-07a, TC-STU-07b, TC-UI-11; `docs/evidence/2026-11-30_full_api_output.txt` |
| IMPL-02 | `DELETE /api/issues/{id}` withdraws by deleting the whole issue and its related history, feedback, AI analysis and assignment rows with plain-array shift-left loops; no `WITHDRAWN` status exists. | Same role/ownership/`SUBMITTED` guards; seven fixed statuses unchanged; confirmation in the detail page and “Report withdrawn.” for `?withdrawn=1` on `student-issues.html`; no user-delete loop | TC-STU-07b, TC-STU-07c, TC-ARR-04, TC-UI-11; same API evidence |
| IMPL-03 | `POST /api/admin/administrators` creates an administrator with a PBKDF2 salted hash; role is forced to `ADMINISTRATOR`; confirmation, department 2–100, clearance 1–5 and duplicate-email validation run in Java; form in `admin-staff.html` with `js/admin.js`. | Shared admin guard; no new role and no user-delete loop; role spoof in the body is ignored | TC-ADM-02c, TC-UI-12; same API evidence |
| IMPL-04 | `GET /api/admin/reports/{fileName}` returns the report as a UTF-8 `text/plain` attachment with `nosniff` and `no-store` headers; `ReportGenerator.readReport` accepts only names from `File.list()`-based `listReports()` and rejects empty, traversal (`..`, `/`, `\`) and unlisted names. | Admin bearer session required; read-only, so no persistence change; no public URL and D-22 stays CANCELLED / NOT IN PLAN | TC-ADM-09b, TC-SEC-04, TC-UI-13; same API evidence |

Fresh local evidence: `docs/evidence/2026-11-30_full_api_output.txt` records
78 PASS / 0 FAIL and supersedes the earlier 71/71 total;
`docs/evidence/2026-11-30_gap_gui_output.txt` records the new browser journeys
with zero uncaught JavaScript errors and expected 404s only for withdrawn or
missing issue IDs; `docs/evidence/2026-11-30_downloaded_report.txt` is a
370-byte downloaded report copy; `docs/evidence/2026-11-30_static_gaps_output.txt`
records a clean Java 17 `-Xlint:all` compile (28 sources, 29 classes), seven
`node --check` passes and zero forbidden collection declarations or imports.
The historical redacted P8 Gemini verification (21/21) remains valid; no fresh
real-provider success, NetBeans compile, four-member UAT or real-device mobile
emulation is claimed in this engagement. Public deployment remains cancelled.
