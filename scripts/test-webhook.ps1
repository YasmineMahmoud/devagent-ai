# Local development only. Start the application with the same environment variables.
$ErrorActionPreference = 'Stop'
foreach ($name in @('GITHUB_WEBHOOK_SECRET', 'GITHUB_REPOSITORY_OWNER', 'GITHUB_REPOSITORY_NAME')) {
    if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name))) {
        throw "Set $name before running this script."
    }
}

$body = @{
    action = 'labeled'
    repository = @{ full_name = "$($env:GITHUB_REPOSITORY_OWNER)/$($env:GITHUB_REPOSITORY_NAME)" }
    label = @{ name = 'ai-ready' }
    issue = @{ number = 1; state = 'open' }
} | ConvertTo-Json -Depth 5 -Compress
$bytes = [Text.Encoding]::UTF8.GetBytes($body)
$hmac = New-Object System.Security.Cryptography.HMACSHA256
try {
    $hmac.Key = [Text.Encoding]::UTF8.GetBytes($env:GITHUB_WEBHOOK_SECRET)
    $signature = 'sha256=' + ([BitConverter]::ToString($hmac.ComputeHash($bytes))).Replace('-', '').ToLowerInvariant()
} finally {
    $hmac.Dispose()
}

$headers = @{
    'X-GitHub-Event' = 'issues'
    'X-GitHub-Delivery' = [Guid]::NewGuid().ToString()
    'X-Hub-Signature-256' = $signature
}
foreach ($attempt in 1..2) {
    $response = Invoke-WebRequest -UseBasicParsing -Method Post -Uri 'http://localhost:8081/webhook/github' -ContentType 'application/json' -Headers $headers -Body $bytes
    Write-Host "Request ${attempt}: HTTP $($response.StatusCode) $($response.Content)"
}
