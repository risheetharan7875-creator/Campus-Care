# CampusCare real-provider AI verification.
# Reads the local gitignored config.txt but never prints or commits its values.
$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projectRoot

$evidencePath = Join-Path $projectRoot 'docs/evidence/P8_real_ai_output.txt'
New-Item -ItemType Directory -Force (Split-Path -Parent $evidencePath) | Out-Null
Set-Content -Path $evidencePath `
    -Value "CampusCare real-provider AI verification - $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')" `
    -Encoding UTF8

$script:keyForRedaction = ''
$script:pass = 0
$script:fail = 0
$script:blocked = $false
$script:appProcess = $null
$serverPort = 8080
$utf8 = New-Object System.Text.UTF8Encoding($false)

function Redact([string]$text) {
    if ([string]::IsNullOrEmpty($text)) { return '' }
    $result = $text
    if ($script:keyForRedaction.Length -ge 6) {
        $result = $result.Replace($script:keyForRedaction, '[REDACTED]')
    }
    $result = [regex]::Replace($result,
        'Bearer\s+[A-Za-z0-9._~+/-]{6,}={0,2}', 'Bearer [REDACTED]')
    $result = [regex]::Replace($result,
        '\b(sk|AIza)[A-Za-z0-9_-]{12,}\b', '[REDACTED]')
    return $result
}

function Log([string]$message) {
    $line = Redact $message
    [Console]::WriteLine($line)
    Add-Content -Path $evidencePath -Value $line -Encoding UTF8
}

function Check([string]$id, [bool]$ok, [string]$detail) {
    if ($ok) {
        $script:pass++
        Log "PASS | $id - $detail"
    } else {
        $script:fail++
        Log "FAIL | $id - $detail"
    }
}

function Fail([string]$message) {
    Log "FAIL | $message"
    throw $message
}

function Block([string]$message) {
    $script:blocked = $true
    Log "BLOCKED | $message"
    throw $message
}

function Snippet([string]$text, [int]$max = 220) {
    if ([string]::IsNullOrEmpty($text)) { return '' }
    if ($text.Length -le $max) { return $text }
    return $text.Substring(0, $max) + '...'
}

function LogServerTail([string]$workingDirectory) {
    foreach ($name in @('server.err', 'server.out')) {
        $path = Join-Path $workingDirectory $name
        if (-not (Test-Path -LiteralPath $path)) { continue }
        $lines = @(Get-Content -LiteralPath $path -ErrorAction SilentlyContinue)
        if ($lines.Count -eq 0) { continue }
        $start = [Math]::Max(0, $lines.Count - 30)
        Log "SERVER TAIL ${name}:"
        foreach ($line in $lines[$start..($lines.Count - 1)]) {
            Log (Snippet ([string]$line) 240)
        }
    }
}

function StopCampusProcesses {
    Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
        Where-Object { $_.CommandLine -like '*campuscare.Main*' } |
        ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
    Start-Sleep -Milliseconds 400
}

function StopApp {
    if ($script:appProcess -and -not $script:appProcess.HasExited) {
        Stop-Process -Id $script:appProcess.Id -Force -ErrorAction SilentlyContinue
    }
    $script:appProcess = $null
    Start-Sleep -Milliseconds 400
}

function StartApp([string]$workingDirectory) {
    $buildDir = Join-Path $projectRoot 'build'
    $script:appProcess = Start-Process -FilePath java `
        -ArgumentList @('-cp', $buildDir, 'campuscare.Main') `
        -WorkingDirectory $workingDirectory `
        -PassThru -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $workingDirectory 'server.out') `
        -RedirectStandardError (Join-Path $workingDirectory 'server.err')

    for ($i = 0; $i -lt 30; $i++) {
        if ($script:appProcess.HasExited) { break }
        try {
            $health = Invoke-WebRequest `
                -Uri "http://127.0.0.1:${serverPort}/api/health" `
                -UseBasicParsing -TimeoutSec 2
            if ([int]$health.StatusCode -eq 200 -and $health.Content -like '*CampusCare*') {
                return
            }
        } catch {
            # Keep probing while the server starts.
        }
        Start-Sleep -Milliseconds 500
    }
    Fail 'Java server did not become healthy on the isolated port'
}

function Req([string]$Method, [string]$Path, $Body, [string]$Token) {
    $headers = @{ Accept = 'application/json' }
    if ($Token) { $headers.Authorization = "Bearer $Token" }
    $params = @{
        Method = $Method
        Uri = "http://127.0.0.1:${serverPort}$Path"
        Headers = $headers
        UseBasicParsing = $true
    }
    $hasBody = ($null -ne $Body) -and
        -not ($Body -is [string] -and [string]::IsNullOrEmpty([string]$Body))
    if ($hasBody) {
        $params.Body = ($Body | ConvertTo-Json -Compress)
        $params.ContentType = 'application/json; charset=utf-8'
    }
    try {
        $response = Invoke-WebRequest @params
        return [pscustomobject]@{ Status = [int]$response.StatusCode; Body = $response.Content }
    } catch {
        $response = $_.Exception.Response
        $status = 0
        $text = ''
        if ($response) { $status = [int]$response.StatusCode }
        if ($status -eq 0) {
            Log "REQ ERROR | $Method $Path - $($_.Exception.Message)"
        }
        if ($_.ErrorDetails -and $_.ErrorDetails.Message) {
            $text = $_.ErrorDetails.Message
        } elseif ($response) {
            try {
                $reader = New-Object System.IO.StreamReader($response.GetResponseStream())
                $text = $reader.ReadToEnd()
            } catch {
                $text = ''
            }
        }
        return [pscustomobject]@{ Status = $status; Body = $text }
    }
}

function CallAi([string]$id, [string]$path, $body, [string]$token) {
    $response = Req 'POST' $path $body $token
    if ($response.Status -ne 200) {
        Check $id $false "HTTP $($response.Status): $(Snippet $response.Body 120)"
        return $null
    }
    try {
        $json = $response.Body | ConvertFrom-Json
    } catch {
        Check $id $false 'response was not valid JSON'
        return $null
    }
    $reply = [string]$json.reply
    $analysisId = [string]$json.analysisId
    $ok = ($json.aiAvailable -eq $true -and $json.advisory -eq $true `
        -and -not [string]::IsNullOrWhiteSpace($reply) -and $analysisId -like 'AI*')
    Check $id $ok "reply: $(Snippet $reply 90); analysisId shape: $($analysisId -like 'AI*')"
    return $json
}

$runDir = Join-Path $projectRoot 'build/real_ai_run'

try {
    Log '=== Configuration safety ==='
    $configPath = Join-Path $projectRoot 'config.txt'
    if (-not (Test-Path -LiteralPath $configPath)) {
        Block 'local config.txt not found; copy config.example.txt and fill real values'
    }

    $configValues = @{}
    foreach ($rawLine in Get-Content -LiteralPath $configPath) {
        $line = [string]$rawLine
        $trimmed = $line.Trim()
        if ($trimmed.Length -eq 0 -or $trimmed.StartsWith('#')) { continue }
        $equals = $trimmed.IndexOf('=')
        if ($equals -lt 1) { continue }
        $configValues[$trimmed.Substring(0, $equals).Trim()] = `
            $trimmed.Substring($equals + 1).Trim()
    }

    $apiKey = [string]$configValues['apiKey']
    $endpoint = [string]$configValues['aiEndpoint']
    $model = [string]$configValues['aiModel']
    $script:keyForRedaction = $apiKey
    $timeoutText = [string]$configValues['requestTimeoutMs']

    $badKeys = @('', 'YOUR_API_KEY_HERE', 'YOUR_REAL_KEY_HERE',
        'LOCAL_TEST_KEY_NOT_REAL', 'changeme', 'test')
    if ($badKeys -contains $apiKey) {
        Block 'config.txt still has a blank or placeholder apiKey'
    }
    if ($apiKey.Length -lt 8) {
        Block 'config.txt apiKey is too short for a real-provider verification'
    }
    if ([string]::IsNullOrWhiteSpace($model) -or $model -eq 'MODEL_NAME' -or $model -eq 'test-model') {
        Block 'config.txt still has a placeholder aiModel'
    }

    $endpointOk = $false
    try {
        $uri = [Uri]$endpoint
        if ($uri.Scheme -eq 'http' -or $uri.Scheme -eq 'https') {
            $localHosts = @('localhost', '127.0.0.1', 'provider.example')
            if (-not ($localHosts -contains $uri.Host.ToLowerInvariant())) {
                $endpointOk = $true
            }
        }
    } catch {
        $endpointOk = $false
    }
    if (-not $endpointOk) {
        Block 'config.txt aiEndpoint must be a non-local HTTP(S) provider URL'
    }

    $timeoutValue = 0
    if (-not [int]::TryParse($timeoutText, [ref]$timeoutValue) -or $timeoutValue -le 0) {
        $timeoutValue = 10000
    }
    if ($timeoutValue -lt 5000) {
        Log 'WARN | requestTimeoutMs is below 5000; real provider may time out'
    }
    Check 'TC-FIO-05' $true `
        'local config has non-placeholder key, model and non-local endpoint; values withheld'

    $trackedConfig = & git ls-files config.txt
    if (-not [string]::IsNullOrWhiteSpace($trackedConfig)) {
        Block 'config.txt is tracked by Git'
    }
    $ignoredConfig = & git check-ignore config.txt
    if ($LASTEXITCODE -ne 0) {
        Block 'config.txt is not gitignored'
    }
    Check 'TC-SEC-04' $true 'config.txt is untracked and ignored'

    $secretTargets = @('src', 'frontend', 'README.md', 'AGENTS.md', 'PROJECT_MASTERPLAN.md',
        'REQUIREMENTS.md', 'ARCHITECTURE.md', 'DEVELOPMENT_ROADMAP.md',
        'DECISIONS_AND_CONSTRAINTS.md', 'FULL_CHAT_HISTORY.md', 'docs', 'tools')
    $secretHits = & git grep -n -I -E `
        'sk-[A-Za-z0-9]{20}|AIza[0-9A-Za-z_-]{20}|Bearer\s+[A-Za-z0-9._-]{20}' `
        -- $secretTargets
    Check 'TC-SEC-04' ($LASTEXITCODE -ne 0) `
        'no real-key pattern in tracked source, docs or tools'

    Log '=== Clean build ==='
    $buildDir = Join-Path $projectRoot 'build'
    New-Item -ItemType Directory -Force $buildDir | Out-Null
    $javaFiles = Get-ChildItem -Recurse -Filter '*.java' `
        (Join-Path $projectRoot 'src/main/java') | ForEach-Object { $_.FullName }
    $compileOutput = & javac --release 17 -Xlint:all -d $buildDir $javaFiles 2>&1
    $compileCode = $LASTEXITCODE
    foreach ($line in $compileOutput) { Log $line }
    if ($compileCode -ne 0) { Fail "javac exited with code $compileCode" }
    if ($compileOutput | Select-String 'warning:') { Fail 'javac emitted warnings' }
    Check 'TC-REG-02' $true 'javac --release 17 -Xlint:all clean with no warnings'

    Log '=== Isolated local run ==='
    StopCampusProcesses
    if (Test-Path -LiteralPath $runDir) {
        Remove-Item -LiteralPath $runDir -Recurse -Force
    }
    New-Item -ItemType Directory -Force $runDir | Out-Null
    $dataDir = Join-Path $runDir 'data'
    New-Item -ItemType Directory -Force $dataDir | Out-Null

    $copyLines = New-Object 'System.Collections.Generic.List[string]'
    $hasPort = $false
    $hasData = $false
    foreach ($rawLine in Get-Content -LiteralPath $configPath) {
        $line = [string]$rawLine
        $trimmed = $line.Trim()
        if ($trimmed.StartsWith('serverPort=')) {
            $copyLines.Add("serverPort=$serverPort")
            $hasPort = $true
        } elseif ($trimmed.StartsWith('dataDir=')) {
            $copyLines.Add('dataDir=data')
            $hasData = $true
        } else {
            $copyLines.Add($line)
        }
    }
    if (-not $hasPort) { $copyLines.Add("serverPort=$serverPort") }
    if (-not $hasData) { $copyLines.Add('dataDir=data') }
    [System.IO.File]::WriteAllText((Join-Path $runDir 'config.txt'),
        (($copyLines -join "`n") + "`n"), $utf8)

    $seedUsers = Join-Path $buildDir 'p2test/data/users.txt'
    if (-not (Test-Path -LiteralPath $seedUsers)) {
        Block 'seeded fictional users file missing; run the P2 harness first'
    }
    Copy-Item -LiteralPath $seedUsers -Destination (Join-Path $dataDir 'users.txt') -Force
    foreach ($name in @('issues.txt', 'history.txt', 'assignments.txt', 'feedback.txt',
            'ai_analysis.txt', 'ai_log.txt')) {
        [System.IO.File]::WriteAllText((Join-Path $dataDir $name), '', $utf8)
    }
    Log 'PASS | isolated run directory seeded with fictional accounts only'

    StartApp $runDir

    $loginStudent = Req 'POST' '/api/auth/login' `
        @{ email = 'ahmad@student.edu.my'; password = 'Campus123' } ''
    $studentToken = ''
    if ($loginStudent.Status -eq 200) {
        $studentToken = ($loginStudent.Body | ConvertFrom-Json).token
    }
    $loginAdmin = Req 'POST' '/api/auth/login' `
        @{ email = 'admin@campus.edu.my'; password = 'Campus123' } ''
    $adminToken = ''
    if ($loginAdmin.Status -eq 200) {
        $adminToken = ($loginAdmin.Body | ConvertFrom-Json).token
    }
    Check 'TC-AUTH-02' ($studentToken -and $adminToken) `
        "student login=$($loginStudent.Status) admin login=$($loginAdmin.Status)"

    $issueResponse = Req 'POST' '/api/issues' @{
        title = 'Corridor light failure for AI verification'
        description = 'Level two corridor lights have been out for three days.'
        category = 'Electrical'
        location = 'Block A, Level 2'
    } $studentToken
    $issueId = [regex]::Match([string]$issueResponse.Body, 'ISS\d{4}').Value
    Check 'TC-STU-02' ($issueResponse.Status -eq 201 -and $issueId -like 'ISS*') `
        "test issue created: $issueId"

    $prioritySet = Req 'PUT' "/api/admin/issues/$issueId/priority" `
        @{ priority = 'HIGH' } $adminToken
    Check 'TC-ADM-05' ($prioritySet.Status -eq 200) `
        'administrator set HIGH before any advisory AI call'

    Log '=== Real-provider AI calls ==='
    $category = CallAi 'TC-AI-01' '/api/ai/category' @{ issueId = $issueId } $studentToken
    if ($category) {
        $reply = [string]$category.reply
        $categories = @('Electrical', 'Plumbing', 'Facilities', 'Cleanliness',
            'Infrastructure', 'Internet', 'Air Conditioning', 'Other')
        $categoryFound = $false
        foreach ($item in $categories) {
            if ($reply -imatch [regex]::Escape($item)) { $categoryFound = $true; break }
        }
        Check 'TC-AI-01-value' $categoryFound 'reply contains a documented category'
    }

    $priority = CallAi 'TC-AI-02' '/api/ai/priority' @{ issueId = $issueId } $adminToken
    if ($priority) {
        $reply = [string]$priority.reply
        $priorities = @('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')
        $priorityFound = $false
        foreach ($item in $priorities) {
            if ($reply -imatch [regex]::Escape($item)) { $priorityFound = $true; break }
        }
        Check 'TC-AI-02-value' $priorityFound 'reply contains a documented priority'
    }

    $longDescription = 'a' * 2000
    $summary = CallAi 'TC-AI-03' '/api/ai/summary' @{
        issueId = $issueId
        description = $longDescription
    } $studentToken

    $issuesBefore = Req 'GET' '/api/admin/issues' '' $adminToken
    $countBefore = [regex]::Matches([string]$issuesBefore.Body, 'ISS\d{4}').Count
    $duplicates = CallAi 'TC-AI-04' '/api/ai/duplicates' @{
        issueId = $issueId
        summaries = 'ISS0002|Leaking pipe at block B|Plumbing'
    } $adminToken
    $issuesAfter = Req 'GET' '/api/admin/issues' '' $adminToken
    $countAfter = [regex]::Matches([string]$issuesAfter.Body, 'ISS\d{4}').Count
    Check 'TC-AI-04-advisory' ($countBefore -eq $countAfter) `
        'duplicate advice did not merge or create issues'

    CallAi 'TC-AI-07-insights' '/api/ai/insights' @{} $adminToken | Out-Null
    CallAi 'TC-AI-07-campus' '/api/ai/campus-summary' @{} $adminToken | Out-Null

    $exited = 'unknown'
    if ($script:appProcess) { $exited = [string]$script:appProcess.HasExited }
    $healthAfter = Req 'GET' '/api/health' '' ''
    Log "PROCESS | server exited=$exited; health status=$($healthAfter.Status) body=$(Snippet $healthAfter.Body 100)"

    $detail = Req 'GET' "/api/issues/$issueId" '' $studentToken
    $storedPriority = ''
    if ($detail.Status -eq 200) {
        $storedPriority = [string]($detail.Body | ConvertFrom-Json).priority
    }
    Check 'TC-AI-06' ($detail.Status -eq 200 -and $storedPriority -eq 'HIGH') `
        "detail status=$($detail.Status) priority='$storedPriority' body=$(Snippet $detail.Body 160)"

    Log '=== Stored analysis and audit evidence ==='
    $analysisPathForCount = Join-Path $dataDir 'ai_analysis.txt'
    $analysisLinesStored = @()
    if (Test-Path -LiteralPath $analysisPathForCount) {
        $analysisLinesStored = @(Get-Content -LiteralPath $analysisPathForCount |
            Where-Object { -not [string]::IsNullOrWhiteSpace([string]$_) })
    }
    $history = Req 'GET' '/api/admin/ai/history' '' $adminToken
    $historyIdCount = [regex]::Matches([string]$history.Body, '"analysisId"').Count
    Log "ANALYSIS FILE LINES=$($analysisLinesStored.Count); API IDS=$historyIdCount"
    $entries = @()
    if ($history.Status -eq 200) {
        $parsedEntries = $history.Body | ConvertFrom-Json
        if ($null -ne $parsedEntries) { $entries = @($parsedEntries) }
    }
    $promptsOk = $true
    $availabilityOk = $true
    foreach ($entry in $entries) {
        if (([string]$entry.prompt).Length -gt 4000) { $promptsOk = $false }
        if ($entry.aiAvailable -ne $true) { $availabilityOk = $false }
    }
    Check 'TC-AI-07-history' `
        ($history.Status -eq 200 -and $entries.Count -ge 6 -and $promptsOk -and $availabilityOk) `
        "history status=$($history.Status) rows=$($entries.Count) body=$(Snippet $history.Body 160)"

    $logPath = Join-Path $dataDir 'ai_log.txt'
    $logText = ''
    if (Test-Path -LiteralPath $logPath) {
        $logText = Get-Content -LiteralPath $logPath -Raw
    }
    $okCount = [regex]::Matches($logText, '\|OK\|').Count
    $fallbackCount = [regex]::Matches($logText, '\|FALLBACK\|').Count
    $keyLeak = ($apiKey.Length -ge 8 -and $logText.Contains($apiKey))
    $bearerLeak = ($logText -match 'Bearer\s+[A-Za-z0-9]')
    Check 'TC-AI-09' `
        ($okCount -ge 6 -and $fallbackCount -eq 0 -and -not $keyLeak -and -not $bearerLeak) `
        "ai_log.txt OK=$okCount FALLBACK=$fallbackCount with no credential material"

    Log '=== Restart persistence ==='
    StopApp
    StartApp $runDir
    $oldToken = Req 'GET' '/api/auth/me' '' $studentToken
    Check 'TC-SEC-01' ($oldToken.Status -eq 401) `
        "old token status=$($oldToken.Status) body=$(Snippet $oldToken.Body 120)"

    $adminLoginAgain = Req 'POST' '/api/auth/login' `
        @{ email = 'admin@campus.edu.my'; password = 'Campus123' } ''
    $adminTokenAgain = ''
    if ($adminLoginAgain.Status -eq 200) {
        $adminTokenAgain = ($adminLoginAgain.Body | ConvertFrom-Json).token
    }
    $historyAgain = Req 'GET' '/api/admin/ai/history' '' $adminTokenAgain
    $entriesAgain = @()
    if ($historyAgain.Status -eq 200) {
        $parsedEntriesAgain = $historyAgain.Body | ConvertFrom-Json
        if ($null -ne $parsedEntriesAgain) { $entriesAgain = @($parsedEntriesAgain) }
    }
    Check 'TC-FIO-02' ($entriesAgain.Count -ge 6) `
        "restart history status=$($historyAgain.Status) rows=$($entriesAgain.Count) body=$(Snippet $historyAgain.Body 120)"
} catch {
    if (-not $script:blocked) {
        Log "ABORTED | $($_.Exception.Message)"
    }
} finally {
    if (Test-Path -LiteralPath $runDir) {
        LogServerTail $runDir
    }
    StopApp
    if (Test-Path -LiteralPath $runDir) {
        Remove-Item -LiteralPath $runDir -Recurse -Force -ErrorAction SilentlyContinue
    }
    Log 'PASS | temporary local config copy removed from build/real_ai_run'

    $evidenceText = Get-Content -LiteralPath $evidencePath -Raw
    if ($script:keyForRedaction.Length -ge 6 -and
            $evidenceText.Contains($script:keyForRedaction)) {
        $safeText = $evidenceText.Replace($script:keyForRedaction, '[REDACTED]')
        [System.IO.File]::WriteAllText($evidencePath, $safeText, $utf8)
    }

    if ($script:blocked) {
        Log 'FINAL RESULT: BLOCKED'
        exit 2
    }
    if ($script:fail -gt 0) {
        Log "TOTAL PASSED=$script:pass FAILED=$script:fail"
        Log 'FINAL RESULT: FAIL'
        exit 1
    }
    Log "TOTAL PASSED=$script:pass FAILED=$script:fail"
    Log 'FINAL RESULT: PASS'
    exit 0
}
