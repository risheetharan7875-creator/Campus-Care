# API_SPEC.md — CampusCare HTTP API

## 1. API overview

The Java backend exposes a JSON HTTP API under `/api` and serves static frontend files under `/`. The browser uses JavaScript `fetch`. Every request with a body must contain flat JSON (no nested objects or arrays in requests). All business logic, validation and authorization are performed in Java.

## 2. Base URL

| Environment | Base URL |
|---|---|
| Local development/evaluation | `http://localhost:8080` |

Port configurable via `serverPort` in `config.txt` (D-08). API base path: `http://localhost:8080/api`.

## 3. Request and response conventions

- Request headers: `Content-Type: application/json; charset=utf-8` for POST/PUT bodies; `Authorization: Bearer <token>` for protected routes. `Accept: text/plain` is accepted by the report-download route.
- JSON response header: `Content-Type: application/json; charset=utf-8`. The authenticated report download is the one text response: UTF-8 `text/plain` with `Content-Disposition: attachment`, `X-Content-Type-Options: nosniff` and `Cache-Control: no-store`.
- All times are strings `yyyy-MM-dd HH:mm:ss` in server local time.
- JSON is built/parsed with `JsonUtil` using `StringBuilder`, `indexOf` and `substring`; no external JSON library.
- Flat numeric and boolean values (`rating`, `active`, `maxConcurrent`) are accepted with or without quotes; `JsonUtil` reads unquoted scalars as text. Nested objects and arrays are rejected.
- Malformed percent escapes in query strings are rejected with HTTP 400 before or during routing; no stack trace or provider detail is returned.
- Success shape: resource object, array, or `{ "ok": true, ... }`.
- Error shape:

```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Title must be 5 to 120 characters.",
    "field": "title"
  }
}
```

- AI success shape:

```json
{
  "aiAvailable": true,
  "reply": "Electrical",
  "advisory": true,
  "analysisId": "AI0003"
}
```

- AI fallback shape (HTTP 200 so the UI continues):

```json
{
  "aiAvailable": false,
  "reply": "",
  "advisory": true,
  "fallbackMessage": "AI assistance is temporarily unavailable. You can continue without it.",
  "analysisId": ""
}
```

## 4. Authentication mechanism

1. Client calls `POST /api/auth/login` with `email` and `password`.
2. Backend verifies PBKDF2 hash and active status; creates a `Session` in `Session[]`.
3. Response contains `token`, `userId`, `role`, `name`, and `dashboardRoute` (from polymorphic `User.getDashboardRoute()`).
4. Client stores token in memory/`localStorage` and sends it in `Authorization` header.
5. `SessionManager` expires tokens after 30 minutes inactivity (D-09). Restart invalidates all sessions (D-13).

Example login response:

```json
{
  "token": "8f14e45fea0a4b6c9f2a1d3b0c7a9e11",
  "userId": "STU0001",
  "role": "STUDENT",
  "name": "Ahmad Student",
  "dashboardRoute": "/student-dashboard.html"
}
```

## 5. Endpoint list

Legend: **S** = Student, **M** = Maintenance Staff, **A** = Administrator, **P** = public, **Any** = any authenticated role.

| Method | Endpoint | Allowed roles | Purpose | Test |
|---|---|---|---|---|
| GET | `/api/health` | P | Liveness check | TC-API-01 |
| POST | `/api/auth/register` | P | Student self-registration | TC-AUTH-01, TC-AUTH-01b |
| POST | `/api/auth/login` | P | Authenticate | TC-AUTH-02, TC-AUTH-02b |
| POST | `/api/auth/logout` | Any | Expire current session | TC-AUTH-03 |
| GET | `/api/auth/me` | Any | Current user details | TC-SEC-01 |
| GET | `/api/profile` | Any | Own profile | TC-STU-01 |
| PUT | `/api/profile` | Any | Update own editable fields | TC-STU-01 |
| POST | `/api/issues` | S | Submit complaint | TC-STU-02, TC-STU-02b, TC-STU-02c |
| GET | `/api/issues/mine` | S | Own complaints | TC-STU-03 |
| GET | `/api/issues/{id}` | S/A/M with ownership | Issue detail | TC-STU-03, TC-STF-02 |
| GET | `/api/issues/{id}/history` | S (owner)/A/M (assigned) | Status/action trail | TC-STU-05 |
| GET | `/api/issues/{id}/ai` | S (owner)/A/M (assigned) | AI analyses for issue | TC-AI-05 |
| POST | `/api/issues/{id}/feedback` | S (owner) | Feedback after resolution | TC-STU-06 |
| PUT | `/api/issues/{id}` | S (owner, `SUBMITTED` only) | Edit own report | TC-STU-07a/07b |
| DELETE | `/api/issues/{id}` | S (owner, `SUBMITTED` only) | Withdraw own report | TC-STU-07b/07c, TC-ARR-04 |
| GET | `/api/staff/issues` | M | Assigned issues | TC-STF-01 |
| GET | `/api/staff/issues/{id}` | M (assigned) | Assigned issue detail | TC-STF-02 |
| POST | `/api/staff/issues/{id}/accept` | M (assigned) | Accept assignment | TC-STF-03 |
| POST | `/api/staff/issues/{id}/decline` | M (assigned) | Decline with reason | TC-STF-04 |
| PUT | `/api/staff/issues/{id}/progress` | M (assigned) | Update progress note | TC-STF-05 |
| POST | `/api/staff/issues/{id}/actions` | M (assigned) | Append maintenance action | TC-STF-06 |
| POST | `/api/staff/issues/{id}/resolve` | M (assigned) | Submit resolution remarks | TC-STF-07 |
| GET | `/api/staff/work-history` | M | Completed work | TC-STF-08 |
| GET | `/api/admin/users` | A | List users (no hashes) | TC-ADM-01 |
| POST | `/api/admin/users` | A | Create maintenance staff | TC-ADM-02 |
| POST | `/api/admin/administrators` | A | Create another administrator | TC-ADM-02c |
| PUT | `/api/admin/users/{id}/status` | A | Activate/deactivate | TC-ADM-01 |
| GET | `/api/admin/issues` | A | All issues + filters | TC-ADM-03/04 |
| GET | `/api/admin/issues/{id}` | A | Any issue detail | TC-ADM-03 |
| PUT | `/api/admin/issues/{id}/priority` | A | Set final priority | TC-ADM-05 |
| POST | `/api/admin/issues/{id}/assign` | A | Assign or reassign active staff | TC-ADM-06 |
| PUT | `/api/admin/issues/{id}/status` | A | Validated transition | TC-ADM-07 |
| GET | `/api/admin/analytics` | A | Counts/statistics | TC-ADM-08 |
| POST | `/api/admin/reports` | A | Generate `.txt` report | TC-ADM-09 |
| GET | `/api/admin/reports` | A | List saved report files | TC-ADM-09 |
| GET | `/api/admin/reports/{fileName}` | A | Download one saved report as UTF-8 text | TC-ADM-09b, TC-SEC-04 |
| GET | `/api/admin/ai/history` | A | All AI analyses | TC-AI-07 |
| GET | `/api/admin/feedback` | A | All student feedback | TC-ADM-10 |
| POST | `/api/ai/category` | S/A | Suggest category | TC-AI-01 |
| POST | `/api/ai/priority` | A | Suggest priority | TC-AI-02 |
| POST | `/api/ai/summary` | S/M/A | Summarise complaint | TC-AI-03 |
| POST | `/api/ai/duplicates` | A | Possible duplicates | TC-AI-04 |
| POST | `/api/ai/insights` | A | Maintenance insights | TC-AI-07 |
| POST | `/api/ai/campus-summary` | A | Campus issue summary | TC-AI-07 |

### P3 profile notes

- `GET /api/profile` returns `userId`, `fullName`, `email`, `role`, `dashboardRoute`, `description` and `permissions`; a student profile also includes immutable `matricNumber` and editable `residentialCollege`.
- `PUT /api/profile` accepts `fullName` and, for students, `residentialCollege`. Email, matric number and role are never changed by this endpoint.

### P4 lifecycle notes

- `POST /api/issues`, `POST /api/admin/issues/{id}/assign`, staff `accept`, `decline`, `actions` and `resolve`, and `POST /api/issues/{id}/feedback` return 201 on success.
- `PUT` progress/priority/status endpoints return 200 on success.
- `GET /api/issues/mine` accepts `keyword`, `category` and `status` query filters. `GET /api/admin/issues` also accepts `priority`. Unknown filter values return 400 with the filter name in `field`; an empty result is `[]` with HTTP 200.
- `POST /api/admin/users` ignores any client-supplied `role` and always creates a `MAINTENANCE_STAFF` account.
- `PUT /api/admin/users/{id}/status` rejects self-deactivation and deactivation of the last active administrator with 400.
- Assigning a staff member who is inactive or at their concurrent limit returns 400; assigning an issue that already has an active assignment returns 409.

### Gap-closure mutation notes (2026-11-30)

- `PUT /api/issues/{id}` and `DELETE /api/issues/{id}` accept a bearer token from the reporting student only. A non-owner or another role receives 403; a missing issue receives 404.
- Both issue mutations require `status == SUBMITTED`. Once any lifecycle transition moves the issue away from `SUBMITTED`, edit and withdrawal return 400. No status value changes during an edit.
- Edit validates and saves `title`, `description`, `category` and `location`, updates `updatedAt`, and appends an `EDIT` row to `history.txt`.
- Withdrawal deletes the issue and its related history, feedback and AI-analysis rows with shift-left loops; the router also removes any stale assignment records. Withdrawal is deletion, not a new `WITHDRAWN` status.
- `POST /api/admin/administrators` is administrator-only and ignores any client-supplied `role`; the created user is always `ADMINISTRATOR`.
- `GET /api/admin/reports/{fileName}` is administrator-only and reads only a name from the generated report list. Path separators, `..`, empty names and unlisted names are rejected.

## 6. Request body examples

### 6.1 Register

```json
{
  "fullName": "Ahmad Student",
  "email": "ahmad@student.edu.my",
  "password": "Campus123",
  "confirmPassword": "Campus123",
  "matricNumber": "A23A0001",
  "residentialCollege": "Rumah Universiti"
}
```

### 6.2 Submit issue

```json
{
  "title": "Lamp out in Block A corridor",
  "description": "The corridor lights on level 2 have been out for three days.",
  "category": "Electrical",
  "location": "Block A, Level 2"
}
```

### 6.3 Assign

```json
{ "staffId": "STF0001" }
```

### 6.4 Decline

```json
{ "reason": "Currently assigned to two urgent plumbing jobs." }
```

### 6.5 Resolve

```json
{ "remarks": "Replaced the faulty starter and tested the lights." }
```

### 6.6 AI category

```json
{
  "title": "Lamp out in Block A corridor",
  "description": "The corridor lights on level 2 have been out for three days."
}
```

### 6.7 AI duplicates

```json
{
  "issueId": "ISS0007",
  "summaries": "ISS0003|Lamp out Block A level 2|Electrical; ISS0005|Dark corridor Block A|Electrical"
}
```

`summaries` is a plain string built by the frontend from up to 20 issue summaries; no nested JSON arrays are used.

### 6.8 Edit own report

```json
{
  "title": "Edited library door report",
  "description": "The library entry door was inspected and still needs adjustment.",
  "category": "Facilities",
  "location": "Library main entrance"
}
```

`PUT /api/issues/{id}` applies only these four reporter-owned fields. The backend keeps the
original status, priority, reporter and timestamps except for `updatedAt`.

### 6.9 Create administrator

```json
{
  "fullName": "GUI Created Admin",
  "email": "gui.admin@campus.edu.my",
  "password": "Campus123",
  "confirmPassword": "Campus123",
  "department": "Facilities",
  "clearanceLevel": 3
}
```

Any `role` field in the body is ignored; `ADMINISTRATOR` is assigned by the Java backend.

## 7. Response examples

### 7.1 Submit issue (201)

```json
{
  "issueId": "ISS0001",
  "status": "SUBMITTED",
  "priority": "MEDIUM",
  "createdAt": "2026-11-27 10:15:00",
  "message": "Issue submitted successfully."
}
```

### 7.2 Issue detail (200)

```json
{
  "issueId": "ISS0001",
  "reporterId": "STU0001",
  "title": "Lamp out in Block A corridor",
  "description": "The corridor lights on level 2 have been out for three days.",
  "category": "Electrical",
  "location": "Block A, Level 2",
  "createdAt": "2026-11-27 10:15:00",
  "updatedAt": "2026-11-27 10:15:00",
  "priority": "HIGH",
  "status": "ASSIGNED",
  "assignedStaffId": "STF0001",
  "resolutionRemarks": ""
}
```

### 7.3 Analytics (200)

```json
{
  "totalIssues": 12,
  "byStatus": "SUBMITTED:3;UNDER_REVIEW:2;ASSIGNED:2;IN_PROGRESS:2;RESOLVED:2;CLOSED:1;REJECTED:0",
  "byCategory": "Electrical:4;Plumbing:2;Facilities:2;Cleanliness:1;Infrastructure:1;Internet:1;Air Conditioning:1;Other:0",
  "byPriority": "LOW:2;MEDIUM:6;HIGH:3;CRITICAL:1"
}
```

Counts are returned as delimited strings to keep JSON flat and parsing simple.

### 7.4 Report generated (201)

```json
{
  "fileName": "issues_20261127_101500.txt",
  "path": "reports/issues_20261127_101500.txt",
  "message": "Report saved."
}
```

`reportType` must be exactly `issues`, `analytics` or `ai-summary`. Names follow
`<type>_yyyyMMdd_HHmmss.txt`; if the same second is already used, the generator
moves to the next free second instead of overwriting. An `ai-summary` report
reuses the `CAMPUS_SUMMARY` advisory feature, consumes one AI request from the
session quota and labels its narrative as information only. If the provider
fails, the report is still saved with a safe fallback narrative and one
`FALLBACK` line in `ai_log.txt`.

### 7.5 Report list (200)

```json
["analytics_20261127_101500.txt", "issues_20261127_101500.txt"]
```

The list is produced from `File.list()` in `reports/`, filtered to `.txt` files
and sorted by name. No user-supplied path is accepted. The same whitelist is used by
`GET /api/admin/reports/{fileName}` so an administrator can download a listed report
without exposing arbitrary files.

### 7.6 Feedback review (200)

```json
[
  {
    "feedbackId": "FBK0001",
    "issueId": "ISS0001",
    "studentId": "STU0001",
    "rating": 5,
    "comment": "Lights work again.",
    "submittedAt": "2026-11-27 10:15:00"
  }
]
```

### 7.7 Owner edit (200)

```json
{
  "issue": {
    "issueId": "ISS0001",
    "reporterId": "STU0001",
    "title": "Edited library door report",
    "description": "The library entry door was inspected and still needs adjustment.",
    "category": "Facilities",
    "location": "Library main entrance",
    "status": "SUBMITTED",
    "updatedAt": "2026-11-30 13:23:16"
  },
  "message": "Report updated."
}
```

The `issue` object contains the full documented issue fields; only the changed fields are
shown above for brevity. An `EDIT` history row is written in the same successful mutation.

### 7.8 Withdraw report (200)

```json
{
  "ok": true,
  "issueId": "ISS0001",
  "message": "Report withdrawn."
}
```

The issue and its child records are removed; the ID may be reused and no `WITHDRAWN` status
exists.

### 7.9 Create administrator (201)

```json
{
  "ok": true,
  "userId": "ADM0002",
  "role": "ADMINISTRATOR",
  "dashboardRoute": "/admin-dashboard.html",
  "message": "Administrator account created."
}
```

### 7.10 Download report (200, text)

Response headers:

```text
Content-Type: text/plain; charset=utf-8
Content-Disposition: attachment; filename="issues_20261127_101500.txt"
X-Content-Type-Options: nosniff
Cache-Control: no-store
```

The body is the exact UTF-8 report text from `reports/`, not JSON. The browser helper
`getText()` preserves it as a downloadable attachment.

## 8. Error codes and HTTP status mapping

| HTTP | Error code | Meaning | Example trigger |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | Invalid input or rule violation | Empty title, bad category, illegal transition |
| 401 | `AUTH_REQUIRED` | Missing/expired token | No bearer header |
| 403 | `FORBIDDEN` | Wrong role or owner | Student calling admin endpoint |
| 404 | `NOT_FOUND` | Entity missing | Unknown issue ID |
| 405 | `METHOD_NOT_ALLOWED` | Wrong HTTP method | GET on assign endpoint |
| 409 | `CONFLICT` | Duplicate or duplicate state | Duplicate email, second feedback |
| 413 | `CAPACITY_FULL` | Array at capacity | `issueCount == ISSUE_CAPACITY` |
| 429 | `RATE_LIMITED` | AI request cap exceeded | 11th AI call in window |
| 500 | `INTERNAL_ERROR` | Unexpected failure | Uncaught exception (generic message) |
| 503 | `STORAGE_ERROR` | File I/O failure | Write failed after retries |

AI unavailability is **not** an HTTP error; see §11.

## 9. Validation rules

| Field / parameter | Rule |
|---|---|
| `fullName` | 3–100 chars, letters/spaces/hyphens/apostrophes |
| `email` | 5–120 chars, contains `@`, valid university-style hint; unique |
| `password` | 8–100 chars, at least one letter and one digit |
| `confirmPassword` | Must equal `password` for registration and administrator creation |
| `department` | 2–100 chars when creating an administrator |
| `clearanceLevel` | Integer 1–5 when creating an administrator |
| `matricNumber` | 4–20 chars, alphanumeric, unique |
| `residentialCollege` | Non-empty, in configured list or free text ≤100 |
| `title` | 5–120 chars |
| `description` | 10–2000 chars |
| `location` | 3–120 chars |
| `category` | Exact one of eight values in §10 |
| `priority` | `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` (D-10) |
| `status` | Exact one of seven values in §10 |
| `reason` (decline) | 10–500 chars |
| `progressNote` / `action` | 10–1000 chars |
| `remarks` (resolution) | 10–2000 chars |
| `rating` | Integer 1–5 |
| `feedbackComment` | 0–1000 chars |
| `staffId` | Must exist, role `MAINTENANCE_STAFF`, active |
| Assignment precondition | Issue status `UNDER_REVIEW` for first assignment or `IN_PROGRESS` for reassignment; otherwise 400 |
| Owner issue mutation precondition | Bearer user is the reporter and issue status is `SUBMITTED`; otherwise 403/400 |
| `reportType` | `issues`, `analytics`, or `ai-summary` |
| Report `fileName` | Must be a listed `.txt` name from `reports/`; empty names, `..`, `/` and `\` are rejected |
| `issueId` / `userId` | Pattern `ISS####`, `STU####`, `STF####`, `ADM####` |

All strings trimmed before validation. Rejected input throws `ValidationException` → 400 with `field` name.

## 10. Fixed value sets

Categories: `Electrical`, `Plumbing`, `Facilities`, `Cleanliness`, `Infrastructure`, `Internet`, `Air Conditioning`, `Other`.

Statuses: `SUBMITTED`, `UNDER_REVIEW`, `ASSIGNED`, `IN_PROGRESS`, `RESOLVED`, `CLOSED`, `REJECTED`. There is no `WITHDRAWN` status: student withdrawal deletes the record, and editing never changes status.

Priorities: `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`.

Roles: `STUDENT`, `MAINTENANCE_STAFF`, `ADMINISTRATOR`.

Permitted status transitions (full table in `docs/DATA_SCHEMA.md` §5):

```
SUBMITTED   -> UNDER_REVIEW | REJECTED
UNDER_REVIEW -> ASSIGNED | REJECTED
ASSIGNED    -> IN_PROGRESS | UNDER_REVIEW
IN_PROGRESS -> RESOLVED | ASSIGNED
RESOLVED    -> CLOSED | IN_PROGRESS
CLOSED      -> (none)
REJECTED    -> (none)
```

## 11. AI endpoint behaviour

- All AI endpoints call `AIHelper.ask(String prompt)` once per request. No other class opens an AI HTTP connection.
- Prompt is built from the minimum fields shown in §6.6/§6.7 and never contains credentials or personal profile data.
- `AIHelper` reads `apiKey`, `aiEndpoint`, `aiModel` from `config.txt` via `AppConfig`; D-06 selects the Gemini free-tier OpenAI-compatible endpoint and `gemini-3.5-flash-lite` as the documented non-secret defaults.
- Request JSON is built with `String` methods; response text extracted by trying `"text"`, `"content"`, `"output"`, `"choices"`, then raw body.
- On success: store `AIAnalysis`, append to `data/ai_log.txt`, return `aiAvailable:true` with the reply and `analysisId`.
- On `AIServiceException` (missing key, network failure, non-2xx, empty reply): append a `FALLBACK` log line, return HTTP 200 `aiAvailable:false` with `reply:""`, `analysisId:""` and the clear message. No analysis row is stored on fallback. Other endpoints continue to work.
- All six generation endpoints require `POST`; an issue-linked analysis is stored when the request includes `issueId`, and is then visible through `GET /api/issues/{id}/ai`.
- AI output is advisory; clients must display “Advisory only” and never auto-apply priority/status from AI.
- Tests: TC-AI-01..10.

## 12. Rate limiting and request limits

| Scope | Limit | Enforcement |
|---|---|---|
| AI endpoints | 10 requests per 10-minute window per session | `Session.aiRequestCount`, `aiWindowStart` in `Session[]` |
| Login | No hard limit in MVP; token expiry applies | Documented limitation |
| All other API | No hard limit in MVP; bounded arrays apply | `StorageException` on capacity |
| Prompt size | ≤ 4000 characters after building | `ValidationException` → 400 |

Exceeding the AI limit returns `429 RATE_LIMITED`. These limit values are accepted under D-09 and are enforced by `SessionManager.consumeAiRequest` before any provider call.

## 13. Static frontend routes

The Java process serves the complete P7 GUI and the JSON API from one port. No build
step, framework or CDN is required.

| Path | File |
|---|---|
| `/` | `frontend/index.html` |
| `/login.html` | `frontend/login.html` |
| `/register.html` | `frontend/register.html` |
| `/student-dashboard.html` | `frontend/student-dashboard.html` |
| `/student-issues.html` | `frontend/student-issues.html` |
| `/submit-issue.html` | `frontend/submit-issue.html` |
| `/student-issue-detail.html` | `frontend/student-issue-detail.html` |
| `/profile.html` | `frontend/profile.html` |
| `/feedback.html` | `frontend/feedback.html` |
| `/staff-dashboard.html` | `frontend/staff-dashboard.html` |
| `/staff-issues.html` | `frontend/staff-issues.html` |
| `/staff-task.html` | `frontend/staff-task.html` |
| `/staff-history.html` | `frontend/staff-history.html` |
| `/admin-dashboard.html` | `frontend/admin-dashboard.html` |
| `/admin-issues.html` | `frontend/admin-issues.html` |
| `/admin-users.html` | `frontend/admin-users.html` |
| `/admin-staff.html` | `frontend/admin-staff.html` |
| `/admin-feedback.html` | `frontend/admin-feedback.html` |
| `/admin-reports.html` | `frontend/admin-reports.html` |
| `/admin-ai.html` | `frontend/admin-ai.html` |
| `/ai-results.html` | `frontend/ai-results.html` |
| `/css/styles.css` | `frontend/css/styles.css` |
| `/js/api.js` | `frontend/js/api.js` |
| `/js/app.js` | `frontend/js/app.js` |
| `/js/auth.js` | `frontend/js/auth.js` |
| `/js/student.js` | `frontend/js/student.js` |
| `/js/staff.js` | `frontend/js/staff.js` |
| `/js/admin.js` | `frontend/js/admin.js` |
| `/js/ai.js` | `frontend/js/ai.js` |
| Unknown path | 404 plain text or `frontend/404.html` |

Static handler must reject paths containing `..`, `/..`, or absolute path markers.
Sign-in now redirects to the `dashboardRoute` returned by the Java login response
(`/student-dashboard.html`, `/staff-dashboard.html` or `/admin-dashboard.html`).
`frontend/js/app.js` applies the client-side route guard for presentation only; the
backend repeats every authorization and ownership check. The staff Active/Completed
filter in `frontend/js/staff.js` is a client-side view filter over backend data and does
not change stored status or permissions. P7 itself added no API endpoint; the later
2026-11-30 gap-closure work added `PUT`/`DELETE /api/issues/{id}`,
`POST /api/admin/administrators` and `GET /api/admin/reports/{fileName}`. The browser
helper `api.js` supplies `deleteJson()` for owner withdrawal and `getText()` for the UTF-8
text attachment download.

### P3 read-only ownership slice

These read endpoints were implemented in P3 so the ownership guard could be exercised
before the role dashboards were built; the mutation endpoints followed in P4:

| Method | Endpoint | Rule | Error |
|---|---|---|---|
| GET | `/api/issues/mine` | Student only; own reporter ID | 403 `FORBIDDEN` for staff/admin |
| GET | `/api/issues/{id}` | Student owner, assigned staff, or admin | 403 `FORBIDDEN`, 404 `NOT_FOUND` |
| GET | `/api/issues/{id}/history` | Same ownership rule | 403 `FORBIDDEN`, 404 `NOT_FOUND` |
| PUT | `/api/issues/{id}` | Student reporter only; status `SUBMITTED` | 403 non-owner/wrong role, 400 after review |
| DELETE | `/api/issues/{id}` | Student reporter only; status `SUBMITTED` | 403 non-owner/wrong role, 400 after review |
| GET | `/api/admin/reports/{fileName}` | Administrator session; listed file name only | 401 no token, 403 wrong role, 400/404 unsafe or missing name |

The browser helper `frontend/js/api.js` converts the documented error envelope into an
`ApiError` carrying `status`, `code`, `message` and `field`; any 401 clears the token and
redirects to `/login.html` unless the caller is the sign-in form itself.
