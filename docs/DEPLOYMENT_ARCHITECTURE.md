# DEPLOYMENT_ARCHITECTURE.md — CampusCare free public deployment research and proposal

**Date:** 2026-11-28  
**Phase:** 7 (host research) and 8 (architecture proposal)  
**Status:** RESEARCH ONLY — D-22 was approved then WITHDRAWN by the user on 2026-11-28 because card/identity verification was unacceptable. The project is local-only by explicit choice. No hosting account, billing instrument, VM, volume, DNS record, certificate, repository connection or public URL has been created. The artifacts below were prepared but are unused.

---

## 1. Hard constraints used for the decision

A candidate host is acceptable only if it satisfies every item below.

| # | Constraint | Why it is non-negotiable |
|---|---|---|
| C1 | RM0 / USD0 with no time-limited trial as the only option | User requires a genuinely free public deployment, not a 30/90-day credit |
| C2 | Runs a real Java 17 backend process | Mandatory stack; no framework replacement allowed |
| C3 | Persistent writable filesystem for `data/*.txt` and `reports/*.txt` | Application state must survive restart and redeploy without code changes |
| C4 | Public HTTPS origin | Browser `fetch` and bearer tokens must not cross plain HTTP |
| C5 | Independent of the user's computer | Cannot be a localhost tunnel or a process on a group member's laptop |
| C6 | Updateable from GitHub | Required deployment workflow and rollback path |
| C7 | No paid add-on needed to satisfy C1–C4 | A "free" tier that requires a paid disk or always-on option is not free |

Trade-offs accepted if unavoidable: cold start after idle, manual TLS/certificate setup, slower GitHub-driven updates, card/identity verification at signup. These must be reported honestly, not hidden.

---

## 2. Phase 7 research results

Sources consulted on 2026-11-28: Oracle Cloud Free Tier FAQ; Render free-instance documentation; Koyeb pricing FAQ; Google Cloud Free Program and Cloud Run pricing/runtime contract documentation; Fly.io Free Plan and pricing documentation. Provider terms can change; the exact pages must be rechecked immediately before any account is created.

| Host | Free model | Java backend | Persistent `data/` | Sleep / cold start | Card / identity verification | HTTPS | GitHub update path | Verdict |
|---|---|---|---|---|---|---|---|---|
| **Oracle Cloud Always Free** | Always Free VM: ARM A1 `2 OCPU / 12 GB`, or AMD micro instances; 200 GB combined block/boot storage; no expiry | Yes — full VM, install JDK 17 | **Yes** — attach an Always Free block volume and mount it at the app data path | **No forced sleep**; Always Free idle compute may be reclaimed under low-usage rules, so treat the VM as eventually rebooting | **Yes** — card plus identity/phone verification is required; no charge unless the account is upgraded | Self-managed: Caddy + Let's Encrypt, or Oracle Load Balancer certificate | `git clone` / `git pull` on the VM, or image rebuild | **Recommended** — only option meeting C1–C7 |
| **Fly.io Free plan** | $1 one-time credit with no card (expires in 7 days), then $5/month only after adding a card; ~$2.19/month smallest always-on machine | Yes — Dockerfile / Fly Machine | Yes — volumes up to 5 GB, but billed $0.15/GB/month and billed even when stopped | Configurable auto-stop; ~2 s from stopped, sub-second from suspended | Card required for the ongoing $5 allowance; exhaustion auto-converts the org to Pay As You Go | Automatic HTTPS | `fly deploy` from a GitHub action | **Rejected for C1/C7** — persistence is paid and the free credit can roll into billing |
| **Google Cloud Run free tier** | 2 M requests/month, 180 k vCPU-s, 360 k GiB-s, 1 GB egress from North America; no end date but requires a billing account | Yes — container | **No** — container filesystem is in-memory/ephemeral; ephemeral disk is deleted on shutdown; Cloud Storage mount changes the plain-`.txt` contract and storage is billable | Scales to zero; cold start on new instance | Card/billing account required for verification | Automatic HTTPS | Cloud Build from GitHub | **Rejected for C3/C7** — no free persistent disk |
| **Render free web service** | 750 free instance-hours/month, no end date | Yes — custom Docker runtime | **No** — free instances have no persistent disk | Sleeps after ~15 min idle; ~1 minute cold start | None for free tier | Automatic HTTPS | Automatic deploy from GitHub | **Rejected for C3** — ephemeral filesystem |
| **Koyeb free web service** | One free service per organization: 512 MB RAM, 0.1 vCPU, 2 GB SSD | Yes — Docker | **No volumes on free**; local SSD is ephemeral | Scale-to-zero after ~1 hour idle | None for free tier | Automatic HTTPS | GitHub deploy | **Rejected for C3** — no free persistent volume |

### 2.1 Honest consequences of the recommendation

- **Card and identity verification are unavoidable** on Oracle Cloud Always Free. The user must perform this personally; the agent must not accept billing terms on the user's behalf.
- **Always Free compute can be reclaimed** when CPU/memory/network usage is low over an extended period. The service must be designed to reboot and reload from the volume, and the public URL may be briefly unavailable after reclamation.
- **TLS is not handled by the Java process.** A Caddy sidecar/reverse proxy on the same VM terminates HTTPS using a free Let's Encrypt certificate. DNS must point at the VM's public IP.
- **Updates are manual-ish.** `git pull` + rebuild + restart on the VM, or a small deployment script. No platform-managed rollout/rollback.
- **Single Java process.** The `HttpServer` uses its default executor, so a slow AI call can block concurrent requests. Acceptable for a group-project demo, but must be recorded as a limitation.

### 2.2 What was deliberately not chosen

- **No database, no framework, no cloud object store** for records: these would violate the mandatory stack or the plain-`.txt` persistence rule.
- **No ngrok/local tunnel**: violates C5.
- **No GitHub Pages/Netlify/Vercel static-only hosting**: no Java backend (C2).

---

## 3. Phase 8 proposed architecture

### 3.1 Topology

```
Internet (HTTPS :443)
        |
        v
[Caddy reverse proxy]  -- automatic Let's Encrypt certificate, security headers
        |  http://127.0.0.1:8080
        v
[Java 17 process]  campuscare.Main  -- built-in HttpServer, GUI + JSON API
        |
        +-- /opt/campuscare/app      (image/code, replaceable from GitHub)
        +-- /opt/campuscare/config   (config.txt, protected, injected secret)
        +-- /mnt/campuscare/data     (persistent block volume: *.txt)
        +-- /mnt/campuscare/reports  (persistent block volume: generated reports)
```

Single Oracle Cloud Always Free VM. Caddy and Java run as systemd services or as two containers in one docker-compose project. Both persistent paths are bind mounts from the same attached block volume, so a Java rebuild never loses data.

### 3.2 GitHub update path

1. `git clone <repository>` into `/opt/campuscare/app` on the VM once.
2. `git pull --ff-only origin main` for updates; never edit tracked source on the VM.
3. Rebuild classes into `build/`, restart only the Java service.
4. Rollback: `git checkout <previous-tag>` + rebuild + restart; data volume is untouched.
5. Real `config.txt` is never in Git; it is generated from protected environment values by `deploy/entrypoint.sh` (container path) or by the equivalent systemd `EnvironmentFile` path.

### 3.3 Secret and configuration injection

- Provider values are supplied as host secrets: `AI_API_KEY`, `AI_ENDPOINT`, `AI_MODEL`.
- The entrypoint writes `config.txt` into the protected config directory with mode `0600`, translating host `PORT` into `serverPort=` and `BIND_HOST` into `bindHost=`. It never echoes secret values.
- `AppConfig` continues to read **only** `config.txt`; the Java source contains no key literal and no direct environment access. This preserves the AGENTS.md rule that the key is read through `AppConfig`.
- `config.txt` remains gitignored. Evidence and logs are redacted before being committed.

### 3.4 Persistence and backup

- Attach an Always Free block volume (smallest size is sufficient; current `.txt` stores are well under 1 MB).
- Mount at `/mnt/campuscare`; `deploy/vm-setup.sh` requires that mount point and Compose
  bind-mounts `/mnt/campuscare/data` and `/mnt/campuscare/reports` into the Java container.
- Application writes through `FileManager` temp-file + atomic move; the host additionally takes a daily copy of the volume or of the two directories. Backups are outside the repo.
- Restore procedure: stop Java, copy a backup into place, start Java, run the restart verification (`TC-FIO-02`) against the public URL.

### 3.5 TLS and security headers

- Caddy obtains and renews a Let's Encrypt certificate automatically for the chosen hostname.
- Caddy sets `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, `X-Frame-Options: SAMEORIGIN` and `Permissions-Policy`.
- `Content-Security-Policy` is added only after checking the frontend for inline scripts/styles; a wrong CSP would break the GUI, so this is a tested follow-up rather than an unverified claim.
- The Java process stays on loopback (`127.0.0.1`) by default (approved D-08). `bindHost=0.0.0.0` is opt-in for the container path where only the proxy can reach the port.
- Oracle VM security list / Linux firewall admits only 80 and 443 from the internet; port 8080 is not exposed publicly.

### 3.6 Deployment verification plan (Phase 10, after approval)

1. Create the account and VM personally; record only non-secret facts (region, shape, public hostname, volume size).
2. Install JDK 17, clone the repo, create the volume mount, inject secrets.
3. Start Caddy and Java; confirm `https://<host>/api/health` returns OK.
4. **Shut down every local CampusCare server** before testing the public URL, so localhost evidence cannot be mistaken for deployment proof.
5. Register a new fictional public test account, submit an issue, run the admin/staff lifecycle, generate a report, then restart the Java service and confirm all records survive.
6. Exercise the AI success path with the injected key and the fallback path with a blank key; confirm no key material appears in responses or logs.
7. Confirm HTTPS certificate validity, security headers and that port 8080 is not publicly reachable.
8. Save redacted evidence under `docs/evidence/` and update `DEPLOYMENT_GUIDE.md`, `README.md`, `TEST_REPORT.md`, `PROJECT_AUDIT_REPORT.md` and `SECURITY_CHECKLIST.md`.

### 3.7 Limitations to publish with the deployment

- Idle reclamation / cold reboot of Always Free compute may cause brief downtime.
- Java is single-threaded behind the proxy; slow AI calls can delay other requests.
- Demo accounts and any seeded fictional data must not be reused as production credentials.
- No managed WAF, DDoS protection or platform-managed backups are included in the free tier.
- The public link is a demo for coursework, not a production service.

---

## 4. Approval gate and current status

The user approved D-22 (the Oracle Cloud Always Free plan) on 2026-11-28 and then WITHDREW it
later the same day because card/phone identity verification was unacceptable. The project is
local-only by explicit user choice. None of the following was performed, and none should be
started without a new explicit decision:

- Creating an Oracle Cloud (or any provider) account.
- Providing a card, phone number or identity documents.
- Pushing the repository and connecting it to the VM.
- Creating DNS records, VMs, volumes, firewalls or certificates.
- Running `deploy/vm-setup.sh` and publishing a public URL.

The agent can only guide these steps and verify a public URL once one exists. Local,
reversible artifacts (Dockerfile, entrypoint, proxy config, config example, `vm-setup.sh`
and an opt-in bind-host setting) are complete; they do not change the approved local
defaults and are covered in `docs/DEPLOYMENT_GUIDE.md` §12.
