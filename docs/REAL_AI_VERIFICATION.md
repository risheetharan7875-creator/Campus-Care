# REAL_AI_VERIFICATION.md — CampusCare real-provider AI success check

This runbook verifies the **existing** six advisory AI features against a real provider
using a local, gitignored `config.txt`. Running it does **not** change D-06, add a new AI
feature, or commit any credential. D-06 now records the user-approved selection of Gemini
free tier with model `gemini-3.5-flash-lite`.

## 1. Safety rules

- The real API key must exist only in `config.txt` on this machine.
- `config.txt` is listed in `.gitignore`; only `config.example.txt` is tracked.
- Do not paste the key into chat, reports, screenshots, logs, or source files.
- The verification script never prints `apiKey`, `aiEndpoint` values, `aiModel`, bearer
  tokens, or session tokens. It redacts key-like patterns from every evidence line.
- The script copies the local config into `build/real_ai_run/config.txt`, changes only
  `serverPort=8080` and `dataDir=data` in that throwaway copy, and deletes the whole run
  directory when it finishes.

## 2. Prerequisites

1. Keep `config.example.txt` tracked with `apiKey=YOUR_API_KEY_HERE` and the non-secret
   D-06 Gemini endpoint/model defaults.
2. Create or edit `config.txt` locally:

   ```powershell
   Copy-Item config.example.txt config.txt
   notepad config.txt
   ```

3. Set real values in `config.txt`:

   ```text
   apiKey=<real Gemini key supplied locally>
   aiEndpoint=https://generativelanguage.googleapis.com/v1beta/openai/chat/completions
   aiModel=gemini-3.5-flash-lite
   serverPort=8080
   dataDir=data
   requestTimeoutMs=10000
   ```

   The endpoint must be a real HTTP/HTTPS provider URL. The script rejects blank keys,
   `YOUR_API_KEY_HERE`, `LOCAL_TEST_KEY_NOT_REAL`, `MODEL_NAME`, `provider.example`,
   `localhost` and `127.0.0.1` so a mock run cannot be mistaken for a real-provider run.

4. Confirm Git still ignores the file:

   ```powershell
   git check-ignore -v config.txt
   git status --short
   ```

   `config.txt` must not appear in `git status`.

## 3. Run the check

From the repository root:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tools/verify-real-ai.ps1
```

The script:

1. Validates and redacts configuration without displaying values.
2. Compiles with `javac --release 17 -Xlint:all`.
3. Starts the Java server from the isolated run directory.
4. Seeds only fictional P2 test accounts in the temporary data directory.
5. Calls the six existing advisory AI endpoints:
   `/api/ai/category`, `/api/ai/priority`, `/api/ai/summary`,
   `/api/ai/duplicates`, `/api/ai/insights`, `/api/ai/campus-summary`.
6. Verifies `aiAvailable:true`, `advisory:true`, non-empty replies, `analysisId`,
   prompt bounds, stored AI history and `OK` lines in `ai_log.txt`.
7. Verifies that AI advice did not change the administrator-set `HIGH` priority and
   that analyses survive a restart.
8. Verifies that no real-key pattern is present in tracked files.
9. Stops the server and deletes the temporary config/data copy.

## 4. Evidence

The redacted result is written to:

```text
docs/evidence/P8_real_ai_output.txt
```

Possible final results:

- `FINAL RESULT: PASS` — real-provider success verified.
- `FINAL RESULT: BLOCKED` — local `config.txt` is missing or still a placeholder/mock.
- `FINAL RESULT: FAIL` — the provider or application did not satisfy a check.

A blocked result is honest evidence that the test was not run; it is not a claimed pass.
The P5 mock-success evidence remains the authoritative local success-path proof for the
local mock path. On 2026-11-28 the runbook produced `FINAL RESULT: PASS` (21/21 checks)
with a local free-tier Gemini key; the key was never printed or committed. The user then
explicitly approved Gemini free tier and `gemini-3.5-flash-lite` as the selected
provider/model in D-06.

## 5. Provider response formats

`AIHelper` is the only class that opens an `HttpURLConnection`. It still builds and parses
JSON with `String` methods only. Reply extraction tries `text`, flat or nested `content`,
`output`, `choices`, and raw text. A typical OpenAI-compatible response with
`choices[0].message.content` is therefore handled without any JSON library.

If a provider returns an unsupported shape, the app safely logs `FALLBACK` and continues;
that is a failed real-provider verification, not an application crash.

## 6. Scope boundary

This runbook covers only real-provider AI success testing. Per the user's 2026-11-28
instruction, the submission ZIP, FOP report, video, Q7 details and Q9 platform are not
part of this P8 work.
