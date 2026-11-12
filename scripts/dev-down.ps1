# ============================================================
# 停止 dev-up.ps1 起的 5 个后端服务
#
#   .\scripts\dev-down.ps1            只停服务
#   .\scripts\dev-down.ps1 -Infra     连 MySQL / Redis / RabbitMQ 容器一起停（数据保留）
# ============================================================
[CmdletBinding()]
param(
    [switch]$Infra
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$pidFile = Join-Path $repo 'logs\backend\pids.json'

if (Test-Path $pidFile) {
    $pids = Get-Content $pidFile -Raw | ConvertFrom-Json
    # 网关最先停，避免它继续把请求转发给正在关闭的下游
    $entries = @($pids.PSObject.Properties)
    $ordered = @($entries | Where-Object { $_.Name -eq 'gateway' }) +
               @($entries | Where-Object { $_.Name -ne 'gateway' })
    foreach ($entry in $ordered) {
        $record = $entry.Value
        if (-not $record.Id -or -not $record.Jar -or -not $record.StartTime) {
            Write-Warning "跳过旧格式记录 $($entry.Name)：无法确认进程身份，请手工检查。"
            continue
        }
        $proc = Get-Process -Id $record.Id -ErrorAction SilentlyContinue
        if ($proc) {
            $command = Get-CimInstance Win32_Process -Filter "ProcessId=$($record.Id)"
            $workspace = [IO.Path]::GetFullPath($repo).TrimEnd('\') + '\'
            $jar = [IO.Path]::GetFullPath($record.Jar)
            if (-not $jar.StartsWith($workspace, [StringComparison]::OrdinalIgnoreCase) -or
                $proc.ProcessName -ne 'java' -or
                $proc.StartTime.ToUniversalTime() -ne ([datetime]$record.StartTime).ToUniversalTime() -or
                -not $command.CommandLine -or
                $command.CommandLine.IndexOf($jar, [StringComparison]::OrdinalIgnoreCase) -lt 0) {
                Write-Warning "跳过 $($entry.Name)：PID 身份与记录不一致。"
                continue
            }
            Stop-Process -InputObject $proc -Force
            Write-Host "已停止 $($entry.Name)（PID $($record.Id)）"
        } else {
            Write-Host "$($entry.Name)（PID $($entry.Value)）已经不在运行"
        }
    }
    Remove-Item $pidFile -Force
} else {
    Write-Host '没有找到 logs\backend\pids.json，说明不是 dev-up.ps1 起的（或者已经停过）。'
}

if ($Infra) {
    $composeFile = Join-Path $repo 'docker\docker-compose.yml'
    if (Get-Command docker -ErrorAction SilentlyContinue) {
        Write-Host '停止中间件容器（数据卷保留）...'
        docker compose -f $composeFile --profile local-infra stop
        if ($LASTEXITCODE -ne 0) { throw '停止中间件失败。' }
    } else {
        Write-Warning '找不到 docker，跳过中间件停止。'
    }
}
