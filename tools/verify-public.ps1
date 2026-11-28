# CampusCare public HTTPS verification. Never prints secrets or tokens.
# Usage:
#   powershell -File tools/verify-public.ps1 -Hostname campuscare.example.com
# Optional admin checks (credentials supplied via environment, never as arguments):
#   $env:CAMPUSCARE_ADMIN_EMAIL = '...'
#   $env:CAMPUSCARE_ADMIN_PASSWORD = '...'
param(
    [Parameter(Mandatory = $true)]
    [string]$Hostname
)

$ErrorActionPreference = 'Stop'
$base = "https://$Hostname"
$script:pass = 0
$script:fail = 0
$testEmail = "publiccheck$(Get-Date -Format 'yyyyMMddHHmmss')@student.edu.my"
$testPassword = 'Campus123'

function Check([string]$id, [bool]$ok, [string]$detail) {
    if ($ok) { $script:pass++; "PASS | $id - $detail" }
    else { $script:fail++; "FAIL | $id - $detail" }
}

function Req([string]$method, [string]$path, $body, [string]$token) {
    $headers = @{ Accept = 'application/json' }
    if ($token) { $headers.Authorization = "Bearer $token" }
    $p = @{ Method = $method; Uri = "$base$path"; Headers = $headers; UseBasicParsing = $true; TimeoutSec = 20 }
    if ($null -ne $body -and $body -ne '') {
        $p.Body = ($body | ConvertTo-Json -Compress)
        $p.ContentType = 'application/json; charset=utf-8'
    }
    try {
        $r = Invoke-WebRequest @p
        return [pscustomobject]@{ Status = [int]$r.StatusCode; Body = [string]$r.Content; Headers = $r.Headers }
    } catch {
        $st = 0; $tx = ''; $hd = @{}
        if ($_.Exception.Response) {
            $st = [int]$_.Exception.Response.StatusCode
            $hd = $_.Exception.Response.Headers
        }
        if ($_.ErrorDetails -and $_.ErrorDetails.Message) { $tx = $_.ErrorDetails.Message }
        return [pscustomobject]@{ Status = $st; Body = [string]$tx; Headers = $hd }
    }
}

"=== Public HTTPS and edge headers ==="
$health = Req 'GET' '/api/health' '' ''
Check 'PUB-01' ($health.Status -eq 200 -and $health.Body.Contains('OK')) `
    "HTTPS health endpoint returned $($health.Status)"
$hdrs = $health.Headers
$hasHsts = $hdrs -and ($hdrs['Strict-Transport-Security'] -or $hdrs['strict-transport-security'])
$hasNosniff = $hdrs -and ($hdrs['X-Content-Type-Options'] -or $hdrs['x-content-type-options'])
$hasReferrer = $hdrs -and ($hdrs['Referrer-Policy'] -or $hdrs['referrer-policy'])
Check 'PUB-02' ($hasHsts -and $hasNosniff -and $hasReferrer) `
    'HSTS, nosniff and Referrer-Policy headers present'

$root = Req 'GET' '/' '' ''
Check 'PUB-03' ($root.Status -eq 200 -and $root.Body.Contains('<html')) `
    "static GUI served over HTTPS ($($root.Status))"

$client = New-Object System.Net.Sockets.TcpClient
try {
    $iar = $client.BeginConnect($Hostname, 8080, $null, $null)
    $open = $iar.AsyncWaitHandle.WaitOne(3000, $false)
    if ($open) { $client.EndConnect($iar) }
    Check 'PUB-04' (-not $open) 'Java port 8080 is not publicly reachable'
} catch {
    Check 'PUB-04' $true 'Java port 8080 is not publicly reachable'
} finally {
    $client.Close()
}

"=== Public student journey with a freshly registered fictional account ==="
$reg = Req 'POST' '/api/auth/register' @{
    fullName = 'Public Check Student'; email = $testEmail; password = $testPassword
    confirmPassword = $testPassword; matricNumber = 'PUB' + (Get-Date -Format 'HHmmss')
    residentialCollege = 'Public Check College'
} ''
Check 'PUB-05' ($reg.Status -eq 201) "registration on public host returned $($reg.Status)"
$login = Req 'POST' '/api/auth/login' @{ email = $testEmail; password = $testPassword } ''
$token = ''
if ($login.Status -eq 200) { $token = ($login.Body | ConvertFrom-Json).token }
Check 'PUB-06' ($login.Status -eq 200 -and $token) 'login returned a session token'
if ($token) {
    $issue = Req 'POST' '/api/issues' @{
        title = 'Public verification drain'; description = 'Fictional issue used for public verification.'
        category = 'Plumbing'; location = 'Public check block'
    } $token
    $issueId = ''
    if ($issue.Status -eq 201) { $issueId = ($issue.Body | ConvertFrom-Json).issueId }
    Check 'PUB-07' ($issue.Status -eq 201 -and $issueId) "issue submitted ($($issue.Status))"
    $mine = Req 'GET' '/api/issues/mine' '' $token
    Check 'PUB-08' ($mine.Status -eq 200 -and $mine.Body.Contains($issueId)) `
        'submitted issue appears in the owner list'
    $ai = Req 'POST' '/api/ai/summary' @{ issueId = $issueId } $token
    $aiOk = $false
    if ($ai.Status -eq 200) { $aiOk = $ai.Body.Contains('"aiAvailable"') -and $ai.Body.Contains('advisory') }
    Check 'PUB-09' $aiOk "AI endpoint returned an advisory response ($($ai.Status))"
}

"=== Optional administrator checks (env credentials only) ==="
$adminEmail = $env:CAMPUSCARE_ADMIN_EMAIL
$adminPassword = $env:CAMPUSCARE_ADMIN_PASSWORD
if ($adminEmail -and $adminPassword) {
    $admin = Req 'POST' '/api/auth/login' @{ email = $adminEmail; password = $adminPassword } ''
    $adminToken = ''
    if ($admin.Status -eq 200) { $adminToken = ($admin.Body | ConvertFrom-Json).token }
    Check 'PUB-10' ($admin.Status -eq 200) 'administrator login succeeded'
    if ($adminToken -and $issueId) {
        $status = Req 'PUT' "/api/admin/issues/$issueId/status" @{ status = 'UNDER_REVIEW'; note = 'Public check' } $adminToken
        Check 'PUB-11' ($status.Status -eq 200) "admin status change returned $($status.Status)"
        $priority = Req 'PUT' "/api/admin/issues/$issueId/priority" @{ priority = 'HIGH'; note = 'Public check' } $adminToken
        Check 'PUB-12' ($priority.Status -eq 200) "admin priority change returned $($priority.Status)"
        $report = Req 'POST' '/api/admin/reports' @{ reportType = 'issues' } $adminToken
        Check 'PUB-13' ($report.Status -eq 201) "public report generation returned $($report.Status)"
    }
} else {
    "SKIP | PUB-10..13 - set CAMPUSCARE_ADMIN_EMAIL and CAMPUSCARE_ADMIN_PASSWORD in the environment to run admin checks"
}

"=== Secret leak check ==="
$leak = $false
foreach ($body in @($health.Body, $root.Body, $mine.Body, $ai.Body)) {
    if ($body -match 'AIza[0-9A-Za-z_-]{12,}|sk-[A-Za-z0-9]{20,}') { $leak = $true }
}
Check 'PUB-14' (-not $leak) 'no provider key pattern appeared in public responses'

"TOTAL PASSED=$script:pass FAILED=$script:fail"
if ($script:fail -eq 0) { 'FINAL RESULT: PASS' } else { 'FINAL RESULT: FAIL' }
