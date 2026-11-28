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
- [ ] No password appears in logs, API responses, error messages or AI prompts.
- [ ] Test ID: TC-SEC-05.

## 3. Authorization

- [ ] Every `/api/**` handler except register/login resolves a session first.
- [ ] Role check performed in `ApiRouter` before manager calls.
- [ ] Student can read only issues where `reporterId == session.userId`.
- [ ] Staff can act only on assignments where `staffId == session.userId`.
- [ ] Admin-only endpoints reject students/staff with `403`.
- [ ] Admin cannot deactivate self or the last active administrator.
- [ ] Hiding a button in HTML is never the only control.
- [ ] Test IDs: TC-SEC-01, TC-SEC-02, TC-SEC-03, TC-ADM-01.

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
- [ ] Test ID: TC-SEC-04.

## 7. API key protection

- [ ] `AppConfig` reads `apiKey` from `config.txt` only; no source-code literal.
- [ ] Blank/missing/whitespace key causes `AIServiceException` on AI requests.
- [ ] API key sent only as HTTP header to the configured AI endpoint over HTTPS.
- [ ] Key never written to `ai_log.txt`, `server.log`, API responses or GUI.
- [ ] D-06 Gemini endpoint/model are configurable defaults; provider choice is not hardcoded in business logic.
- [ ] Test IDs: TC-AI-08, TC-SEC-04.

## 8. Input validation

- [ ] `InputValidator` enforces all lengths in `docs/API_SPEC.md`.
- [ ] Category must be one of eight exact strings.
- [ ] Status transitions follow `docs/DATA_SCHEMA.md` §5 only.
- [ ] Priority must be `LOW|MEDIUM|HIGH|CRITICAL` (D-10).
- [ ] Rating integer 1–5.
- [ ] Decline reason 10–500; progress/actions 10–1000; resolution remarks 10–2000.
- [ ] Invalid input throws `ValidationException`, caught → 400 with field name.
- [ ] Frontend checks duplicate backend checks but are not trusted.
- [ ] Test IDs: TC-API-02, TC-STU-02, TC-STF-04, TC-ADM-07.

## 9. File access protection

- [ ] All file paths built from `dataDir` + fixed constants in `FileManager`.
- [ ] User-supplied report filenames are rejected if they contain `..`, `/` or `\`.
- [ ] Generated report names use server-side timestamp pattern (D-14).
- [ ] Static file handler resolves paths inside `frontend/` only; no directory traversal.
- [ ] Files written via `.tmp` then atomic move with `REPLACE_EXISTING`.
- [ ] Backups kept under `data/backup/` and excluded from Git.
- [ ] Missing/empty files load as empty stores; corrupt lines skipped and logged.
- [ ] Test IDs: TC-FIO-03, TC-FIO-04, TC-SEC-06.

## 10. Sensitive data protection

- [ ] No real student names, emails or matric numbers committed; sample data fictional.
- [ ] Password hashes/salts never returned by any API, including admin user list.
- [ ] Session tokens never returned except in login response.
- [ ] Error responses omit stack traces and absolute paths.
- [ ] Repository contains no `.env`, keystore or credential file other than ignored `config.txt`.
- [ ] Test ID: TC-SEC-04.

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
- [ ] Test IDs: TC-OOP-03, TC-AI-08, TC-API-04.

## 13. Logging

- [ ] `data/ai_log.txt` records every displayed AI reply and fallback.
- [ ] `data/server.log` records startup, skipped corrupt lines and unexpected errors.
- [ ] Logs never contain API key, plaintext password or session token.
- [ ] Log lines use the escaped pipe format in `docs/DATA_SCHEMA.md`.
- [ ] Log files excluded from Git or contain only fictional demo data.
- [ ] Test ID: TC-AI-09.

## 14. Pre-launch security checks

- [ ] Run all security test IDs and attach results.
- [ ] Fresh clone with no `config.txt`: app starts; non-AI features work; AI shows fallback.
- [ ] Fresh clone with blank `apiKey`: same behaviour.
- [ ] Attempt student access to admin endpoint → 403.
- [ ] Attempt reading another student's issue → 403.
- [ ] Attempt path traversal on static/report endpoint → 404/400.
- [ ] Verify restart reload with fictional sample data.
- [ ] Verify `git status` shows no `config.txt`.
- [ ] Verify ZIP contains only intended files before submission.
