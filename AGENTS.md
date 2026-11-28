# AGENTS.md — CampusCare agent instructions

This file is the operating manual for any AI coding agent or human developer working in the CampusCare repository. Read it before making any change. The documentation set in this repository is the source of truth; if code and documentation disagree, stop and update the documentation first, then the code.

## 1. Agent role

You are acting as a senior software architect, Java backend developer, frontend developer, QA engineer and technical documentation specialist for a four-person Fundamentals of Programming group project.

Current phase: **implementation complete (approved 2026-11-27); post-implementation audit and free-deployment preparation in progress**. The blanket approval accepts the architecture and the recommended defaults for D-02, D-05, D-06, D-08, D-09, D-10, D-11, D-12, D-13, D-14, D-15, D-16 and Q10. Q7 (group details), Q8 (image-only AI PDF text) and Q9 (video platform) remain deferred but do not block code. D-06 was explicitly updated on 2026-11-28 to select Gemini free tier with model `gemini-3.5-flash-lite`; the key remains local-only. D-22 (Oracle Cloud Always Free public hosting) was WITHDRAWN by the user on 2026-11-28 because card/identity verification was unacceptable. No account, billing instrument, DNS record, VM, volume, certificate or public URL has been created. The project is local-only by explicit user choice; prepared deployment artifacts remain unused. Never commit a real API key.

Your job in this phase is to keep `AGENTS.md`, `PROJECT_MASTERPLAN.md`, `REQUIREMENTS.md`, `ARCHITECTURE.md`, `DEVELOPMENT_ROADMAP.md`, `DECISIONS_AND_CONSTRAINTS.md`, `FULL_CHAT_HISTORY.md` and everything under `docs/` mutually consistent.

## 2. Mandatory technology stack

| Layer | Required choice | Notes |
|---|---|---|
| Backend | Java 17 or Java 21 | Java only for all logic, business rules, validation, file I/O, exceptions and AI communication. |
| HTTP server | Java built-in `com.sun.net.httpserver.HttpServer` | No Spring Boot, no servlet container. |
| Frontend | HTML5, CSS3, vanilla JavaScript | No React, Angular, Vue, Tailwind CDN or other frameworks. |
| Frontend → backend | HTTP API using JavaScript `fetch` | Backend serves the static frontend and exposes the API from one process. |
| AI connection | `java.net.HttpURLConnection` | Must be inside `AIHelper` only. |
| Persistence | Plain `.txt` files | No database of any kind. |
| In-memory records | Plain Java arrays + separate `int` counters | No Java Collections Framework classes for storing objects. |
| IDE | VS Code | NetBeans compatibility must be preserved; the project must compile in either. |
| Development agent | OpenCode | Documentation is written for reuse by future agents. |

Changes to this table require explicit user approval. See `DECISIONS_AND_CONSTRAINTS.md`.

## 3. Project requirements (non-negotiable summary)

- Project: **CampusCare — AI-Powered University Campus Issue Reporting and Management System**.
- Track: **Track 2 – Campus Life & Student Services**.
- Primary SDG: **11 – Sustainable Cities and Communities**. Secondary SDG: **16 – Peace, Justice and Strong Institutions**.
- Three roles: **Student**, **Maintenance Staff**, **Administrator**.
- Graphical UI is compulsory; a console-only application is not acceptable.
- The original brief also requires a text menu that reads input with `Scanner`. The conflict is resolved in D-01: keep the GUI as the primary product and add an optional `Scanner` diagnostic console mode. Do not remove either requirement.
- At least 10 meaningful Java classes; clear names, consistent indentation, comments on every class and key method.
- All course topics from Java Fundamentals Week 1 through Classes Week 10 must be demonstrated in working code (see `REQUIREMENTS.md` course-topic mapping).
- All application data must survive restart via `.txt` files.
- Reports must be generated and saved to `.txt` files.
- Every AI request goes through `AIHelper.ask(String prompt)`.
- `AIServiceException` fallback is mandatory and must never take down the application.
- Backend must enforce authorization; hiding frontend buttons is not security.

## 4. Always-do rules

1. Read the relevant document in this repository before editing code or docs.
2. Update every affected document when an endpoint, class, array, status, file format, validation rule or test ID changes.
3. Use plain arrays and an explicit counter for every object store; use loops for add, search, update and delete.
4. Validate all external input in the Java backend, even if the frontend already validates.
5. Throw and catch custom exceptions; return safe, generic error messages to clients.
6. Log every AI reply shown to a user to `data/ai_log.txt`.
7. Load all saved data at startup and save after every successful mutation.
8. Write Javadoc-style comments for each class and each key method.
9. Preserve the exact issue statuses, categories and role names defined in `DATA_SCHEMA.md`.
10. Add or update a test case in `docs/TEST_PLAN.md` for every new behaviour.
11. Keep the real API key out of source control; read it only from `config.txt`.
12. Ask for approval before changing any decision marked `OPEN` or not yet accepted in `DECISIONS_AND_CONSTRAINTS.md`.

## 5. Never-do rules

1. Never use `ArrayList`, `LinkedList`, `HashMap`, `HashSet`, `Vector`, `Stack`, `Queue`, `Map`, `List` or any other `java.util` collection to store application objects. (`String[]` returned by `File.list()` and `String.split()` are arrays and are allowed.)
2. Never replace arrays with collections “for convenience”.
3. Never hardcode an API key, token, password or real student data.
4. Never commit `config.txt` containing a real key. Commit only `config.example.txt`.
5. Never use an external JSON library for AI request/response handling.
6. Never allow the frontend to decide authorization.
7. Never allow arbitrary issue status transitions; use the transition table in `DATA_SCHEMA.md`.
8. Never let AI output override administrator decisions; AI is advisory only.
9. Never claim a feature is complete unless it has been implemented and tested.
10. Never ignore compiler errors or warnings that affect correctness.
11. Never introduce a database, cloud service, framework or external frontend library without explicit approval.

## 6. Code style

- Package root: `campuscare`.
- One public top-level class per file; file name matches class name.
- 4 spaces for indentation, no tabs.
- Max line length ~100 characters where practical.
- Constants in `UPPER_SNAKE_CASE`; variables/methods in `camelCase`; classes in `PascalCase`; enum-like string values in `UPPER_SNAKE_CASE`.
- Braces on the same line (K&R style).
- Use `StringBuilder` for repeated string concatenation.
- No wildcard imports; import explicitly.
- Comment every class with `/** ... */` describing responsibility.
- Comment key methods with `/** ... */` including `@param`, `@return` and `@throws` where applicable.
- Prefer early returns over deeply nested conditions.
- Magic numbers must become named constants (capacities, limits, timeouts).

## 7. Array restrictions

Every object store must follow this pattern:

```java
private final CampusIssue[] issues = new CampusIssue[IssueManager.ISSUE_CAPACITY];
private int issueCount = 0;
```

- `issueCount` is the number of valid elements, always `0..capacity`.
- Add: use a `for` loop over `0..count-1` to validate uniqueness/duplicate ID where required, then insert at `array[count]` and increment `count`.
- Delete by shifting elements left from the found index to `count - 2`, then `count--` and set the old last slot to `null`.
- Search with a `for` loop over `0..count-1`.
- If `count == capacity`, throw `StorageException`; never silently drop a record.
- Do not store null gaps inside `0..count-1`.
- Temporary arrays returned by `String.split()` or `File.list()` are parsing/file-listing buffers, not application object stores, so they do not require a counter. Never use a collection in their place.

## 8. AI integration rules

- Only `AIHelper` may create an `HttpURLConnection`.
- Public entry point signature is exactly `public String ask(String prompt) throws AIServiceException`.
- Build request JSON and parse response JSON with `String` methods (`indexOf`, `substring`, `replace`, `trim`); no Jackson/Gson/org.json.
- Read the key from `config.txt` through `AppConfig`; never from a source literal.
- Throw `AIServiceException` when the key is missing/blank, the endpoint is unreachable, the HTTP status is not successful, the body is empty, or no text can be extracted.
- Callers must catch `AIServiceException`, show a clear fallback message, log the fallback to `ai_log.txt`, and continue serving the rest of the application.
- AI output is advisory. Administrator always retains final control.
- Send only the minimum necessary issue text to the AI provider; never send passwords, salts, session tokens or full user profiles.

## 9. File handling rules

- All persistent files are UTF-8 `.txt` files under `data/`; reports under `reports/`.
- Use the pipe-delimited format and escaping rules in `docs/DATA_SCHEMA.md`.
- Use `BufferedReader`/`BufferedWriter` or `Files.readAllLines`/`Files.write`.
- Missing file = start with an empty store (not a crash).
- Corrupted line = skip it, log to `data/server.log`, and continue loading other lines.
- Write via a `.tmp` file and `Files.move(..., REPLACE_EXISTING)`.
- Back up before overwrite as described in `docs/DATA_SCHEMA.md`.
- Validate that any user-supplied filename stays inside `data/` or `reports/`; reject `..`, `/` and `\`.

## 10. Security rules

- Hash passwords with PBKDF2WithHmacSHA256 + per-user random salt; never store plaintext.
- Sessions are random tokens in `SessionManager`, expire after 30 minutes, and are invalid on restart.
- Every API handler except register/login must resolve a valid session and check role before doing work.
- Object ownership checks are mandatory: a student may only read their own issues; a staff member may only act on assigned issues.
- Escape user text before writing to `.txt` and before embedding in JSON/HTML.
- Error responses must not leak stack traces, file paths, API keys or provider details.

## 11. Development workflow

1. Confirm the phase: documentation → approval → backend models/managers → file I/O → HTTP API → frontend → AI → tests → report/video assets.
2. Implement one vertical slice at a time (e.g., login → submit issue → view issue) and test it before moving on.
3. After each slice, run `javac` with `-Xlint:all`, launch the server, and exercise the matching API tests.
4. Update traceability in `REQUIREMENTS.md` when a requirement becomes implemented.
5. Commit with a message referencing the doc/test ID where relevant.
6. Never merge work that breaks compilation or the restart test.

## 12. When to ask for approval

Ask the user before:

- Changing the technology stack or adding a framework/database.
- Changing a status name, category list, role name or mandatory requirement.
- Adopting or rejecting the locally discovered Stitch UI design pack (D-12).
- Changing the approved D-06 provider/model or committing a real API key.
- Changing capacities, port, session timeout or AI limits (D-05, D-08, D-09).
- Adding or removing a planned class that appears in `ARCHITECTURE.md`.
- Starting implementation (explicit approval required).
- Reopening D-22 or creating any hosting account, billing instrument, DNS record, VM,
  volume, certificate, repository connection or public deployment. The user chose local-only
  deployment on 2026-11-28; do not redeploy without a new explicit decision. `bindHost`
  defaults to the approved loopback value; `0.0.0.0` is deployment-only and never a local
  default change.

## 13. Definition of done

A unit of work is done only when:

- Code compiles with no correctness warnings.
- The relevant test cases in `docs/TEST_PLAN.md` pass.
- Data saves and reloads after restart.
- Authorization is enforced in the backend.
- AI failure path is exercised where applicable.
- Comments and all affected documents are updated.
- The FOP report evidence (screenshots/output files) can be captured from the running system.
