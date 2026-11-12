# ============================================================
# 本地一键起后端（Windows / PowerShell 7）
#
#   .\scripts\dev-up.ps1                     中间件 + Nacos + 发布配置 + 5 个服务
#   .\scripts\dev-up.ps1 -Build              先 mvn package 再起
#   .\scripts\dev-up.ps1 -SkipInfra          中间件已经起着（或你自己起好了）
#   .\scripts\dev-up.ps1 -DbHost 127.0.0.1   使用本机 MySQL（默认 172.20.0.116）
#   .\scripts\dev-up.ps1 -NacosHome D:\nacos 改用本机解压的 Nacos（默认用 docker 里那个）
#
# 密码来源（不传参就按这个顺序取）：
#   Nacos     -NacosPassword  >  $env:NACOS_PASSWORD  >  highway123（与 application.yml 默认值一致）
#   MySQL     -DbPassword     >  $env:DB_PASSWORD     >  zhanshen0019（docker-compose 的默认值）
#
# 日志在 logs/backend/<服务名>.log（已被 .gitignore 忽略），PID 记在 logs/backend/pids.json，
# 停止用 .\scripts\dev-down.ps1
# ============================================================
[CmdletBinding()]
param(
    [switch]$SkipInfra,
    [switch]$SkipPublish,
    [switch]$Build,
    [string]$NacosHome,
    [string]$NacosAddr = $(if ($env:NACOS_ADDR) { $env:NACOS_ADDR } else { '127.0.0.1:8848' }),
    [string]$NacosUsername = $(if ($env:NACOS_USERNAME) { $env:NACOS_USERNAME } else { 'nacos' }),
    [string]$NacosPassword = $(if ($env:NACOS_PASSWORD) { $env:NACOS_PASSWORD } else { 'highway123' }),
    [ValidateSet('127.0.0.1', 'localhost', '172.20.0.116')]
    [string]$DbHost = $(if ($env:DB_HOST) { $env:DB_HOST } else { '172.20.0.116' }),
    [string]$DbUser = $(if ($env:DB_USER) { $env:DB_USER } else { 'root' }),
    [string]$DbPassword = $(if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { 'zhanshen0019' })
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot 'local-dev.ps1')
Assert-LocalDevEnvironment -NacosAddr $NacosAddr
$localDb = $DbHost -in @('127.0.0.1', 'localhost')
# 本机容器使用 3306；远程开发库不启动或依赖本机 MySQL 容器。
if ($localDb -and $env:MYSQL_PORT -and $env:MYSQL_PORT -ne '3306') { throw '本机 MySQL 要求 MYSQL_PORT=3306。' }
if ($localDb -and -not $SkipInfra -and $DbUser -ne 'root') { throw '自动创建的 MySQL 使用 root；其他用户请先自行建好并使用 -SkipInfra。' }
$nacosHttpPort = [int]($NacosAddr.Split(':')[1])
if (-not $SkipInfra -and (($env:NACOS_HTTP_PORT -and [int]$env:NACOS_HTTP_PORT -ne $nacosHttpPort) -or
    ($env:NACOS_GRPC_PORT -and [int]$env:NACOS_GRPC_PORT -ne ($nacosHttpPort + 1000)))) {
    throw 'Nacos 容器端口必须与 -NacosAddr 一致，gRPC 端口必须是 HTTP 端口 + 1000。'
}
$childEnvironment = @{
    SPRING_PROFILES_ACTIVE = 'dev'; NACOS_NAMESPACE = 'survey-dev'; NACOS_GROUP = 'survey'
    NACOS_ADDR = $NacosAddr; NACOS_USERNAME = $NacosUsername; NACOS_PASSWORD = $NacosPassword
    DB_HOST = $DbHost; DB_PORT = '3306'; DB_USER = $DbUser; DB_PASSWORD = $DbPassword
    NACOS_HTTP_PORT = "$nacosHttpPort"; NACOS_GRPC_PORT = "$($nacosHttpPort + 1000)"
    SPRING_DATA_REDIS_HOST = '127.0.0.1'
    SPRING_DATA_REDIS_PORT = $(if ($env:REDIS_PORT) { $env:REDIS_PORT } else { '6380' })
    SPRING_DATA_REDIS_PASSWORD = $(if ($env:REDIS_PASSWORD) { $env:REDIS_PASSWORD } else { 'dev-redis-change-me' })
}
$previousEnvironment = @{}
foreach ($key in $childEnvironment.Keys) {
    $previousEnvironment[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
    [Environment]::SetEnvironmentVariable($key, $childEnvironment[$key], 'Process')
}
try {
$logDir = Join-Path $repo 'logs\backend'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$composeFile = Join-Path $repo 'docker\docker-compose.yml'

function Test-Port {
    param([string]$HostName, [int]$Port)
    try {
        $client = [System.Net.Sockets.TcpClient]::new()
        $ok = $client.ConnectAsync($HostName, $Port).Wait(500)
        $client.Dispose()
        return $ok
    } catch {
        return $false
    }
}

function Wait-Port {
    param([string]$HostName, [int]$Port, [int]$TimeoutSec = 120)
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        if (Test-Port $HostName $Port) { return $true }
        Start-Sleep -Seconds 2
    }
    return $false
}

function Wait-Healthy {
    param([string]$Container, [int]$TimeoutSec = 240)
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        $status = (docker inspect -f '{{.State.Health.Status}}' $Container 2>$null)
        if ($status -eq 'healthy') { return $true }
        if ($status -eq $null -or $status -eq '') {
            throw "没找到容器 $Container。先确认 docker compose 起来了：docker compose -f `"$composeFile`" ps"
        }
        Start-Sleep -Seconds 2
    }
    return $false
}

# ---------- 0. JDK 检查 ----------
$javaCmd = Get-Command java -ErrorAction SilentlyContinue
if (-not $javaCmd) {
    throw '找不到 java。先装 JDK 21 并确保 JAVA_HOME 和 PATH 配好。'
}
$javaVersionLine = (java -version 2>&1 | Select-Object -First 1) -as [string]
if ($javaVersionLine -match '"(\d+)') {
    $major = [int]$Matches[1]
    if ($major -lt 21) {
        throw "当前 java 主版本是 $major，项目要求 JDK 21 或更高版本。"
    }
}

# ---------- 1. 中间件 ----------
if (-not $SkipInfra) {
    if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
        throw '找不到 docker。先装 Docker Desktop 并启动它（需要 WSL2）。'
    }
    Write-Host "启动本机中间件（数据库：$DbHost）..."
    $infraServices = @('redis', 'rabbitmq')
    if ($localDb) { $infraServices += 'mysql' }
    if (-not $NacosHome) { $infraServices += 'nacos' }
    docker compose -f $composeFile --profile local-infra up -d @infraServices
    if ($LASTEXITCODE -ne 0) { throw 'docker compose up 失败，看上面的输出。' }

    Write-Host '等待本机中间件健康检查通过...'
    if ($localDb) {
        if (-not (Wait-Healthy 'survey-mysql' 300)) { throw 'MySQL 没在 5 分钟内变 healthy，docker compose logs mysql 看原因。' }
        Write-Host '  mysql    OK'
    }
    if (-not (Wait-Healthy 'survey-redis' 120)) { throw 'Redis 没变 healthy，docker compose logs redis 看原因。' }
    Write-Host '  redis    OK'
    if (-not (Wait-Healthy 'survey-rabbitmq' 180)) { throw 'RabbitMQ 没变 healthy，docker compose logs rabbitmq 看原因。' }
    Write-Host '  rabbitmq OK'
}

# ---------- 2. Nacos ----------
$nacosHost, $nacosPort = $NacosAddr.Split(':')
$nacosPort = [int]$nacosPort
$nacosGrpcPort = $nacosPort + 1000

if (-not (Test-Port $nacosHost $nacosPort)) {
    if ($NacosHome) {
        $startup = Join-Path $NacosHome 'bin\startup.cmd'
        if (-not (Test-Path $startup)) { throw "没找到 $startup，-NacosHome 应该指向 nacos 解压目录。" }
        Write-Host "启动本机 Nacos（$startup -m standalone）..."
        Start-Process -FilePath $startup -ArgumentList '-m', 'standalone' -WindowStyle Hidden -WorkingDirectory (Join-Path $NacosHome 'bin')
    } else {
        Write-Host "等待容器里的 Nacos 起来（$NacosAddr）..."
    }
    if (-not (Wait-Port $nacosHost $nacosPort 180)) {
        throw "Nacos 180 秒还没起来。看 docker compose -f `"$composeFile`" logs nacos；如果刻意不用 docker 版，用 -NacosHome 指定本机 nacos 目录。"
    }
}

# 9848 是 Nacos 2.x 客户端的 gRPC 端口（= 8848 + 1000），没通服务注册会一直 STARTING
if (-not (Wait-Port $nacosHost $nacosGrpcPort 60)) {
    throw "Nacos 的 gRPC 端口 $nacosGrpcPort 连不上。docker-compose 里 8848 和 9848 必须都映射（9848 = 8848 + 1000）。"
}
Write-Host "nacos    OK ($NacosAddr, gRPC $nacosGrpcPort)"
# HTTP 端口打开不代表配置 API 已就绪。
$deadline = (Get-Date).AddSeconds(120)
$nacosReady = $false
do {
    try {
        $health = Invoke-RestMethod "http://$NacosAddr/nacos/v1/console/health/readiness" -TimeoutSec 3
        $nacosReady = ("$health" -eq 'OK')
    } catch { }
    if (-not $nacosReady) { Start-Sleep -Seconds 2 }
} until ($nacosReady -or (Get-Date) -ge $deadline)
if (-not $nacosReady) { throw 'Nacos HTTP API 未就绪。' }

# ---------- 3. 发布 Nacos 配置 ----------
if (-not $SkipPublish) {
    Write-Host '发布 Nacos 配置（dev 命名空间）...'
    & (Join-Path $repo 'server\nacos\publish.ps1') dev `
        -NacosAddr $NacosAddr -NacosUsername $NacosUsername -NacosPassword $NacosPassword `
        -Namespace survey-dev -Group survey
}

# ---------- 4. 构建 ----------
if ($Build) {
    if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
        throw '找不到 mvn。请安装 Maven，或用 IDEA 打包后不带 -Build 重跑。'
    }
    Write-Host '构建后端（mvn clean package -DskipTests）...'
    & mvn -q -f (Join-Path $repo 'server\pom.xml') clean package -DskipTests
    if ($LASTEXITCODE -ne 0) { throw 'Maven 构建失败，看上面的输出。' }
}

# ---------- 5. 启动 5 个服务 ----------
$apps = @(
    @{ Name = 'auth';     Port = 8191; Dir = 'survey-auth-service\survey-auth-service-server' },
    @{ Name = 'question'; Port = 8194; Dir = 'survey-question-service\survey-question-service-server' },
    @{ Name = 'exam';     Port = 8193; Dir = 'survey-exam-service\survey-exam-service-server' },
    @{ Name = 'report';   Port = 8192; Dir = 'survey-report-service\survey-report-service-server' },
    @{ Name = 'gateway';  Port = 8190; Dir = 'survey-gateway-service' }
)

# 子进程继承这些环境变量，Spring 的 ${NACOS_PASSWORD:...} / ${DB_PASSWORD:...} 会优先用它们
$env:NACOS_USERNAME = $NacosUsername
$env:NACOS_PASSWORD = $NacosPassword
$env:DB_USER = $DbUser
$env:DB_PASSWORD = $DbPassword

$pids = [ordered]@{}
$startedApps = @()
$pidFile = Join-Path $logDir 'pids.json'
if (Test-Path $pidFile) {
    $existing = Get-Content $pidFile -Raw | ConvertFrom-Json
    foreach ($entry in $existing.PSObject.Properties) { $pids[$entry.Name] = $entry.Value }
}
foreach ($app in $apps) {
    if (Test-Port '127.0.0.1' $app.Port) {
        Write-Warning "  $($app.Name) 的端口 $($app.Port) 已被占用，跳过启动（先 dev-down.ps1 或杀掉占用进程）"
        continue
    }

    $targetDir = Join-Path $repo "server\$($app.Dir)\target"
    $jar = Get-ChildItem -Path $targetDir -Filter '*.jar' -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -notlike '*.original' } |
        Select-Object -First 1

    if (-not $jar) {
        throw "找不到 $($app.Name) 的 jar（$targetDir）。先构建：`n   mvn -f server\pom.xml clean package -DskipTests`n或用 IDEA 打包后加 -SkipInfra 重跑。"
    }

    $stdout = Join-Path $logDir "$($app.Name).log"
    $stderr = Join-Path $logDir "$($app.Name).err.log"

    $proc = Start-Process -FilePath 'java' `
        -ArgumentList @('-Dfile.encoding=UTF-8', '-Duser.timezone=Asia/Shanghai', '-jar', "`"$($jar.FullName)`"", '--spring.profiles.active=dev', "--server.port=$($app.Port)") `
        -RedirectStandardOutput $stdout `
        -RedirectStandardError $stderr `
        -WindowStyle Hidden -PassThru

    $pids[$app.Name] = @{ Id = $proc.Id; Jar = $jar.FullName; StartTime = $proc.StartTime.ToUniversalTime().ToString('o') }
    $startedApps += $app
    # 每启动一个服务就落盘，后续失败仍然可以安全停止已启动的进程。
    $pids | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $pidFile -Encoding utf8
    Write-Host "  $($app.Name) 启动中（PID $($proc.Id)，端口 $($app.Port)）"
    Start-Sleep -Seconds 2
}

if ($startedApps.Count -eq 0) {
    Write-Warning '没有任何服务被启动（端口都被占了或者都已在运行）。'
    return
}

$pids | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $pidFile -Encoding utf8

# ---------- 6. 等就绪 ----------
Write-Host '等待服务起来（网关最后）...'
$failed = @()
foreach ($app in $startedApps) {
    $record = $pids[$app.Name]
    if (-not (Wait-Port '127.0.0.1' $app.Port 180) -or
        -not (Get-Process -Id $record.Id -ErrorAction SilentlyContinue)) {
        $failed += $app
    }
}

foreach ($app in $failed) {
    Write-Warning "  $($app.Name) 端口 $($app.Port) 没起来，$($app.Name).err.log 末尾："
    $errLog = Join-Path $logDir "$($app.Name).err.log"
    if (Test-Path $errLog) { Get-Content $errLog -Tail 20 | ForEach-Object { Write-Host "    $_" } }
}

if ($failed.Count -gt 0) {
    throw '有服务没起来，先看上面的日志。常见原因：Nacos 里 Data ID 没发布、数据库密码不对、Redis 连不上。'
}

Write-Host ''
Write-Host '全部就绪：'
Write-Host '  网关       http://localhost:8190      （前端只认这个）'
Write-Host '  接口文档   http://localhost:8190/doc.html'
Write-Host '  Nacos      http://localhost:8848/nacos'
Write-Host '  RabbitMQ   http://localhost:15672     （admin/admin）'
Write-Host '  日志       logs\backend\'
Write-Host ''
Write-Host '自检： curl.exe http://localhost:8190/api/auth/me   → 期望 {"code":401,...}'
Write-Host '前端： cd exam-web && npm ci && npm run serve   （8090）'
Write-Host '      cd admin-web && npm ci && npm run serve  （8091）'
Write-Host '停止： .\scripts\dev-down.ps1'
} finally {
    foreach ($key in $previousEnvironment.Keys) {
        [Environment]::SetEnvironmentVariable($key, $previousEnvironment[$key], 'Process')
    }
}
