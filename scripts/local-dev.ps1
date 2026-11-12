# 开发入口必须在任何写操作前调用此校验。
function Assert-LocalDevEnvironment {
    param([string]$NacosAddr, [string]$Namespace = 'survey-dev')
    if ($NacosAddr -notmatch '^(127\.0\.0\.1|localhost):\d{1,5}$' -or $Namespace -ne 'survey-dev') {
        throw '开发脚本仅允许本机 Nacos 和 survey-dev 命名空间。'
    }
    if (($env:SPRING_PROFILES_ACTIVE -and $env:SPRING_PROFILES_ACTIVE -ne 'dev') -or
        ($env:NACOS_NAMESPACE -and $env:NACOS_NAMESPACE -ne 'survey-dev') -or
        ($env:NACOS_GROUP -and $env:NACOS_GROUP -ne 'survey')) {
        throw '检测到非开发 profile、命名空间或分组，请在干净的开发终端执行。'
    }
    if ($env:DB_HOST -and $env:DB_HOST -notin @('127.0.0.1', 'localhost', '172.20.0.116')) {
        throw '开发脚本只允许本机或指定的开发数据库 172.20.0.116。'
    }
    foreach ($key in @('REDIS_HOST', 'RABBITMQ_HOST')) {
        $value = [Environment]::GetEnvironmentVariable($key, 'Process')
        if ($value -and $value -notin @('127.0.0.1', 'localhost')) { throw "开发脚本不允许远程 $key。" }
    }
}
