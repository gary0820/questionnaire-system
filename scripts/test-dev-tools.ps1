# 无网络、无容器写入：真实执行发布脚本，只替换 HTTP 边界。
$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$publisher = Join-Path $repo 'server/nacos/publish.ps1'
$count = 0
function Assert($condition, $message) {
    if (-not $condition) { throw "FAIL: $message" }
    $script:count++
}
function Invoke-PublishScenario {
    param([string]$Mode = 'normal', [string]$Target = 'dev', [switch]$NoAuth)
    $calls = [Collections.Generic.List[object]]::new()
    function Invoke-RestMethod {
        param($Method, $Uri, $Body, $ContentType, $TimeoutSec)
        $fields = @{}
        if ($Body) {
            foreach ($pair in ([Text.Encoding]::UTF8.GetString($Body) -split '&')) {
                $parts = $pair -split '=', 2
                $fields[$parts[0]] = [Uri]::UnescapeDataString($parts[1])
            }
        }
        $calls.Add(@{ Uri = $Uri; Method = $Method; Fields = $fields })
        if ($Uri -like '*/auth/login') {
            if ($Mode -eq 'login-failure') { throw 'mock unauthorized' }
            if ($Mode -eq 'empty-token') { return @{} }
            return @{ accessToken = 'test-token' }
        }
        if ($Uri -like '*/console/namespaces*' -and $Method -eq 'Get') {
            if ($Mode -eq 'fresh') { return @{ data = @() } }
            return @{ data = @(@{ namespace = 'survey-dev' }) }
        }
        if ($Uri -like '*/cs/configs' -and $Mode -eq 'publish-failure') { return $false }
        return $true
    }
    $failure = $null
    try {
        & $publisher $Target -NacosAddr '127.0.0.1:8848' -Namespace "survey-$Target" `
            -NacosUsername nacos -NacosPassword 'test-only' -NoAuth:$NoAuth
    } catch { $failure = $_ }
    return @{ Calls = $calls; Failure = $failure }
}
$keys = @('SPRING_PROFILES_ACTIVE','NACOS_NAMESPACE','NACOS_GROUP','DB_HOST','DB_PORT','REDIS_HOST','RABBITMQ_HOST')
$saved = @{}
foreach ($key in $keys) {
    $saved[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
    [Environment]::SetEnvironmentVariable($key, $null, 'Process')
}
try {
    $r = Invoke-PublishScenario
    Assert (-not $r.Failure) '正常 dev 发布'
    $published = @($r.Calls | Where-Object { $_.Uri -like '*/cs/configs' })
    $templates = @(Get-ChildItem (Join-Path $repo 'server/nacos/dev') -File | Where-Object { $_.Extension -in '.yaml','.json' })
    Assert ($published.Count -eq $templates.Count) '所有模板均发布'
    $ids = @($published | ForEach-Object { $_.Fields.dataId })
    foreach ($id in @('survey-gateway-sentinel-flow','survey-gateway-sentinel-degrade','survey-sentinel-flow.json','survey-sentinel-degrade.json')) {
        Assert ($ids -contains $id) "兼容规则 ID $id"
    }
    Assert (@($published | Where-Object { $_.Fields.tenant -ne 'survey-dev' -or $_.Fields.group -ne 'survey' }).Count -eq 0) '发布环境隔离'
    Assert (($published | Where-Object { $_.Fields.dataId -eq 'survey-common.yaml' }).Fields.content -eq [IO.File]::ReadAllText((Join-Path $repo 'server/nacos/dev/survey-common.yaml'))) 'UTF-8 内容完整'
    $r = Invoke-PublishScenario -Mode fresh
    Assert (-not $r.Failure) '首次发布成功'
    $create = @($r.Calls | Where-Object { $_.Uri -like '*/console/namespaces' -and $_.Method -eq 'Post' })
    Assert ($create.Count -eq 1 -and $create[0].Fields.customNamespaceId -eq 'survey-dev') '仅创建开发命名空间'
    $r = Invoke-PublishScenario -Mode publish-failure
    Assert ($null -ne $r.Failure) '发布 false 必须失败'
    Assert (@($r.Calls | Where-Object { $_.Uri -like '*/cs/configs' }).Count -eq 1) '发布失败立即停止'
    $r = Invoke-PublishScenario -Mode empty-token
    Assert ($null -ne $r.Failure -and $r.Calls.Count -eq 1) '空 token 不降级继续发布'
    $r = Invoke-PublishScenario -Mode login-failure -Target prod
    Assert ($null -ne $r.Failure -and $r.Calls.Count -eq 1) '生产登录失败不初始化管理员、不发布'
    $r = Invoke-PublishScenario -Target prod -NoAuth
    Assert (-not $r.Failure) 'MSE 无鉴权显式模式'
    Assert (@($r.Calls | Where-Object { $_.Uri -notlike '*/cs/configs' }).Count -eq 0) '生产不创建命名空间、不修改管理员'
    $env:NACOS_NAMESPACE = 'production-id'
    $r = Invoke-PublishScenario
    Assert ($null -ne $r.Failure -and $r.Calls.Count -eq 0) '生产命名空间污染时零 HTTP 调用'
    $env:NACOS_NAMESPACE = $null
    . (Join-Path $PSScriptRoot 'local-dev.ps1')
    $env:DB_HOST = '172.20.0.116'
    $allowed = $true
    try { Assert-LocalDevEnvironment -NacosAddr '127.0.0.1:8848' } catch { $allowed = $false }
    Assert $allowed '允许指定的开发数据库'
    $env:DB_HOST = '192.0.2.10'
    $blocked = $false
    try { Assert-LocalDevEnvironment -NacosAddr '127.0.0.1:8848' } catch { $blocked = $true }
    Assert $blocked '拒绝未指定的远程数据库'
    $env:DB_HOST = $null
    $blocked = $false
    try { Assert-LocalDevEnvironment -NacosAddr 'production.internal:8848' } catch { $blocked = $true }
    Assert $blocked '拒绝远程 Nacos'
    $env:SPRING_PROFILES_ACTIVE = 'prod'
    $blocked = $false
    try { & (Join-Path $PSScriptRoot 'dev-up.ps1') -SkipInfra -SkipPublish } catch { $blocked = $true }
    Assert $blocked '开发启动入口拒绝继承 prod'
    $env:SPRING_PROFILES_ACTIVE = $null
    function Test-StartupEnvironmentRestore {
        function Get-Command { param($Name, $ErrorAction) return $null }
        $before = $env:NACOS_ADDR
        $failed = $false
        try { & (Join-Path $PSScriptRoot 'dev-up.ps1') -SkipInfra -SkipPublish -NacosAddr '127.0.0.1:8850' }
        catch { $failed = $true }
        Assert $failed '启动前置检查失败立即退出'
        Assert ([string]$env:NACOS_ADDR -eq [string]$before -and -not $env:SPRING_PROFILES_ACTIVE) '失败后恢复调用者环境变量'
    }
    Test-StartupEnvironmentRestore
    # 启动脚本中的端口必须与真实服务配置一致。
    $tokens = $null; $errors = $null
    $ast = [Management.Automation.Language.Parser]::ParseFile((Join-Path $PSScriptRoot 'dev-up.ps1'), [ref]$tokens, [ref]$errors)
    $assignment = $ast.Find({ param($node)
        $node -is [Management.Automation.Language.AssignmentStatementAst] -and $node.Left.Extent.Text -eq '$apps'
    }, $true)
    Invoke-Expression $assignment.Extent.Text
    foreach ($app in $apps) {
        $config = Join-Path $repo "server/$($app.Dir)/src/main/resources/application.yml"
        $port = (Select-String -LiteralPath $config -Pattern '^  port: (\d+)').Matches[0].Groups[1].Value
        Assert ($app.Port -eq [int]$port) "端口与配置一致：$($app.Name)"
    }
    Write-Host "PASS: $count 项开发脚本回归检查"
} finally {
    foreach ($key in $saved.Keys) { [Environment]::SetEnvironmentVariable($key, $saved[$key], 'Process') }
}
