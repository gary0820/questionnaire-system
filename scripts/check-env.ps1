# ============================================================
# 本地环境体检：跑项目之前先跑它，缺什么会直接告诉你
#
#   .\scripts\check-env.ps1
#
# 只读检查，不改任何东西。
# ============================================================
[CmdletBinding()]
param(
    [ValidateSet('127.0.0.1', 'localhost', '172.20.0.116')]
    [string]$DbHost = $(if ($env:DB_HOST) { $env:DB_HOST } else { '172.20.0.116' })
)

$ErrorActionPreference = 'Continue'
$repo = Split-Path -Parent $PSScriptRoot
$ok = 0
$bad = 0

function Pass($msg) { Write-Host ('  [OK]   ' + $msg) -ForegroundColor Green; $script:ok++ }
function Fail($msg, $hint) {
    Write-Host ('  [MISS] ' + $msg) -ForegroundColor Red
    if ($hint) { Write-Host ('         → ' + $hint) -ForegroundColor Yellow }
    $script:bad++
}
function Warn($msg, $hint) {
    Write-Host ('  [WARN] ' + $msg) -ForegroundColor Yellow
    if ($hint) {
        Write-Host ('         → ' + $hint) -ForegroundColor Yellow
    }
}

# 新开的终端才有新的 PATH；这里顺手把工具链目录补上，避免刚装完就误报
$tools = Join-Path $env:USERPROFILE '.tools'
foreach ($p in @((Join-Path $tools 'jdk21\bin'), (Join-Path $tools 'maven39\bin'), (Join-Path $tools 'node22'))) {
    if ((Test-Path $p) -and ($env:Path -notlike "*$p*")) { $env:Path = $p + ';' + $env:Path }
}

Write-Host ''
Write-Host '工具链' -ForegroundColor Cyan

# --- JDK ---
$java = Get-Command java -ErrorAction SilentlyContinue
if ($java) {
    $line = (& java -version 2>&1 | Select-Object -First 1) -as [string]
    $major = 0
    if ($line -match '"(\d+)') { $major = [int]$Matches[1] }
    if ($major -ge 21) { Pass "JDK $major  ($($java.Source))" }
    else { Fail "JDK $major（项目要求 21）" '装 JDK 21，或用 scripts\install-toolchain.ps1' }
} else {
    Fail '找不到 java' '先跑 .\scripts\install-toolchain.ps1，或新开一个终端'
}

# --- Node / npm ---
$node = Get-Command node -ErrorAction SilentlyContinue
if ($node) {
    $v = (& node -v) -as [string]
    $major = [int](($v -replace '^v', '') -split '\.')[0]
    if ($major -ge 18) { Pass "Node $v" } else { Fail "Node $v（Vue CLI 5 建议 18+）" '装 Node 22 LTS' }
} else {
    Fail '找不到 node' '跑 .\scripts\install-toolchain.ps1'
}

# --- Maven ---
$mvn = Get-Command mvn -ErrorAction SilentlyContinue
if ($mvn) {
    $line = (& mvn -v 2>&1 | Select-Object -First 1) -as [string]
    Pass "Maven ($line)"
} else {
    Warn '找不到 mvn（命令行构建用）' '用 IDEA 自带的 Maven 也行；想用 dev-up.ps1 -Build 就需要它'
}

Write-Host ''
Write-Host '依赖安装' -ForegroundColor Cyan

if (Test-Path (Join-Path $repo 'exam-web\node_modules')) { Pass 'exam-web 依赖已装' }
else { Fail 'exam-web 缺 node_modules' 'cd exam-web; npm ci --ignore-scripts' }

if (Test-Path (Join-Path $repo 'admin-web\node_modules')) { Pass 'admin-web 依赖已装' }
else { Fail 'admin-web 缺 node_modules' 'cd admin-web; npm ci --ignore-scripts' }

$jars = @(Get-ChildItem -Path (Join-Path $repo 'server') -Filter '*.jar' -Recurse -ErrorAction SilentlyContinue |
    Where-Object { $_.FullName -like '*\target\*' -and $_.Name -notlike '*.original' })
if ($jars.Count -ge 5) { Pass "后端 jar 已构建（$($jars.Count) 个）" }
else { Fail '后端还没打包' 'mvn -f server\pom.xml clean package -DskipTests，或 dev-up.ps1 -Build' }

Write-Host ''
Write-Host '容器与中间件' -ForegroundColor Cyan

$docker = Get-Command docker -ErrorAction SilentlyContinue
if (-not $docker) {
    Fail '找不到 docker' '装 Docker Desktop（需要管理员 + WSL2，装完要重启）'
} else {
    & docker info --format '{{.ServerVersion}}' 2>$null | Out-Null
    if ($LASTEXITCODE -eq 0) { Pass 'Docker 引擎在运行' }
    else { Fail 'Docker 装了但引擎没启动' '打开 Docker Desktop，等左下角变绿' }
}

$containers = @{
    'survey-redis'    = 'Redis 7'
    'survey-rabbitmq' = 'RabbitMQ 3.13'
    'survey-nacos'    = 'Nacos 2.5.1'
}
if ($DbHost -in @('127.0.0.1', 'localhost')) { $containers['survey-mysql'] = 'MySQL 8.4' }
if ($docker) {
    foreach ($name in $containers.Keys) {
        $state = (& docker inspect -f '{{.State.Status}}' $name 2>$null) -as [string]
        if ($state -eq 'running') { Pass "$($containers[$name]) 容器运行中" }
        else { Fail "$($containers[$name]) 容器没起" 'docker compose -f docker/docker-compose.yml --profile local-infra up -d（已有外部中间件时无需创建容器）' }
    }
}

Write-Host ''
Write-Host '端口' -ForegroundColor Cyan
foreach ($port in @(@($DbHost, 3306, 'MySQL'), @('127.0.0.1', 6380, 'Redis'),
    @('127.0.0.1', 5672, 'RabbitMQ'), @('127.0.0.1', 8848, 'Nacos HTTP'),
    @('127.0.0.1', 9848, 'Nacos gRPC'), @('127.0.0.1', 8190, '网关'))) {
    $inUse = $false
    try {
        $c = New-Object System.Net.Sockets.TcpClient
        $inUse = $c.ConnectAsync($port[0], $port[1]).Wait(400)
        $c.Dispose()
    } catch { }
    if ($inUse) { Pass "$($port[0]):$($port[1]) $($port[2]) 已监听" } else { Warn "$($port[0]):$($port[1]) $($port[2]) 未监听" '如果还没启动服务，属于正常' }
}

Write-Host ''
if ($bad -eq 0) {
    Write-Host "全部就绪（$ok 项通过）。下一步：.\scripts\dev-up.ps1" -ForegroundColor Green
} else {
    Write-Host "$bad 项待处理，$ok 项正常。按上面的 → 提示处理。" -ForegroundColor Yellow
}
