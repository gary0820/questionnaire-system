# 真实执行停止脚本，仅替换进程边界；不会停止本机任何进程。
$ErrorActionPreference = 'Stop'
$fixture = Join-Path (Split-Path $PSScriptRoot -Parent) ('logs/process-test-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path (Join-Path $fixture 'scripts'), (Join-Path $fixture 'logs/backend') -Force | Out-Null
Copy-Item (Join-Path $PSScriptRoot 'dev-down.ps1') (Join-Path $fixture 'scripts/dev-down.ps1')
$jar = Join-Path $fixture 'server/test.jar'
$start = [datetime]::UtcNow
$state = @{ Stopped = 0; CommandLine = "java -jar `"$jar`"" }
function Get-Process { param($Id, $ErrorAction) return @{ ProcessName = 'java'; StartTime = $start } }
function Get-CimInstance { param($ClassName, $Filter) return @{ CommandLine = $state.CommandLine } }
function Stop-Process { param($InputObject, [switch]$Force) $state.Stopped++ }
try {
    $record = @{ Id = 12345; Jar = $jar; StartTime = $start.ToString('o') }
    foreach ($scenario in @('valid', 'reused-pid', 'foreign-jar', 'legacy')) {
        $state = @{ Stopped = 0; CommandLine = "java -jar `"$jar`"" }
        $current = $record.Clone()
        if ($scenario -eq 'reused-pid') { $current.StartTime = $start.AddSeconds(-1).ToString('o') }
        if ($scenario -eq 'foreign-jar') { $state.CommandLine = 'java -jar C:\another-project\app.jar' }
        if ($scenario -eq 'legacy') { $current = 12345 }
        @{ gateway = $current } | ConvertTo-Json -Depth 4 | Set-Content (Join-Path $fixture 'logs/backend/pids.json')
        & (Join-Path $fixture 'scripts/dev-down.ps1')
        $expected = if ($scenario -eq 'valid') { 1 } else { 0 }
        if ($state.Stopped -ne $expected) { throw "FAIL: $scenario" }
    }
    Write-Host 'PASS: 4 项进程停止身份检查'
} finally {
    $resolved = [IO.Path]::GetFullPath($fixture)
    $allowed = [IO.Path]::GetFullPath((Join-Path (Split-Path $PSScriptRoot -Parent) 'logs')).TrimEnd('\') + '\'
    if (-not $resolved.StartsWith($allowed, [StringComparison]::OrdinalIgnoreCase)) { throw '测试清理路径越界。' }
    Remove-Item -LiteralPath $resolved -Recurse -Force
}
