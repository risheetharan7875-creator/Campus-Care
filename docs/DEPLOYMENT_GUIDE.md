# DEPLOYMENT_GUIDE.md — CampusCare

## 1. Required JDK and tools

| Requirement | Version / note |
|---|---|
| JDK | Java 17 LTS (Java 21 acceptable, D-02) |
| IDE | VS Code recommended; NetBeans-compatible plain source layout |
| Browser | Chrome or Edge for GUI testing |
| Terminal | PowerShell (Windows) or bash (macOS/Linux) |
| Dependencies | None. No Maven/Gradle, no external JARs, no database. |

Verify:

```powershell
java -version
javac -version
```

## 2. Installation / clone

```powershell
git clone <repository-url> Campus-Care
cd Campus-Care
```

The repository contains documentation and (after implementation) `src/main/java/campuscare`, `frontend/`, `config.example.txt`, `.gitignore`. It must never contain a real `config.txt`.

## 3. Configuration

### 3.1 Create `config.txt`

Copy the example and fill values locally:

```powershell
Copy-Item config.example.txt config.txt
```

Edit `config.txt`:

```
apiKey=YOUR_REAL_KEY_HERE
aiEndpoint=https://generativelanguage.googleapis.com/v1beta/openai/chat/completions
aiModel=gemini-3.5-flash-lite
serverPort=8080
dataDir=data
requestTimeoutMs=10000
```

Before the first commit, create `.gitignore` with at least:

```
config.txt
data/backup/
data/*.txt
data/*.log
reports/*.txt
build/
*.class
```

If `config.txt` is absent, `AppConfig` uses port 8080, `dataDir=data`, a blank key and the default timeout; the app still starts.

### 3.2 API key instructions for the evaluator

1. Obtain a Gemini free-tier API key for the D-06 endpoint and model above (ILMUCode remains only a brief recommendation).
2. Put the key **only** in `config.txt` on your local machine.
3. Verify `config.txt` is ignored: `git status --short` must not list it.
4. If no key is available, leave `apiKey=` blank. The app still starts; AI features show the fallback banner and all other features work.
5. Never paste the key into the FOP report, video, screenshots, commit message or issue tracker.

### 3.3 Configuration keys

| Key | Required | Meaning | Default if blank |
|---|---|---|---|
| `apiKey` | No | AI provider key | AI unavailable → fallback |
| `aiEndpoint` | For AI | Full HTTPS chat endpoint | AI unavailable → fallback |
| `aiModel` | For AI | Model name in request JSON | AI unavailable → fallback |
| `serverPort` | No | HTTP port | 8080 |
| `dataDir` | No | Folder for `.txt` data | data |
| `requestTimeoutMs` | No | AI connection/read timeout | 10000 |

The tracked `config.example.txt` supplies the non-secret D-06 Gemini endpoint and
`gemini-3.5-flash-lite`; only the key is filled locally in gitignored `config.txt`.

## 4. Compilation

From the project root (planned structure from `ARCHITECTURE.md`):

```powershell
mkdir build
javac --release 17 -Xlint:all -d build (Get-ChildItem -Recurse -Filter *.java src\main\java | ForEach-Object { $_.FullName })
```

NetBeans: create a “Java Application” project with source folder `src/main/java`, main class `campuscare.Main`, no build tool. VS Code: Java Extension Pack, same source folder; compile with the command above or the IDE build task.

Compilation gate: no errors and no correctness warnings.

## 5. Running the application

### 5.1 GUI mode (default)

```powershell
java -cp build campuscare.Main
```

Open `http://localhost:8080/` in a browser.

### 5.2 Console diagnostic mode (D-01)

```powershell
java -cp build campuscare.Main --console
```

Shows a `Scanner` text menu. In Phase P1 it offers configuration and launch-information checks; Phase P3 adds the documented login, list issues and report-generation actions. This mode is for FOP evidence only; the GUI remains the submitted product.

### 5.3 First run

- `data/` and `reports/` folders are created if absent.
- Missing `.txt` files start as empty stores.
- Only fictional demo data should be used; do not commit real data files with personal information.

## 6. Local environment notes

- Windows path handling uses `Paths.get(dataDir, fileName)`, not hardcoded `\`.
- Static files are served from `frontend/`; check `Content-Type` for `.html`, `.css`, `.js`.
- If port 8080 is occupied, change `serverPort` in `config.txt`.
- Firewall prompts should be allowed for localhost only.

## 7. Packaging for submission

FOP template Part A §5 requires one ZIP named `G<GroupNo>_T2_CampusCare.zip` containing:

```
CampusCare/
  src/main/java/campuscare/**/*.java
  frontend/**
  data/*.txt          (fictional sample/demo data only)
  config.example.txt
  README / docs/**
  run-instructions.txt (short)
```

Exclude:

- `config.txt` with real key
- `build/` class files (optional but keep ZIP clean)
- `data/backup/**`
- `.git/`
- personal files

PowerShell example:

```powershell
Compress-Archive -Path src,frontend,data,docs,config.example.txt,README.md,AGENTS.md,PROJECT_MASTERPLAN.md,REQUIREMENTS.md,ARCHITECTURE.md,DEVELOPMENT_ROADMAP.md,DECISIONS_AND_CONSTRAINTS.md,FULL_CHAT_HISTORY.md -DestinationPath G01_T2_CampusCare.zip
```

Replace `G01` with the actual group number.

## 8. Release procedure

1. Freeze features; run full `docs/TEST_PLAN.md`.
2. Confirm `javac --release 17 -Xlint:all` clean.
3. Confirm TC-FIO-02 restart test and TC-AI-08 fallback test pass.
4. Run secret scan: `git grep -i "api[_-]?key"`; no real key.
5. Confirm no forbidden collections: grep for `ArrayList|LinkedList|HashMap|HashSet|Vector`.
6. Create ZIP with fictional data.
7. Fill FOP report Part B using evidence paths from docs.
8. Record 5–7 minute video per FOP §6.
9. Tag release in Git (e.g., `v1.0-submission`).

These release steps remain the reference procedure. On 2026-11-28 the user excluded ZIP,
report and video work from the current P8 scope; see `DEVELOPMENT_ROADMAP.md` §10 and
`docs/REAL_AI_VERIFICATION.md` for the completed real-provider AI verification result.

## 9. Rollback

- **Config issue:** restore previous `config.txt` from local backup; never commit it.
- **Bad data file:** stop server, copy latest `data/backup/<timestamp>_<file>` over target, restart.
- **Bad build:** restore previous commit with `git checkout <commit> -- src frontend`, recompile.
- **Port conflict:** change `serverPort` and restart.
- **AI provider failure:** set `apiKey=` blank to force fallback while demo continues.

## 10. Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `Address already in use` | Port occupied | Change `serverPort` or stop other process |
| GUI loads but API 404 | Wrong context path | Confirm `/api` router registered and URLs start with `/api` |
| 401 after login | Token expired or header missing | Send `Authorization: Bearer <token>`; log in again |
| AI always shows fallback | Blank key, bad endpoint/model, no internet | Check `config.txt`; test endpoint; fallback is expected without key |
| Data missing after restart | Wrong `dataDir` | Check `config.txt`; confirm files under configured folder |
| Corrupt line warnings | Manual edit or interrupted write | Restore from `data/backup/`; loader skips bad lines |
| Compile error about `com.sun.net.httpserver` | Wrong JDK module/setup | Use full JDK 17/21, not JRE; ensure module available |
| Collections found in source | Academic violation | Replace with plain array + counter; rerun TC-ARR-01 |

## 11. Launch checklist

- [ ] JDK 17/21 installed; `javac -version` works.
- [ ] `config.txt` created locally and gitignored.
- [ ] `config.example.txt` committed with placeholders.
- [ ] `javac --release 17 -Xlint:all` clean.
- [ ] `java -cp build campuscare.Main` starts without exception.
- [ ] Browser opens `http://localhost:8080/`.
- [ ] `/api/health` returns OK.
- [ ] Login as each role works.
- [ ] Submit issue → assign → resolve works.
- [ ] Restart preserves data.
- [ ] AI success (if key) and fallback (blank key) both demonstrated.
- [ ] Reports and `ai_log.txt` created on disk.
- [ ] No real key or personal data in ZIP.
