# DATA_SCHEMA.md — CampusCare data model, arrays and text files

This document defines every model field, object relationship, plain Java array, counter, text-file format and persistence rule. There is deliberately **no SQL database**. All persistent data is UTF-8 `.txt`.

## 1. Java model classes and fields

### 1.1 `User` (abstract)

| Field | Type | Description |
|---|---|---|
| `userId` | `String` | `STU####`, `STF####` or `ADM####` |
| `fullName` | `String` | Display name |
| `email` | `String` | Unique login email |
| `passwordHash` | `String` | PBKDF2 hex hash (D-11) |
| `salt` | `String` | 16-byte random salt as hex |
| `role` | `String` | `STUDENT`, `MAINTENANCE_STAFF`, `ADMINISTRATOR` |
| `active` | `boolean` | Whether login is allowed |

Abstract behaviour: `getDashboardRoute()`, `getPermissions()`, `describeRole()`.

### 1.2 Subclasses

| Class | Extra fields | Overrides |
|---|---|---|
| `Student` | `matricNumber: String`, `residentialCollege: String` | All three abstract methods |
| `MaintenanceStaff` | `specialty: String`, `maxConcurrent: int` | All three abstract methods |
| `Administrator` | `department: String`, `clearanceLevel: int` | All three abstract methods |

### 1.3 `CampusIssue`

| Field | Type | Description |
|---|---|---|
| `issueId` | `String` | `ISS####` |
| `reporterId` | `String` | `STU####` |
| `title` | `String` | 5–120 chars |
| `description` | `String` | 10–2000 chars |
| `category` | `String` | One of eight categories (§2) |
| `location` | `String` | Campus location |
| `createdAt` | `String` | `yyyy-MM-dd HH:mm:ss` |
| `priority` | `String` | `LOW/MEDIUM/HIGH/CRITICAL` |
| `status` | `String` | One of seven statuses (§3) |
| `assignedStaffId` | `String` | Empty until assigned |
| `resolutionRemarks` | `String` | Empty until resolved |
| `updatedAt` | `String` | Last change timestamp |

### 1.4 `MaintenanceRecord`

| Field | Type | Description |
|---|---|---|
| `recordId` | `String` | `REC####` |
| `issueId` | `String` | Linked issue |
| `staffId` | `String` | Assigned staff |
| `assignedAt` | `String` | Assignment timestamp |
| `accepted` | `boolean` | Staff accepted |
| `declineReason` | `String` | Required if declined |
| `progressNote` | `String` | Latest progress |
| `actions` | `String` | Maintenance actions, `\n` separated when escaped |
| `resolutionRemarks` | `String` | Final remarks |
| `completedAt` | `String` | Empty until completed |
| `state` | `String` | `PENDING`, `ACCEPTED`, `DECLINED`, `UNASSIGNED`, `REASSIGNED`, `COMPLETED` |

State changes: staff decline sets `DECLINED`; admin unassign (`ASSIGNED` → `UNDER_REVIEW`) sets `UNASSIGNED`; admin reassign (`IN_PROGRESS` → `ASSIGNED`) sets the old record to `REASSIGNED` before creating a new `PENDING` record; resolution sets `COMPLETED`.

### 1.5 `Feedback`

| Field | Type | Description |
|---|---|---|
| `feedbackId` | `String` | `FBK####` |
| `issueId` | `String` | Linked issue |
| `studentId` | `String` | Reporter |
| `rating` | `int` | 1–5 |
| `comment` | `String` | 0–1000 chars |
| `submittedAt` | `String` | Timestamp |

### 1.6 `IssueHistory`

| Field | Type | Description |
|---|---|---|
| `historyId` | `String` | `HIS####` |
| `issueId` | `String` | Linked issue |
| `actorId` | `String` | User who caused event |
| `action` | `String` | e.g. `SUBMIT`, `ASSIGN`, `ACCEPT`, `STATUS` |
| `fromStatus` | `String` | Empty for creation |
| `toStatus` | `String` | New status |
| `note` | `String` | Short description |
| `timestamp` | `String` | Event time |

### 1.7 `AIAnalysis`

| Field | Type | Description |
|---|---|---|
| `analysisId` | `String` | `AI####` |
| `issueId` | `String` | Empty for campus-wide insights |
| `requestedBy` | `String` | User ID |
| `feature` | `String` | CATEGORY, PRIORITY, SUMMARY, DUPLICATES, INSIGHTS, CAMPUS_SUMMARY |
| `prompt` | `String` | Escaped prompt text |
| `reply` | `String` | Escaped AI reply |
| `createdAt` | `String` | Timestamp |
| `aiAvailable` | `boolean` | False for logged fallback analysis record |

### 1.8 `Session` (runtime only)

| Field | Type | Description |
|---|---|---|
| `token` | `String` | 32-character random hex from `SecureRandom` |
| `userId` | `String` | Authenticated user |
| `role` | `String` | Cached role for fast checks |
| `createdAt` | `String` | Issue time |
| `lastAccessAt` | `String` | Last valid request |
| `aiRequestCount` | `int` | Calls in current AI window |
| `aiWindowStart` | `String` | Window start time |

Sessions are not written to disk (D-13).

## 2. Fixed categories

`Electrical`, `Plumbing`, `Facilities`, `Cleanliness`, `Infrastructure`, `Internet`, `Air Conditioning`, `Other`.

## 3. Fixed statuses

`SUBMITTED`, `UNDER_REVIEW`, `ASSIGNED`, `IN_PROGRESS`, `RESOLVED`, `CLOSED`, `REJECTED`.

There is deliberately no `WITHDRAWN` status. Student withdrawal deletes the report and its
child records; it does not introduce a new value into this fixed set.

## 4. Fixed priorities

`LOW`, `MEDIUM`, `HIGH`, `CRITICAL` (D-10). New issues default to `MEDIUM`.

## 5. Status transition rules

| From | Allowed to | Actor / trigger |
|---|---|---|
| `SUBMITTED` | `UNDER_REVIEW`, `REJECTED` | Admin review |
| `UNDER_REVIEW` | `ASSIGNED`, `REJECTED` | Admin assign/reject |
| `ASSIGNED` | `IN_PROGRESS`, `UNDER_REVIEW` | Staff accept / admin unassign |
| `IN_PROGRESS` | `RESOLVED`, `ASSIGNED` | Staff resolve / admin reassign |
| `RESOLVED` | `CLOSED`, `IN_PROGRESS` | Admin close / reopen |
| `CLOSED` | none | Terminal |
| `REJECTED` | none | Terminal |

Any other transition throws `ValidationException` → HTTP 400 and is recorded as an invalid-attempt test (TC-ADM-07).

Student edit changes `title`, `description`, `category`, `location` and `updatedAt` while the
status remains `SUBMITTED`; it is not a transition. Withdrawal is allowed only from
`SUBMITTED` and deletes the record rather than moving it to another status, so it is also not
a transition in this table.

## 6. Object relationships

```
User (abstract)
  ├── Student  ──reporterId──> CampusIssue
  ├── MaintenanceStaff ──staffId──> MaintenanceRecord
  └── Administrator ──actorId──> IssueHistory

CampusIssue ──issueId──> IssueHistory (many)
CampusIssue ──issueId──> MaintenanceRecord (0..many over time)
CampusIssue ──issueId──> Feedback (0..1)
CampusIssue ──issueId──> AIAnalysis (0..many)
```

Relationships are string IDs, not object references. Loading never needs nested parsing.
When a `SUBMITTED` report is withdrawn, all child rows keyed by that `issueId` are deleted
with the same stores: `IssueHistory[]`, `Feedback[]`, `AIAnalysis[]` and, via
`AssignmentManager.removeByIssue`, `MaintenanceRecord[]`.

## 7. Plain Java arrays, counters and capacities

Capacities were approved with D-05 on 2026-11-27.

| Array | Owner | Counter | Capacity | File |
|---|---|---|---|---|
| `User[] users` | `UserManager` | `int userCount` | 200 | `data/users.txt` |
| `CampusIssue[] issues` | `IssueManager` | `int issueCount` | 500 | `data/issues.txt` |
| `IssueHistory[] histories` | `IssueManager` | `int historyCount` | 2000 | `data/history.txt` |
| `Feedback[] feedbacks` | `IssueManager` | `int feedbackCount` | 500 | `data/feedback.txt` |
| `AIAnalysis[] analyses` | `IssueManager` | `int analysisCount` | 1000 | `data/ai_analysis.txt` |
| `MaintenanceRecord[] records` | `AssignmentManager` | `int recordCount` | 500 | `data/assignments.txt` |
| `Session[] sessions` | `SessionManager` | `int sessionCount` | 50 | not persisted |

Rules:

- Valid elements are always indices `0..count-1`.
- Add: loop `0..count-1` to validate uniqueness/duplicate ID where required, then `array[count] = obj; count++;`.
- Search: `for (int i = 0; i < count; i++)`.
- Delete: shift left from found index to `count-2`, `count--`, null old last slot.
- Application delete loops are implemented in `IssueManager.removeIssueById`,
  `removeHistoriesByIssue`, `removeFeedbackByIssue`, `removeAnalysesByIssue` and their
  `shiftLeft` helper, in `AssignmentManager.removeByIssue`, and in
  `SessionManager.removeSessionAt`. Withdrawal calls these loops and saves the affected
  stores. There is no user-delete loop in this MVP.
- Full array: throw `StorageException`; never overwrite.
- No `ArrayList`, `LinkedList`, `HashMap`, `HashSet`, `Vector` or any other Collection for these stores.
- Temporary `String[]` values from `splitFields()`/`File.list()` are parsing buffers, not object stores; they do not need counters. Avoid `java.util.Arrays` helpers to stay strictly within the FOP restriction.

## 8. Text files and formats

All fields are pipe-delimited. See §9 for escaping.

### 8.1 `data/users.txt`

Format:

```
role|userId|fullName|email|passwordHash|salt|active|extra1|extra2
```

Extra fields by role: `Student` → `matricNumber|residentialCollege`; `MaintenanceStaff` → `specialty|maxConcurrent`; `Administrator` → `department|clearanceLevel`.

Example lines:

```
STUDENT|STU0001|Ahmad Student|ahmad@student.edu.my|9f8a...c2|2b17...91|true|A23A0001|Rumah Universiti
MAINTENANCE_STAFF|STF0001|Ravi Technician|ravi@staff.edu.my|4d10...aa|77ce...03|true|Electrical|3
ADMINISTRATOR|ADM0001|Campus Admin|admin@campus.edu.my|aa31...90|55de...12|true|Facilities|2
```

### 8.2 `data/issues.txt`

Format:

```
issueId|reporterId|title|description|category|location|createdAt|priority|status|assignedStaffId|resolutionRemarks|updatedAt
```

Example:

```
ISS0001|STU0001|Lamp out in Block A corridor|Corridor lights on level 2 have been out for three days.|Electrical|Block A, Level 2|2026-11-27 10:15:00|MEDIUM|SUBMITTED|||2026-11-27 10:15:00
```

`PUT /api/issues/{id}` rewrites only `title`, `description`, `category`, `location` and
`updatedAt` for a `SUBMITTED` issue owned by the bearer user. `DELETE /api/issues/{id}`
removes the whole line; no placeholder or special status is written in its place.

### 8.3 `data/history.txt`

Format:

```
historyId|issueId|actorId|action|fromStatus|toStatus|note|timestamp
```

Example:

```
HIS0001|ISS0001|STU0001|SUBMIT||SUBMITTED|Issue created|2026-11-27 10:15:00
```

An owner edit appends an `EDIT` row with the unchanged status in both `fromStatus` and
`toStatus` and the note `Reporter updated report details`. Withdrawal removes every history
row for that `issueId`, including the original `SUBMIT` row.

### 8.4 `data/assignments.txt`

Format:

```
recordId|issueId|staffId|assignedAt|accepted|declineReason|progressNote|actions|resolutionRemarks|completedAt|state
```

Example:

```
REC0001|ISS0001|STF0001|2026-11-27 11:00:00|true||Inspected circuit|Replaced starter|Lights working|2026-11-27 14:30:00|COMPLETED
```

Normal withdrawal is limited to `SUBMITTED` issues, so there is usually no assignment row to
remove. `AssignmentManager.removeByIssue` still deletes any stale rows for the withdrawn ID
with a shift-left loop and clears the vacated tail slot.

### 8.5 `data/feedback.txt`

Format:

```
feedbackId|issueId|studentId|rating|comment|submittedAt
```

Example:

```
FBK0001|ISS0001|STU0001|5|Fast and clear repair. Thank you.|2026-11-28 09:00:00
```

Withdrawal removes the feedback row for the deleted issue with a shift-left loop. The
feedback ID is not preserved as an orphan.

### 8.6 `data/ai_analysis.txt`

Format:

```
analysisId|issueId|requestedBy|feature|prompt|reply|createdAt|aiAvailable
```

Example:

```
AI0001|ISS0001|STU0001|CATEGORY|Title: Lamp out. Description: corridor dark|Electrical|2026-11-27 10:16:00|true
```

Withdrawal removes every `AIAnalysis` row attached to the deleted issue with a shift-left
loop. The append-only `ai_log.txt` is an audit log and is not rewritten by withdrawal.

### 8.7 `data/ai_log.txt`

Append-only audit log:

```
timestamp|userId|feature|status|replyOrError
```

Examples:

```
2026-11-27 10:16:00|STU0001|CATEGORY|OK|Electrical
2026-11-27 10:17:00|STU0001|CATEGORY|FALLBACK|AI service unavailable: API key missing
```

Every AI reply is appended here when it is first generated and shown. Re-opening a stored `AIAnalysis` later re-displays that same logged reply and does not create a duplicate entry (Q10 accepted). Fallback events are also recorded with `FALLBACK` status. A fallback does not create an `ai_analysis.txt` row, so the API returns an empty `analysisId` in that case.

### 8.8 `data/server.log`

Format: `timestamp|level|message`.

Example:

```
2026-11-27 10:00:00|WARN|Skipped corrupt line 4 in users.txt
```

### 8.9 `config.txt` and `config.example.txt`

Format: `key=value`, one per line, lines starting `#` ignored.

```
apiKey=YOUR_REAL_KEY_HERE
aiEndpoint=https://generativelanguage.googleapis.com/v1beta/openai/chat/completions
aiModel=gemini-3.5-flash-lite
serverPort=8080
dataDir=data
requestTimeoutMs=10000
```

`config.example.txt` is identical but with `apiKey=YOUR_API_KEY_HERE`; the endpoint and model are the non-secret D-06 Gemini defaults. Real `config.txt` is gitignored (D-07). A missing `config.txt` is not an error: `AppConfig` uses `serverPort=8080`, `dataDir=data`, the default timeout and a blank `apiKey`, logs an INFO line, and the app starts with AI fallback behaviour.

### 8.10 Generated reports

Reports are plain text under `reports/` with names `<type>_yyyyMMdd_HHmmss.txt` (D-14). Example `issues_20261127_101500.txt`:

```
CAMPUSCARE ISSUE REPORT
Generated: 2026-11-27 10:15:00
Total issues: 12
--- By status ---
SUBMITTED: 3
UNDER_REVIEW: 2
...
--- Issue list ---
ISS0001 | Electrical | HIGH | ASSIGNED | Block A, Level 2 | STF0001
```

An `analytics` report uses the same generated/total header and writes
`--- By status ---`, `--- By category ---` and `--- By priority ---` sections
with one `VALUE:count` line each. An `ai-summary` report writes
`--- Advisory narrative (information only) ---` followed by the AI reply or a
safe fallback sentence, then an analytics snapshot; it does not change any
issue status, priority or assignment. User text in the issue list is escaped
with the same rules as stored fields.

Report names are chosen with the first free `<type>_yyyyMMdd_HHmmss.txt` slot so
two reports of the same type generated within one second do not overwrite each
other. `GET /api/admin/reports` lists only `*.txt` files from `reports/` using
`File.list()` and sorts the `String[]` buffer; it never accepts a user path.

`GET /api/admin/reports/{fileName}` reads one of those listed names for an authenticated
administrator. `ReportGenerator.readReport` rejects empty names, `..`, `/`, `\` and any name
not returned by `listReports()` before reading UTF-8 text. The HTTP response is a
`text/plain; charset=utf-8` attachment with `X-Content-Type-Options: nosniff` and
`Cache-Control: no-store`; it is not a JSON response.

## 9. Escaping rules

Because user text may contain `|`, backslash or newlines:

1. **On write**, in this exact order:
   - `\` → `\\`
   - `|` → `\|`
   - newline (`\n`) → `\n` (two characters)
   - carriage return (`\r`) → `\r`
2. **On read**:
   - Split on unescaped `|` using a character-scanning `splitFields()` that tracks an escape flag. Do not use plain `String.split("\\|")` on user text.
   - Then decode: `\\` → `\`, `\|` → `|`, `\n` → newline, `\r` → CR.
3. `null` is written as empty string; empty string is a valid field.
4. JSON responses use a separate `JsonUtil.escape()` that escapes `"`, `\`, newline and control characters.

Example raw user description `Pipe | and \ plus\nnew line` is stored as `Pipe \| and \\ plus\nnew line`.

## 10. Loading behaviour

1. `Main` creates `AppConfig` and resolves `dataDir`.
2. `FileManager.readLines(fileName)` returns `String[]`; missing/empty file returns zero-length array and logs `INFO`.
3. Each manager's `load*()` loops lines, decodes fields, validates field count and whitelists, then stores valid objects at `array[count++]`.
4. Malformed lines are skipped and logged to `server.log`; they do not stop startup.
5. After all stores load, referential checks skip assignments/issues whose parent ID is missing and log warnings.
6. `sessionCount` starts at 0 every launch (D-13).

## 11. Saving behaviour

1. After every successful mutation, the owning manager calls the matching `FileManager.save*()`.
2. `FileManager` serialises indices `0..count-1`, encoding each field.
3. Content written to `<file>.tmp` with `BufferedWriter` and `UTF-8`.
4. Existing target copied to `data/backup/yyyyMMdd_HHmmss_<file>` before replacement.
5. `Files.move(tmp, target, REPLACE_EXISTING)` finalises. If move fails, previous file remains.
6. `ai_log.txt` and `server.log` use append mode, not replace.

## 12. Backup and recovery

- Backups are kept in `data/backup/`; keep the latest 5 per file using `File.list()` plus a manual nested-loop sort on the `String[]`. Do not use `java.util.Arrays` or any collection helper.
- To recover, stop the server, copy a backup over the target filename, restart.
- `.tmp` files are ignored by loaders and safe to delete.
- Tests TC-FIO-03/04 cover missing, empty and corrupted files; TC-REG-01 covers restart.

## 13. Consistency rule

If a field, file format, array, counter, capacity, deletion cascade or report-download rule changes here, update `ARCHITECTURE.md` §10, `docs/API_SPEC.md` §5/§7/§9, `REQUIREMENTS.md` §5 and `docs/TEST_PLAN.md` in the same commit.
