# Campus-Care

CampusCare — AI-Powered University Campus Issue Reporting and Management System.

**Status:** implementation approved on 2026-11-27. Phases P0–P7 are complete: documentation, config, one-process server, static health screen, API health endpoint, models, arrays, validation, password hashing, sessions, `.txt` persistence, authentication endpoints, backend authorization, ownership checks, browser sign-in/registration screens, Scanner role actions, the full issue lifecycle (submit, review, assign, staff actions, feedback and validated status transitions), six advisory AI features with manual JSON/audit logging/safe fallback, administrator analytics, saved `.txt` reports and feedback review, and the 17-screen responsive role GUI all pass their compile, HTTP, console, browser and extraction checks. P8 real-provider AI success verification passed on 2026-11-28 with a local free-tier Gemini key and redacted evidence in `docs/evidence/P8_real_ai_output.txt` (21/21 checks); D-06 records the user-approved Gemini free-tier model `gemini-3.5-flash-lite`; ZIP, report, video, Q7 and Q9 were explicitly excluded by the user.

Start with [docs/README.md](docs/README.md) for the project overview, then use the root documents:

- [AGENTS.md](AGENTS.md) — rules for AI agents and developers
- [PROJECT_MASTERPLAN.md](PROJECT_MASTERPLAN.md) — scope, milestones, quality gates
- [REQUIREMENTS.md](REQUIREMENTS.md) — functional/non-functional requirements and traceability
- [ARCHITECTURE.md](ARCHITECTURE.md) — system design and class registry
- [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) — phase-by-phase build order
- [DECISIONS_AND_CONSTRAINTS.md](DECISIONS_AND_CONSTRAINTS.md) — decisions and open questions
- [FULL_CHAT_HISTORY.md](FULL_CHAT_HISTORY.md) — structured session record
- [docs/](docs/) — PRD, design system, security, API, data schema, test plan and deployment guide
