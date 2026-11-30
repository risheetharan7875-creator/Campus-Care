# CampusCare — AI-Powered University Campus Issue Reporting and Management System

## 1. Project introduction

CampusCare is a university campus maintenance reporting and management system built for a Fundamentals of Programming group project. Students report issues in teaching blocks and residential colleges, administrators review and assign them, and maintenance staff record progress and resolution. Advisory AI helps classify, prioritise, summarise and find duplicate issues, but humans make all final decisions.

- **Track:** 2 – Campus Life & Student Services
- **Primary SDG:** 11 – Sustainable Cities and Communities
- **Secondary SDG:** 16 – Peace, Justice and Strong Institutions
- **Backend:** Java 17 with built-in `HttpServer`
- **Frontend:** HTML5, CSS3, vanilla JavaScript (served by Java)
- **Storage:** plain `.txt` files, plain arrays with counters

## 2. Features

### Students

- Register, log in/out, view and edit own profile
- Submit maintenance complaints with category/location
- Edit or withdraw own `SUBMITTED` reports; withdrawal removes the related records
- View, search and filter own complaints
- Track status and maintenance history
- View advisory AI analysis
- Submit feedback after resolution

### Maintenance staff

- Log in/out, view assigned issues
- Accept or decline assignments with reason
- Update progress and record maintenance actions
- Submit resolution remarks
- View completed work and own work history

### Administrators

- Log in/out, manage users, create staff and administrator accounts
- Review all issues, search/filter, set priority, assign staff
- Monitor status and validate transitions
- View analytics, generate `.txt` reports and download saved reports
- View AI insights/history and student feedback

### AI assistance

Category recommendation, priority recommendation, complaint summary, possible duplicates, maintenance insights and campus summaries. Every displayed AI reply is logged to `data/ai_log.txt`. If the key or internet is unavailable, `AIServiceException` is caught and a clear fallback is shown while the rest of the system keeps working.

## 3. Screenshot placeholders

These placeholders map to the FOP report §4 screenshots. Replace with real captures after P7.

| # | Placeholder | Evidence file |
|---|---|---|
| Figure 1 | Landing / sign-in screen | `screenshots/01_signin.png` |
| Figure 2 | Student registration screen | `screenshots/02_register.png` |
| Figure 3 | Student dashboard and submit-report form | `screenshots/03_student_submit.png` |
| Figure 4 | Student issue tracking and history | `screenshots/04_student_track.png` |
| Figure 5 | Staff assigned queue and detail | `screenshots/05_staff_queue.png` |
| Figure 6 | Staff progress/resolution entry | `screenshots/06_staff_resolve.png` |
| Figure 7 | Admin all-issues review and assignment | `screenshots/07_admin_review.png` |
| Figure 8 | Analytics and generated report file | `screenshots/08_admin_report.png` |
| Figure 9 | AI advisory result | `screenshots/09_ai_result.png` |
| Figure 10 | AI fallback message | `screenshots/10_ai_fallback.png` |
| Figure 11 | Custom exception / invalid input | `screenshots/11_validation_error.png` |
| Figure 12 | Data files before and after restart | `screenshots/12_restart.png` |

## 4. Technology stack

| Layer | Choice |
|---|---|
| Backend | Java 17 (21 acceptable) |
| HTTP server | `com.sun.net.httpserver.HttpServer` |
| Frontend | HTML5, CSS3, vanilla JavaScript |
| Communication | Fetch API → JSON HTTP endpoints |
| AI | `java.net.HttpURLConnection` via `AIHelper` |
| Persistence | UTF-8 `.txt` files |
| Object storage | Plain arrays + separate `int` counters |
| IDE | VS Code (NetBeans-compatible) |

No Spring, React, database, Firebase or external JSON library.

## 5. Prerequisites

- JDK 17 or 21
- VS Code or NetBeans
- Modern browser
- Optional AI API key for AI features (not required to run)

## 6. Installation

Cross-platform, step-by-step instructions are in the root [`README.md`](../README.md#run-campuscare-on-your-own-laptop). The short version is:

```powershell
cd Campus-Care
Copy-Item config.example.txt config.txt   # macOS/Linux: cp config.example.txt config.txt
# Edit config.txt with local values; leave apiKey blank to use the fallback
```

Compile and start:

```powershell
mkdir -Force build                         # macOS/Linux: mkdir -p build
javac --release 17 -Xlint:all -d build (Get-ChildItem -Recurse -Filter *.java src\main\java | ForEach-Object { $_.FullName })
java -cp build campuscare.Main
```

On macOS/Linux, compile with:

```bash
find src/main/java -type f -name '*.java' -print0 | xargs -0 javac --release 17 -Xlint:all -d build
```

Open `http://localhost:8080/`.

## 7. Configuration

See `docs/DEPLOYMENT_GUIDE.md` §3. `config.txt` is gitignored; only `config.example.txt` is committed. Leave `apiKey=` blank to test the fallback path.

## 8. How to run

| Command | Mode |
|---|---|
| `java -cp build campuscare.Main` | GUI server (default) |
| `java -cp build campuscare.Main --console` | Optional `Scanner` diagnostic menu (D-01) |

## 9. User roles

| Role | Main screens |
|---|---|
| Student | Dashboard, My issues, Submit report, Feedback |
| Maintenance Staff | Dashboard, Assigned issues, Completed work |
| Administrator | Dashboard, All issues, Users, Feedback, Reports, AI insights |

Authorization is enforced in the Java backend; UI hiding is not security.

## 10. AI setup

1. Get a Gemini free-tier key (D-06); ILMUCode remains only a brief recommendation.
2. Set `aiEndpoint`, `aiModel`, `apiKey` in local `config.txt`.
3. Start app and use AI buttons. Replies appear with “Advisory only” and are appended to `data/ai_log.txt`.
4. To test fallback, blank the key or disconnect internet; the app remains usable.

## 11. File storage explanation

| File | Contents |
|---|---|
| `data/users.txt` | Users with PBKDF2 hash/salt and role-specific extras |
| `data/issues.txt` | All issues |
| `data/history.txt` | Status/action audit trail |
| `data/assignments.txt` | Staff assignment/work records |
| `data/feedback.txt` | Student feedback |
| `data/ai_analysis.txt` | Structured AI analyses |
| `data/ai_log.txt` | Every AI reply/fallback shown |
| `data/server.log` | Startup and error warnings |
| `reports/*.txt` | Generated reports |
| `config.txt` | Local configuration and key (gitignored) |

Formats, escaping and examples: `docs/DATA_SCHEMA.md`.

## 12. Testing

Run the cases in `docs/TEST_PLAN.md`. Key evidence: restart (TC-FIO-02), array capacity (TC-ARR-02), invalid transitions (TC-ADM-07), authorization (TC-SEC-01..03), AI fallback (TC-AI-08) and compile gate (TC-REG-02).

**Current status (2026-11-30):** the four formerly deferred gaps — student edit/withdraw,
administrator account creation, authenticated report download and application-record
delete/shift-left loops — are implemented and tested. The latest isolated API/state run passed
**78 PASS / 0 FAIL** (`docs/evidence/2026-11-30_full_api_output.txt`, superseding the earlier
71/71 run), with fresh GUI (`docs/evidence/2026-11-30_gap_gui_output.txt`), static
(`docs/evidence/2026-11-30_static_gaps_output.txt`) and console
(`docs/evidence/2026-11-30_console_output.txt`) evidence. The project is local-only; public
deployment is CANCELLED / NOT IN PLAN. Fresh real Gemini success is not claimed in this pass
(the redacted 21/21 run remains historical). Q7, Q8 and Q9 remain deferred.

The FOP report uses four additional evidence images: `docs/evidence/class_diagram.png`
(UML class diagram for report §2.1), `error_responses_render.png` (custom exception JSON),
`generated_report_render.png` (a real report file) and `restart_evidence_render.png`
(restart harness output). The filled report is `FOP_Project_Report_CampusCare.docx`.

## 13. Team contributions

Names and matric numbers are intentionally placeholders; supply them before submission.

| Member | Primary contribution | Secondary |
|---|---|---|
| 1 (Leader) | Main, AppConfig, ApiRouter, SessionManager | Integration |
| 2 | Models, managers, FileManager | Restart tests |
| 3 | AIHelper, exceptions, validators, reports, JSON | AI tests |
| 4 | Frontend HTML/CSS/JS, fetch integration | QA, accessibility, screenshots |

The FOP report §8 must list real names/matrics once provided.

## 14. Academic requirements

This project satisfies the FOP requirements through:

- Java-only backend with GUI connected by HTTP/Fetch
- At least 10 meaningful classes with comments
- Plain arrays and separate counters; no Collections Framework storage; add/search/update and application-record delete via shift-left loops
- Abstract `User` with `Student`, `MaintenanceStaff`, `Administrator` subclasses, overrides and runtime polymorphism
- Custom exceptions (`AIServiceException`, `ValidationException`, `AuthorizationException`, `NotFoundException`, `StorageException`)
- `.txt` persistence, restart reload, reports, safe missing/corrupt file handling
- Single `AIHelper.ask(String)` with `HttpURLConnection`, manual JSON, `config.txt` key, fallback and `ai_log.txt`
- Backend-enforced role authorization
- `Scanner` console mode alongside compulsory GUI (D-01)

See `REQUIREMENTS.md` §4–5 for the course-topic and academic traceability matrices.

## 15. Documentation index

- `AGENTS.md` — agent/developer rules
- `PROJECT_MASTERPLAN.md` — vision, milestones, quality gates
- `REQUIREMENTS.md` — FR/NFR, course-topic mapping, traceability
- `ARCHITECTURE.md` — components, classes, data flow
- `DEVELOPMENT_ROADMAP.md` — phase-by-phase build order
- `DECISIONS_AND_CONSTRAINTS.md` — decision registry and open questions
- `FULL_CHAT_HISTORY.md` — structured session record
- `docs/PRD.md`, `docs/DESIGN_SYSTEM.md`, `docs/SECURITY_CHECKLIST.md`, `docs/API_SPEC.md`, `docs/DATA_SCHEMA.md`, `docs/TEST_PLAN.md`
- `TEST_REPORT.md` — executed audit results, totals and honest limitations
- `FOP_Project_Report_CampusCare.docx` — filled FOP report (video section omitted by request)
- `PROJECT_AUDIT_REPORT.md` — historical source audit, defect fixes and local verification
