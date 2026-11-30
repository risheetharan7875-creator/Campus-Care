# SECURITY_CHECKLIST.md — CampusCare

Use this checklist before every release and during code review. Every unchecked item blocks submission. Security is enforced in the Java backend; frontend visibility rules are UX only.

## 1. Authentication

- [ ] `POST /api/auth/register` creates only `STUDENT` accounts; role from request body is ignored.
- [ ] `POST /api/auth/login` looks up active users by exact email and verifies PBKDF2 hash.
- [ ] Failed login returns generic `401 Invalid email or password` (no account enumeration).
- [ ] Inactive accounts cannot log in.
- [ ] `POST /api/auth/logout` removes only the current session token from `Session[]`.
- [ ] `GET /api/auth/me` requires a valid bearer token.
- [ ] Registration rejects duplicate email and duplicate matric number via loop search.
- [ ] Test IDs: TC-AUTH-01, TC-AUTH-02, TC-AUTH-03, TC-SEC-05.

## 2. Password hashing

- [ ] Passwords hashed with `PBKDF2WithHmacSHA256`.
- [ ] 120,000 iterations, 16-byte random salt from `SecureRandom`, 32-byte hash.
- [ ] Salt and hash stored as hex in `data/users.txt`; plaintext password never stored.
- [ ] Compare uses constant-time check (`MessageDigest.isEqual` on decoded bytes).
- [ ] Password minimum 8 characters with at least one letter and one digit.
- [ ] Administrator accounts created through `POST /api/admin/administrators` use the same PBKDF2 hash and per-user salt; `confirmPassword` must match.
- [ ] No password appears in logs, API responses, error messages or AI prompts.
- [ ] Test IDs: TC-SEC-05, TC-ADM-02c.

## 3. Authorization

- [ ] Every `/api/**` handler except register/login resolves a session first.
- [ ] Role check performed in `ApiRouter` before manager calls.
- [ ] Student can read only issues where `reporterId == session.userId`.
- [ ] Staff can act only on assignments where `staffId == session.userId`.
- [ ] Admin-only endpoints reject students/staff with `403`.
- [ ] Admin cannot deactivate self or the last active administrator.
- [ ] `PUT`/`DELETE /api/issues/{id}` require role `STUDENT`, `reporterId == session.userId` and status `SUBMITTED`.
- [ ] Edit changes only title, description, category, location and `updatedAt`, and appends an `EDIT` history row.
- [ ] Withdrawal deletes the issue and its history/feedback/AI/assignment rows; no `WITHDRAWN` status exists.
- [ ] `POST /api/admin/administrators` is admin-only and forces role `ADMINISTRATOR` regardless of the request body.
- [ ] `GET /api/admin/reports/{fileName}` requires a valid admin bearer token.
- [ ] Hiding a button in HTML is never the only control.
- [ ] Test IDs: TC-SEC-01, TC-SEC-02, TC-SEC-03, TC-ADM-01, TC-STU-07a/b/c, TC-ADM-02c, TC-ADM-09b, TC-SEC-04.

## 4. Session handling

- [ ] Token is a 32-character random hex string from `SecureRandom` (no `java.util.UUID`), stored in `Session[]`.
- [ ] `Authorization: Bearer <token>` header required; query-string tokens not accepted.
- [ ] 30-minute inactivity expiry enforced on every request (D-09).
- [ ] `lastAccessAt` updated on valid request.
- [ ] `logout` shifts the session array left and decrements `sessionCount`.
- [ ] Sessions are not persisted; restart invalidates all tokens (D-13).
- [ ] `sessionCount` never exceeds `SESSION_CAPACITY`; full → `StorageException` → 503/413.
- [ ] AI request counter resets every 10 minutes; cap 10 requests per window (D-09).
- [ ] Test IDs: TC-SEC-01, TC-AI-08, TC-ARR-02.

## 5. API validation

- [ ] `Content-Type: application/json; charset=utf-8` required for POST/PUT with body.
- [ ] Flat JSON parsed with `JsonUtil` string methods; malformed body → 400.
- [ ] Unknown route → 404; wrong method → 405.
- [ ] Query filters use whitelisted values for category/status/priority.
- [ ] IDs are validated for expected prefix and simple characters before loop search.
- [ ] All responses include UTF-8 charset header.
- [ ] Test IDs: TC-API-01, TC-API-02, TC-API-03.

## 6. Secret management

- [ ] `config.txt` is listed in `.gitignore` before first commit.
- [ ] Only `config.example.txt` is committed, with `apiKey=YOUR_API_KEY_HERE` and non-secret D-06 Gemini endpoint/model defaults.
- [ ] `git grep -i "api[_-]?key"` finds no real key in tracked source.
- [ ] No credential appears in screenshots, report or video.
- [ ] Evaluator instructions explain how to create `config.txt` locally.
- [ ] Test ID: TC-SEC-04a (credential hygiene). The 2026-11-30 harness split this from
      report-download authorization (TC-SEC-04); older credential-hygiene evidence still uses
      TC-SEC-04.

## 7. API key protection

- [ ] `AppConfig` reads `apiKey` from `config.txt` only; no source-code literal.
- [ ] Blank/missing/whitespace key causes `AIServiceException` on AI requests.
- [ ] API key sent only as HTTP header to the configured AI endpoint over HTTPS.
- [ ] Key never written to `ai_log.txt`, `server.log`, API responses or GUI.
- [ ] D-06 Gemini endpoint/model are configurable defaults; provider choice is not hardcoded in business logic.
- [ ] Test IDs: TC-AI-08, TC-SEC-04a.

## 8. Input validation

- [ ] `InputValidator` enforces all lengths in `docs/API_SPEC.md`.
- [ ] Category must be one of eight exact strings.
- [ ] Status transitions follow `docs/DATA_SCHEMA.md` §5 only.
- [ ] Priority must be `LOW|MEDIUM|HIGH|CRITICAL` (D-10).
- [ ] Rating integer 1–5.
- [ ] Decline reason 10–500; progress/actions 10–1000; resolution remarks 10–2000.
- [ ] Invalid input throws `ValidationException`, caught → 400 with field name.
- [ ] Frontend checks duplicate backend checks but are not trusted.
- [ ] Own-issue edit revalidates title 5–120, description 10–2000, location 3–120 and the eight-category whitelist.
- [ ] Administrator creation validates `confirmPassword`, unique email, `department` 2–100 and `clearanceLevel` 1–5, and ignores a client-supplied role.
- [ ] Test IDs: TC-API-02, TC-STU-02, TC-STU-07a, TC-STF-04, TC-ADM-02c, TC-ADM-07.

## 9. File access protection

- [ ] All file paths built from `dataDir` + fixed constants in `FileManager`.
- [ ] User-supplied report filenames are rejected if they contain `..`, `/` or `\`.
- [ ] `GET /api/admin/reports/{fileName}` accepts only names present in the `File.list()`-based
      generated-report whitelist; empty, traversal and unlisted names are rejected.
- [ ] Generated report names use server-side timestamp pattern (D-14).
- [ ] Static file handler resolves paths inside `frontend/` only; no directory traversal.
- [ ] Files written via `.tmp` then atomic move with `REPLACE_EXISTING`.
- [ ] Backups kept under `data/backup/` and excluded from Git.
- [ ] Missing/empty files load as empty stores; corrupt lines skipped and logged.
- [ ] Download responses are UTF-8 `text/plain` attachments with `Content-Disposition`,
      `X-Content-Type-Options: nosniff` and `Cache-Control: no-store`; wrong method → 405.
- [ ] Test IDs: TC-FIO-03, TC-FIO-04, TC-SEC-06, TC-ADM-09b, TC-SEC-04.

## 10. Sensitive data protection

- [ ] No real student names, emails or matric numbers committed; sample data fictional.
- [ ] Password hashes/salts never returned by any API, including admin user list.
- [ ] Session tokens never returned except in login response.
- [ ] Error responses omit stack traces and absolute paths.
- [ ] Repository contains no `.env`, keystore or credential file other than ignored `config.txt`.
- [ ] No credential material appears in API responses, report downloads or `server.log`.
- [ ] Test ID: TC-SEC-04a.

## 11. AI privacy

- [ ] AI prompts contain only minimum needed issue text (title, description, category, location, aggregate counts).
- [ ] No password, salt, hash, session token, full user profile or email sent to AI provider.
- [ ] Duplicate detection sends issue IDs + short summaries, not student identities.
- [ ] Users see an “Advisory only” label with every AI reply.
- [ ] Administrator retains final priority/assignment decisions (D-20).
- [ ] Every AI reply appended to `data/ai_log.txt` with timestamp, user, feature and status at first generation/display; stored replies re-displayed later reference that entry (Q10).
- [ ] Fallback events also logged with `status=FALLBACK` for audit.
- [ ] Test IDs: TC-AI-01..09.

## 12. Error handling

- [ ] `ValidationException` → 400.
- [ ] `AuthorizationException` → 401 (no session) or 403 (wrong role/owner).
- [ ] `NotFoundException` → 404.
- [ ] `StorageException` → 413 (capacity) or 503 (I/O).
- [ ] `AIServiceException` → 200 with `aiAvailable:false` and fallback message.
- [ ] Unexpected `Exception` → 500 generic message; details only in `server.log`.
- [ ] No uncaught exception crashes the HTTP server; router has final catch.
- [ ] Issue edit/withdraw returns 403 for non-owner/wrong role, 400 outside `SUBMITTED`, 404 after withdrawal.
- [ ] Report download returns 401/403 without an admin session, 400/404 for a bad filename and 405 for a wrong method.
- [ ] Test IDs: TC-OOP-03, TC-AI-08, TC-API-04, TC-STU-07b/07c, TC-SEC-04.

## 13. Logging

- [ ] `data/ai_log.txt` records every displayed AI reply and fallback.
- [ ] `data/server.log` records startup, skipped corrupt lines and unexpected errors.
- [ ] Logs never contain API key, plaintext password or session token.
- [ ] Log lines use the escaped pipe format in `docs/DATA_SCHEMA.md`.
- [ ] Log files excluded from Git or contain only fictional demo data.
- [ ] Test ID: TC-AI-09.

## 14. Pre-launch security checks

The 2026-11-30 gap-closure run passed 78/78 in the isolated API harness and the browser
regression; these checks supplement, not replace, the historical results in §15.

- [ ] Run all security test IDs and attach results.
- [ ] Fresh clone with no `config.txt`: app starts; non-AI features work; AI shows fallback.
- [ ] Fresh clone with blank `apiKey`: same behaviour.
- [ ] Attempt student access to admin endpoint → 403.
- [ ] Attempt reading another student's issue → 403.
- [ ] Attempt path traversal on static/report endpoint → 404/400.
- [ ] Attempt student edit/withdraw on another student's `SUBMITTED` issue → 403; on a
      non-`SUBMITTED` issue → 400; after withdrawal → 404.
- [ ] Verify withdrawal deletes the issue and child rows with plain-array shift-left: no gaps
      in `0..count-1`, counters decremented, old tail slots null, and no `WITHDRAWN` status.
- [ ] Attempt non-admin administrator creation → 403; admin-creation role spoof → forced
      `ADMINISTRATOR`.
- [ ] Attempt report download without a token, with `..`, `/`, `\`, an empty or unlisted name,
      or the wrong method → 401/403/400/405.
- [ ] Confirm download uses UTF-8 `text/plain` attachment headers (`nosniff`, `no-store`) and no
      credential material in the response or `server.log`.
- [ ] Verify restart reload with fictional sample data.
- [ ] Verify `git status` shows no `config.txt`.
- [ ] Verify ZIP contains only intended files before submission.

Evidence: `docs/evidence/2026-11-30_full_api_output.txt` (78/78, supersedes the earlier 71/71
run), `docs/evidence/2026-11-30_gap_gui_output.txt`,
`docs/evidence/2026-11-30_downloaded_report.txt` and
`docs/evidence/2026-11-30_static_gaps_output.txt`.

## 15. Historical Phase 6 local security review — 2026-11-28

This section records a source and runtime review performed after the audit fixes. Public
deployment was cancelled and removed from the plan on 2026-11-30; the host-side items below
are retained only as historical analysis and are not active tasks.

### Verified controls (executed or source-confirmed after fixes)

| Control | Status | Evidence |
|---|---|---|
| PBKDF2WithHmacSHA256, 120,000 iterations, 16-byte salt, 32-byte hash | Confirmed in source | `src/main/java/campuscare/SecurityUtil.java:17-30`, `:64-90` |
| Constant-time password comparison | Confirmed in source | `SecurityUtil.java:85-90` |
| Random 32-hex session tokens, 30-minute inactivity expiry, no persistence | Confirmed in source | `SessionManager.java:18-34`, `:44-75` |
| Backend role and ownership guards, including AI issue ownership | Passed 54/0 and 10/0 | `docs/evidence/PHASE4_api_output.txt`, `docs/evidence/PHASE5_fix_verification_output.txt` |
| Password trimmed on both login paths | Passed 10/0 | `docs/evidence/PHASE5_fix_verification_output.txt` |
| Static path traversal and report filename whitelist | Passed in API harness | `docs/evidence/PHASE4_api_output.txt` |
| Generic errors, no stack traces/paths/keys in responses | Confirmed in source and harness | `ApiRouter.java:117-144`; `docs/evidence/PHASE4_ai_failures_output.txt` |
| Key only from ignored `config.txt`; redacted evidence | Passed 21/0 and 13/0 | `docs/evidence/P8_real_ai_output.txt`, `docs/evidence/PHASE4_ai_failures_output.txt` |
| AI advisory only; admin decisions unchanged | Passed 21/0 | `docs/evidence/P8_real_ai_output.txt` |

### Historical host-side gaps (not active plan items)

1. Java binds only to `127.0.0.1` and reads no `PORT` environment variable.
2. No HTTPS, HSTS, CSP, Referrer-Policy, Cache-Control or CORS headers in the process.
3. Bearer tokens live in `localStorage`; TLS and CSP from the host are required.
4. `.txt` data must live on persistent storage; ephemeral PaaS filesystems are unsafe.
5. `config.txt` must be injected as a protected host secret, never committed.
6. Fictional demo accounts must not be reused as production credentials.
7. The single-threaded `HttpServer` executor can be blocked by slow AI calls.
8. No public URL has been opened or tested; no deployment claim is permitted.

### Host-side controls required after architecture approval

- Terminate TLS at the platform edge and provide a public HTTPS origin.
- Inject `PORT`, the AI key, endpoint and model as protected environment/secret values.
- Mount a persistent volume for `data/` and `reports/`, with backups.
- Apply security headers at the edge until the Java process can set them.
- Restrict or remove seeded admin/staff accounts before exposing the login page.
- Verify the public URL after shutting down the local server.

These are the subject of Phase 7 (free host research) and Phase 8 (architecture proposal).
D-22 was withdrawn by the user on 2026-11-28 and the project is local-only by explicit
choice; no hosting account, repository connection, VM, volume, DNS record, certificate or
deployment action has been performed.

### Phase 9 deployment artifacts — static review

| Artifact | Security-relevant property | Status |
|---|---|---|
| `Dockerfile` | Java 17 build with strict lint; JRE-only runtime; no key baked into image | Confirmed by `docs/evidence/PHASE9_deploy_prep_output.txt` |
| `deploy/entrypoint.sh` | Generates `config.txt` with `umask 077` and `chmod 600`; uses fixed `printf` formats so secret values are not re-expanded; never echoes the key | Confirmed statically; shell execution unavailable locally |
| `deploy/docker-compose.yml` | Only Caddy publishes 80/443; Java port is internal; `data/` and `reports/` are bind-mounted from the attached block volume | Confirmed statically |
| `deploy/Caddyfile` | HSTS, `nosniff`, Referrer-Policy, X-Frame-Options, Permissions-Policy; `-Server`; automatic Let's Encrypt | Confirmed statically; CSP deliberately deferred until inline content is reviewed |
| `deploy/vm-setup.sh` | Hidden key prompt, `0600` env file, no secret arguments or output; `deploy/deploy.env` gitignored | Static review; not executed |
| `tools/verify-public.ps1` | Env-only admin credentials, no secret arguments, key-pattern leak scan | PowerShell syntax parsed with zero errors; not executed against a public host |
| `.dockerignore` | Excludes `config.txt`, data, reports, build output and evidence from the image | Confirmed by harness |
| `AppConfig` / `Main` | Key still read only from `config.txt`; `bindHost` defaults to `127.0.0.1` (D-08); `0.0.0.0` is deployment-only opt-in | Executed 14/0 including host-IP reachability |

Remaining host-side obligations before a public release are unchanged from §15: inject
protected secrets, mount persistent storage, restrict demo accounts, install the edge
headers, and verify a real HTTPS URL after shutting down local servers. None has been
performed.
