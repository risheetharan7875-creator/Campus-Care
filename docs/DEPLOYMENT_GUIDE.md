# DEPLOYMENT_GUIDE.md — CampusCare

> **RETIRED / HISTORICAL ONLY.** Public deployment was cancelled and removed from the plan on
> 2026-11-30. Sections 12–14 are retained only as an audit record and must not be executed.
> CampusCare is local-only; use this guide only for local JDK, server and config instructions.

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

On macOS/Linux: `cp config.example.txt config.txt`.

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
| `bindHost` | No | Bind address; `0.0.0.0` is deployment-only opt-in behind a TLS proxy | 127.0.0.1 |
| `dataDir` | No | Folder for `.txt` data | data |
| `requestTimeoutMs` | No | AI connection/read timeout | 10000 |

The tracked `config.example.txt` supplies the non-secret D-06 Gemini endpoint and
`gemini-3.5-flash-lite`; only the key is filled locally in gitignored `config.txt`.

## 4. Compilation

From the project root (planned structure from `ARCHITECTURE.md`):

```powershell
mkdir -Force build
javac --release 17 -Xlint:all -d build (Get-ChildItem -Recurse -Filter *.java src\main\java | ForEach-Object { $_.FullName })
```

On macOS/Linux (bash):

```bash
mkdir -p build
find src/main/java -type f -name '*.java' -print0 | xargs -0 javac --release 17 -Xlint:all -d build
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

## 12. Historical public-deployment artifacts — retired, not part of the plan

**Status:** public deployment was cancelled and removed from the plan on 2026-11-30. The
research and local artifacts below are retained only as a historical audit record and must
not be executed. The project is local-only by explicit choice. No account, billing instrument,
DNS record, VM, volume, certificate or public URL exists.
This section is retained as a reversible runbook if the decision is ever reopened. The
honest host comparison is in [`DEPLOYMENT_ARCHITECTURE.md`](DEPLOYMENT_ARCHITECTURE.md).

### 12.0 User handoff — actions only the user can perform (not executed)

1. Create the Oracle Cloud Always Free account personally and complete card/phone
   verification. The agent cannot accept billing terms or create accounts.
2. Create an ARM A1 (`2 OCPU / 12 GB`) Ubuntu instance and attach an Always Free block
   volume. Open only ports 80 and 443 in the VM security list and OS firewall. Identify the
   new disk with `lsblk` and mount it at `/mnt/campuscare` (format with `mkfs.ext4` only if it
   has no filesystem), then add an `/etc/fstab` entry so it remounts after a reboot:
   ```
   sudo mkdir -p /mnt/campuscare
   sudo mkfs.ext4 /dev/<new-disk>          # only when FSTYPE is empty in lsblk
   sudo mount /dev/<new-disk> /mnt/campuscare
   echo '/dev/<new-disk> /mnt/campuscare ext4 defaults,nofail 0 2' | sudo tee -a /etc/fstab
   ```
   Double-check the device name before formatting — choosing the wrong disk destroys data.
3. Point DNS `A`/`AAAA` records for the chosen hostname at that instance.
4. Push this repository to `origin` so the VM can clone it. Never push `config.txt`,
   `deploy/deploy.env` or real data; both files are gitignored.
5. SSH into the VM, clone the repository and run:
   `sudo sh deploy/vm-setup.sh <public-hostname> <letsencrypt-email>`
   Type the Gemini key at the hidden prompt, or press Enter to deploy in AI-fallback mode.
6. Send the agent only the public hostname and redacted command output. **Never paste the
   API key, passwords, SSH keys or session tokens into chat or evidence files.**

The script installs Docker/Compose, writes a `0600` `deploy/deploy.env`, starts both
containers and checks `https://<host>/api/health`. The Java port is never published.

### 12.1 Local artifacts added (reversible, no external change)

| Path | Purpose |
|---|---|
| `Dockerfile` | Java 17 build stage + minimal JRE runtime; compiles with `javac --release 17 -Xlint:all`; bakes no key |
| `deploy/entrypoint.sh` | Writes gitignored `config.txt` from protected env values with mode `0600`, then runs `campuscare.Main`; never echoes the key |
| `deploy/docker-compose.yml` | Java service plus Caddy; bind mounts `/mnt/campuscare/data` and `/mnt/campuscare/reports` from the block volume; Java port is not published publicly |
| `deploy/Caddyfile` | Free Let's Encrypt HTTPS, reverse proxy and baseline security headers |
| `deploy/deploy.env.example` | Placeholder-only template for host secrets and hostname |
| `.dockerignore` | Keeps `config.txt`, `data/`, `reports/`, `build/` and evidence out of the image |

`AppConfig` still reads **only** `config.txt`; the Java source has no key literal and no
environment access. The new `bindHost` key defaults to `127.0.0.1`, so approved D-08 local
behaviour is unchanged. `0.0.0.0` is used only inside the isolated deployment container.

### 12.2 Executed local preparation checks

`docs/evidence/PHASE9_deploy_prep_output.txt` records 14 passed / 0 failed checks:
default loopback bind preserved, opt-in all-interface bind accepted and reachable on the
host IP, strict Java 17 build in the Dockerfile, no embedded key, `0600` config generation,
persistent volume layout, no public Java port, baseline proxy headers and placeholder-only
env example. The full API harness still passes 54/0 after the configuration change.

**Not executed locally:** `docker build`, `docker compose up`, a real Let's Encrypt
certificate and any public URL. Docker and shell tooling are not installed in this
environment. These steps are blocked on user approval and must be evidenced separately
in Phase 10. Do not describe the deployment as live until a public HTTPS URL has been
tested after shutting down the local server.

### 12.3 Host runbook (retained only if D-22 is reopened)

1. User creates the Oracle Cloud Always Free account personally and accepts its terms.
2. Create an ARM A1 instance, attach an Always Free block volume, allow only ports 80/443.
3. Point DNS at the instance; push the repository to `origin` and clone it on the VM.
4. Run `sudo sh deploy/vm-setup.sh <public-hostname> <letsencrypt-email>` and enter the key
   privately. It writes the gitignored `deploy/deploy.env` and starts the stack.
5. Agent verifies `https://<host>/api/health`, security headers, persistence across a Java
   restart and both AI success/fallback paths, after all local servers are shut down.
6. Save redacted evidence, update all listed reports, and only then publish the URL.

Rollback: `docker compose down`, restore the previous Git tag, `git checkout <tag>`, rebuild;
the block-volume files under `/mnt/campuscare` are untouched. Never delete the volume or its
`data/`/`reports/` directories during rollback.

### 12.4 Public verification harness

If a public hostname is ever created by a new decision, run from a machine with no local
CampusCare server running:

```powershell
powershell -ExecutionPolicy Bypass -File tools\verify-public.ps1 -Hostname campuscare.example.com
```

Optional administrator checks read credentials only from `CAMPUSCARE_ADMIN_EMAIL` and
`CAMPUSCARE_ADMIN_PASSWORD` environment variables; never pass secrets as arguments or paste
them into evidence. The script checks HTTPS health, edge headers, the static GUI, that port
8080 is not publicly reachable, a fresh fictional student registration/login/submit/own-list,
an advisory AI response, optional admin lifecycle/report checks and a key-pattern leak scan.
It writes no file and prints no secrets. Save its redacted output as
`docs/evidence/PHASE10_public_output.txt` **only after** it has actually run against the
public host; it has not been executed yet.

Restart persistence must be checked separately: ask the user to run
`docker compose -f deploy/docker-compose.yml restart app` on the VM, then confirm the
public issue and report still exist after logging in again (sessions intentionally expire on
restart, per D-13).
