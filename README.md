# Campus-Care

CampusCare — AI-Powered University Campus Issue Reporting and Management System.

**Status:** implementation approved on 2026-11-27; implementation milestones P0–P8 are complete. On 2026-11-28 a full audit re-executed the project: clean Java 17 build, 119/119 scripted checks, historical redacted real Gemini verification (21/21), browser journeys for all three roles, five backend defect fixes and 10/10 fix-verification checks — see [`TEST_REPORT.md`](TEST_REPORT.md) and [`PROJECT_AUDIT_REPORT.md`](PROJECT_AUDIT_REPORT.md). The 2026-11-30 re-test added the student profile GUI and cross-role navigation fixes (71/71). A later 2026-11-30 gap-closure pass added student edit/withdraw of own `SUBMITTED` reports, administrator account creation, authenticated report download and application-record delete/shift-left loops; the fresh isolated API/state run passed **78 PASS / 0 FAIL**, with GUI, static and console evidence in `docs/evidence/2026-11-30_*.txt` (superseding 71/71). **The project is local-only:** public deployment was cancelled and removed from the plan on 2026-11-30; no external resource or public URL has been created. ZIP, report and video were explicitly excluded by the user; Q7, Q8 and Q9 remain deferred.

Start with [docs/README.md](docs/README.md) for the project overview, then use the root documents:

- [AGENTS.md](AGENTS.md) — rules for AI agents and developers
- [PROJECT_MASTERPLAN.md](PROJECT_MASTERPLAN.md) — scope, milestones, quality gates
- [REQUIREMENTS.md](REQUIREMENTS.md) — functional/non-functional requirements and traceability
- [ARCHITECTURE.md](ARCHITECTURE.md) — system design and class registry
- [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) — phase-by-phase build order
- [DECISIONS_AND_CONSTRAINTS.md](DECISIONS_AND_CONSTRAINTS.md) — decisions and open questions
- [FULL_CHAT_HISTORY.md](FULL_CHAT_HISTORY.md) — structured session record
- [docs/](docs/) — PRD, design system, security, API, data schema and test plan
- [TEST_REPORT.md](TEST_REPORT.md) — executed verification results and honest limitations
