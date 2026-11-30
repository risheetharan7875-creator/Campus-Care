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

## Run CampusCare on your own laptop

CampusCare is a Java server that serves the web pages and the API from one process. It is not a static website, so opening `frontend/index.html` directly will not work. The steps below work on Windows, macOS and Linux; the only thing to install is a JDK.

### 1. Install a JDK

Install **JDK 17** (or 21). A full JDK is required because the project uses `com.sun.net.httpserver`; a JRE is not enough. Check the installation with:

```bash
java -version
javac -version
```

JDK 17 and 21 are the documented targets; a newer JDK also works because compilation uses `--release 17`. No Maven, Gradle, database or extra libraries are needed.

### 2. Get the source

```bash
git clone <repository-url> Campus-Care
cd Campus-Care
```

Run all later commands from this folder: `config.txt`, `frontend/`, `data/` and `reports/` are resolved relative to the working directory.

### 3. Create a local config (optional)

Copy the template:

- Windows (PowerShell): `Copy-Item config.example.txt config.txt`
- macOS/Linux (bash): `cp config.example.txt config.txt`

Then edit `config.txt`. For a normal local run set `apiKey=` blank; AI features will show a fallback message and everything else works. If you have your own Gemini free-tier key, put it only in this file. **Never commit `config.txt`** — it is gitignored. If you skip this step, the app still starts with port 8080, a loopback bind and a blank key.

### 4. Compile

Windows (PowerShell):

```powershell
mkdir -Force build
javac --release 17 -Xlint:all -d build (Get-ChildItem -Recurse -Filter *.java src\main\java | ForEach-Object { $_.FullName })
```

macOS / Linux (bash):

```bash
mkdir -p build
find src/main/java -type f -name '*.java' -print0 | xargs -0 javac --release 17 -Xlint:all -d build
```

A clean compile produces no errors and no correctness warnings.

### 5. Start the website

The command is the same on every operating system:

```bash
java -cp build campuscare.Main
```

Then open **http://localhost:8080/** in your browser. Keep the terminal open while you use the site; press `Ctrl+C` to stop the server.

An optional `Scanner` diagnostic menu is available with `java -cp build campuscare.Main --console`; the GUI is the main product.

### 6. What happens on first run

- `data/` and `reports/` are created automatically; missing `.txt` files start empty.
- Public registration creates `STUDENT` accounts only. Staff and administrator accounts are created by an existing administrator through `http://localhost:8080/admin-staff.html`; a fresh clone has no seeded users, so ask the project owner for fictional demo data if you need to explore those roles.
- Records survive a restart in `.txt` files, but sessions expire when the server stops, so sign in again.
- The server binds to `127.0.0.1` only. It is not reachable from another device and there is no public URL.

### 7. Common problems

| Problem | Fix |
|---|---|
| `java` / `javac` is not recognised | Install JDK 17/21 and add its `bin` folder to `PATH` |
| Error about `com.sun.net.httpserver` | Use a full JDK, not a JRE |
| Port 8080 is already in use | Set `serverPort=8081` in `config.txt`, then open `http://localhost:8081/` |
| AI actions show a fallback banner | Expected without a key; add your own key to the local `config.txt` if wanted |
| The page cannot reach `/api/...` | Start the Java server and open the site through `http://localhost:8080/`, not by double-clicking an HTML file |
| You want to reset local data | Stop the server, clear `data/*.txt`, `data/backup/` and `reports/*.txt`, then restart |

For the full local configuration reference and troubleshooting details, see [`docs/DEPLOYMENT_GUIDE.md`](docs/DEPLOYMENT_GUIDE.md) §§1–6 and 11.
