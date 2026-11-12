# Windows: .\server\nacos\publish.ps1 dev -NacosPassword <密码>
# prod 不初始化管理员、不创建命名空间；未开启客户端鉴权的 MSE 使用 -NoAuth。
[CmdletBinding()]
param(
    [Parameter(Position = 0, Mandatory = $true)]
    [ValidateSet('dev', 'prod')][string]$TargetEnv,
    [string]$NacosAddr = $(if ($env:NACOS_ADDR) { $env:NACOS_ADDR } else { '127.0.0.1:8848' }),
    [string]$NacosUsername = $(if ($env:NACOS_USERNAME) { $env:NACOS_USERNAME } else { 'nacos' }),
    [string]$NacosPassword = $env:NACOS_PASSWORD,
    [string]$Group = $(if ($env:NACOS_GROUP) { $env:NACOS_GROUP } else { 'survey' }),
    [string]$Namespace = $(if ($env:NACOS_NAMESPACE) { $env:NACOS_NAMESPACE } else { "survey-$TargetEnv" }),
    [switch]$NoAuth
)
$ErrorActionPreference = 'Stop'
if ($TargetEnv -eq 'dev') {
    . (Join-Path $PSScriptRoot '../../scripts/local-dev.ps1')
    Assert-LocalDevEnvironment -NacosAddr $NacosAddr -Namespace $Namespace
    if ($Group -ne 'survey') { throw 'dev 分组必须是 survey。' }
} elseif ($Namespace -eq 'survey-dev' -or [string]::IsNullOrWhiteSpace($Namespace)) {
    throw 'prod 必须指定生产命名空间，不能发布到 survey-dev。'
}
if (-not $NoAuth -and [string]::IsNullOrWhiteSpace($NacosPassword)) {
    throw '请设置 NACOS_PASSWORD；未开启客户端鉴权时显式使用 -NoAuth。'
}
function Invoke-NacosForm {
    param([string]$Uri, [hashtable]$Fields)
    $pairs = foreach ($key in $Fields.Keys) { '{0}={1}' -f $key, [Uri]::EscapeDataString([string]$Fields[$key]) }
    Invoke-RestMethod -Method Post -Uri $Uri -TimeoutSec 15 `
        -Body ([Text.Encoding]::UTF8.GetBytes(($pairs -join '&'))) `
        -ContentType 'application/x-www-form-urlencoded; charset=utf-8'
}
$base = "http://$NacosAddr/nacos"
$auth = @{}
if (-not $NoAuth) {
    try {
        $login = Invoke-NacosForm "$base/v1/auth/login" @{ username = $NacosUsername; password = $NacosPassword }
    } catch {
        if ($TargetEnv -ne 'dev' -or $NacosUsername -ne 'nacos') { throw 'Nacos 登录失败，未发布任何配置。' }
        Invoke-NacosForm "$base/v1/auth/users/admin" @{ password = $NacosPassword } | Out-Null
        $login = Invoke-NacosForm "$base/v1/auth/login" @{ username = $NacosUsername; password = $NacosPassword }
    }
    if ([string]::IsNullOrWhiteSpace($login.accessToken)) { throw 'Nacos 未返回 accessToken，终止发布。' }
    $auth.accessToken = $login.accessToken
}
if ($TargetEnv -eq 'dev') {
    $query = if ($auth.accessToken) { '?accessToken=' + [Uri]::EscapeDataString($auth.accessToken) } else { '' }
    $namespaces = Invoke-RestMethod -Method Get -Uri "$base/v1/console/namespaces$query" -TimeoutSec 15
    if (-not ($namespaces.data | Where-Object { $_.namespace -eq $Namespace })) {
        $fields = @{ customNamespaceId = $Namespace; namespaceName = $Namespace; namespaceDesc = 'Local development' }
        foreach ($key in $auth.Keys) { $fields[$key] = $auth[$key] }
        $created = Invoke-NacosForm "$base/v1/console/namespaces" $fields
        if ("$created" -ne 'true') { throw '创建开发命名空间失败，终止发布。' }
    }
}
$files = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot $TargetEnv) -File |
    Where-Object { $_.Extension -in '.yaml', '.json' } | Sort-Object Name)
if ($files.Count -eq 0) { throw '没有可发布的模板。' }
foreach ($file in $files) {
    # 网关沿用不带后缀 ID，Auth 沿用带 .json 的 ID。
    $id = if ($file.Name -like 'survey-gateway-sentinel-*.json') { $file.BaseName } else { $file.Name }
    $fields = @{
        dataId = $id; group = $Group; tenant = $Namespace
        type = $(if ($file.Extension -eq '.json') { 'json' } else { 'yaml' })
        content = [IO.File]::ReadAllText($file.FullName, [Text.Encoding]::UTF8)
    }
    foreach ($key in $auth.Keys) { $fields[$key] = $auth[$key] }
    $result = Invoke-NacosForm "$base/v1/cs/configs" $fields
    if ("$result" -ne 'true') { throw "发布 $id 失败，已停止后续发布。" }
    Write-Host "  $id"
}
Write-Host "发布完成：$Namespace / $Group"
