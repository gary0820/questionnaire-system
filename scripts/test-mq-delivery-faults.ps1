<#
.SYNOPSIS
    在专用 RabbitMQ、Redis 和 MySQL 容器中运行交卷消息投递故障集成测试。
.DESCRIPTION
    只使用本机镜像和随机回环端口；结束时仅删除本次创建的容器。
    测试发现问题时保留 Maven 的非零退出状态和 Surefire 报告。
#>
param(
    [switch]$Offline,
    [ValidatePattern('^[A-Za-z0-9_#]+$')]
    [string]$Test = 'AnswerSubmitDeliveryFaultIT'
)

$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$runId = [guid]::NewGuid().ToString('N').Substring(0, 12)
$rabbitName = "survey-mq-fault-it-$runId"
$redisName = "survey-redis-fault-it-$runId"
$mysqlName = "survey-mysql-fault-it-$runId"
$vhost = "codex-mq-it-$runId"
$rabbitUser = 'mq-integration-test'
$rabbitPassword = [guid]::NewGuid().ToString('N')
$mysqlUser = 'mq_test'
$mysqlPassword = [guid]::NewGuid().ToString('N')
$mysqlRootPassword = [guid]::NewGuid().ToString('N')
$started = [System.Collections.Generic.List[string]]::new()
$pushedLocation = $false

try {
    docker version --format '{{.Server.Version}}' *> $null
    if ($LASTEXITCODE -ne 0) {
        throw 'Docker 未运行或当前用户无法连接 Docker。'
    }
    foreach ($image in @('rabbitmq:3.13-management', 'redis:7.0-alpine', 'mysql:8.4')) {
        docker image inspect $image *> $null
        if ($LASTEXITCODE -ne 0) {
            throw "缺少本机测试镜像：$image"
        }
    }

    docker run -d --pull never --name $rabbitName `
        --label "survey.mq-fault-test=$runId" -p '127.0.0.1::5672' `
        -e "RABBITMQ_DEFAULT_USER=$rabbitUser" -e "RABBITMQ_DEFAULT_PASS=$rabbitPassword" `
        -e "RABBITMQ_DEFAULT_VHOST=$vhost" rabbitmq:3.13-management *> $null
    if ($LASTEXITCODE -ne 0) {
        throw '无法创建专用 RabbitMQ 容器。'
    }
    $started.Add($rabbitName)

    docker run -d --pull never --name $redisName `
        --label "survey.mq-fault-test=$runId" -p '127.0.0.1::6379' redis:7.0-alpine *> $null
    if ($LASTEXITCODE -ne 0) {
        throw '无法创建专用 Redis 容器。'
    }
    $started.Add($redisName)

    docker run -d --pull never --name $mysqlName `
        --label "survey.mq-fault-test=$runId" -p '127.0.0.1::3306' `
        -e 'MYSQL_DATABASE=mq_fault_it' -e "MYSQL_USER=$mysqlUser" `
        -e "MYSQL_PASSWORD=$mysqlPassword" -e "MYSQL_ROOT_PASSWORD=$mysqlRootPassword" mysql:8.4 *> $null
    if ($LASTEXITCODE -ne 0) {
        throw '无法创建专用 MySQL 容器。'
    }
    $started.Add($mysqlName)

    $deadline = [DateTime]::UtcNow.AddSeconds(120)
    $rabbitReady = $false
    $redisReady = $false
    $mysqlReady = $false
    while ([DateTime]::UtcNow -lt $deadline -and -not ($rabbitReady -and $redisReady -and $mysqlReady)) {
        foreach ($name in $started) {
            $running = docker inspect --format '{{.State.Running}}' $name 2>$null
            if ($LASTEXITCODE -ne 0 -or $running -ne 'true') {
                docker logs --tail 40 $name 2>&1 | ForEach-Object { Write-Host $_ }
                throw "测试容器启动失败：$name"
            }
        }
        if (-not $rabbitReady) {
            docker exec --user rabbitmq $rabbitName rabbitmq-diagnostics -q check_running *> $null
            $rabbitReady = $LASTEXITCODE -eq 0
        }
        if (-not $redisReady) {
            $redisReply = docker exec $redisName redis-cli ping 2>$null
            $redisReady = $LASTEXITCODE -eq 0 -and $redisReply -eq 'PONG'
        }
        if (-not $mysqlReady) {
            $mysqlReply = docker exec -e "MYSQL_PWD=$mysqlPassword" $mysqlName `
                mysql --protocol=TCP -h 127.0.0.1 -u $mysqlUser -D mq_fault_it -N -e 'SELECT 1' 2>$null
            $mysqlReady = $LASTEXITCODE -eq 0 -and $mysqlReply -eq '1'
        }
        if (-not ($rabbitReady -and $redisReady -and $mysqlReady)) {
            Start-Sleep -Seconds 2
        }
    }
    if (-not ($rabbitReady -and $redisReady -and $mysqlReady)) {
        throw '专用测试容器未在限定时间内就绪。'
    }

    $rabbitAddress = (docker port $rabbitName '5672/tcp').Trim()
    if ($LASTEXITCODE -ne 0 -or $rabbitAddress -notmatch '^127\.0\.0\.1:(\d+)$') {
        throw '无法确认专用 RabbitMQ 的回环端口。'
    }
    $rabbitPort = $Matches[1]
    $redisAddress = (docker port $redisName '6379/tcp').Trim()
    if ($LASTEXITCODE -ne 0 -or $redisAddress -notmatch '^127\.0\.0\.1:(\d+)$') {
        throw '无法确认专用 Redis 的回环端口。'
    }
    $redisPort = $Matches[1]
    $mysqlAddress = (docker port $mysqlName '3306/tcp').Trim()
    if ($LASTEXITCODE -ne 0 -or $mysqlAddress -notmatch '^127\.0\.0\.1:(\d+)$') {
        throw '无法确认专用 MySQL 的回环端口。'
    }
    $mysqlPort = $Matches[1]

    $mavenArguments = @(
        '-pl', 'survey-exam-service/survey-exam-service-server', '-am',
        "-Dtest=$Test", '-Dsurefire.failIfNoSpecifiedTests=false',
        '-Dmq.it.enabled=true', "-Dmq.it.rabbit.port=$rabbitPort", "-Dmq.it.redis.port=$redisPort",
        "-Dmq.it.rabbit.vhost=$vhost", "-Dmq.it.rabbit.username=$rabbitUser",
        "-Dmq.it.rabbit.password=$rabbitPassword", "-Dmq.it.mysql.port=$mysqlPort",
        "-Dmq.it.mysql.username=$mysqlUser", "-Dmq.it.mysql.password=$mysqlPassword",
        "-Dmq.it.projectRoot=$projectRoot", 'test'
    )
    if ($Offline) {
        $mavenArguments = @('-o') + $mavenArguments
    }
    Push-Location -LiteralPath (Join-Path $projectRoot 'server')
    $pushedLocation = $true
    & mvn @mavenArguments
    if ($LASTEXITCODE -ne 0) {
        throw '消息故障集成测试未通过，请检查 Maven 和 Surefire 的详细结果。'
    }
} finally {
    if ($pushedLocation) {
        Pop-Location
    }
    foreach ($name in $started) {
        docker rm -f -v $name *> $null
        if ($LASTEXITCODE -ne 0) {
            Write-Warning "未能删除本次测试容器：$name"
        }
    }
}
