# ============================================================
# 把便携版 JDK 21 / Node 22 / Maven 3.9 装到用户目录，并配好环境变量
#
#   .\scripts\install-toolchain.ps1
#   .\scripts\install-toolchain.ps1 -StageDir D:\downloads -Root D:\tools
#
# 为什么是便携版：不需要管理员权限，不写 Program Files，卸载 = 删目录 + 清 PATH。
# 压缩包默认从 logs/toolchain 读（scripts/dev-* 也会用这个位置）。
# ============================================================
[CmdletBinding()]
param(
    [string]$StageDir,
    [string]$Root
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem

# 注意：$PSScriptRoot 在 param 默认值里可能还没赋值（PS 5.1），所以放到函数体里算
$repoRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($StageDir)) { $StageDir = Join-Path $repoRoot 'logs\toolchain' }
if ([string]::IsNullOrWhiteSpace($Root)) { $Root = Join-Path $env:USERPROFILE '.tools' }

$packages = @(
    @{ Zip = 'jdk21.zip';   Target = 'jdk21';    Pattern = 'jdk-21*';          Bin = 'bin\java.exe' },
    @{ Zip = 'node22.zip';  Target = 'node22';   Pattern = 'node-v22*';        Bin = 'node.exe' },
    @{ Zip = 'maven39.zip'; Target = 'maven39';  Pattern = 'apache-maven-3.9*'; Bin = 'bin\mvn.cmd' }
)

if (-not (Test-Path $Root)) {
    New-Item -ItemType Directory -Force -Path $Root | Out-Null
}

foreach ($pkg in $packages) {
    $zip = Join-Path $StageDir $pkg.Zip
    if (-not (Test-Path $zip)) {
        throw "缺少安装包：$zip（请从工具官方网站下载 Windows x64 ZIP，按脚本约定重命名后放入 -StageDir）"
    }

    $dest = Join-Path $Root $pkg.Target
    if (Test-Path (Join-Path $dest $pkg.Bin)) {
        Write-Host "$($pkg.Target) 已存在，跳过解压"
        continue
    }

    Write-Host "解压 $($pkg.Zip) → $Root ..."
    [System.IO.Compression.ZipFile]::ExtractToDirectory($zip, $Root)

    $extracted = Get-ChildItem -Path $Root -Directory | Where-Object { $_.Name -like $pkg.Pattern } | Select-Object -First 1
    if (-not $extracted) {
        throw "解压后没找到匹配 $($pkg.Pattern) 的目录"
    }
    if ($extracted.FullName -ne $dest) {
        if (Test-Path $dest) { throw "目标目录已存在但工具不完整：$dest。请检查后手动处理，脚本不会删除目录。" }
        Move-Item -Path $extracted.FullName -Destination $dest
    }
    Write-Host "  → $dest"
}

# ---------- 环境变量（用户级，不需要管理员） ----------
$jdkHome = Join-Path $Root 'jdk21'
$mavenHome = Join-Path $Root 'maven39'
$nodeHome = Join-Path $Root 'node22'

[Environment]::SetEnvironmentVariable('JAVA_HOME', $jdkHome, 'User')
[Environment]::SetEnvironmentVariable('MAVEN_HOME', $mavenHome, 'User')

$wanted = @(
    (Join-Path $jdkHome 'bin'),
    (Join-Path $mavenHome 'bin'),
    $nodeHome
)
$userPath = [Environment]::GetEnvironmentVariable('Path', 'User')
$parts = @($userPath -split ';' | Where-Object { $_ })
foreach ($entry in $wanted) {
    if ($parts -notcontains $entry) { $parts += $entry }
}
[Environment]::SetEnvironmentVariable('Path', ($parts -join ';'), 'User')

# 让当前进程也能直接用
$env:JAVA_HOME = $jdkHome
$env:MAVEN_HOME = $mavenHome
$env:Path = ($wanted -join ';') + ';' + $env:Path

# ---------- 验证 ----------
# java / mvn 会把版本号写到 stderr，PS 5.1 在 ErrorActionPreference=Stop 下会把它当异常，
# 这里临时放宽，避免脚本在"打印版本"这一步中断。
$previousEap = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
Write-Host ''
Write-Host '版本检查：'
& (Join-Path $jdkHome 'bin\java.exe') -version 2>&1 | ForEach-Object { "  $_" }
& (Join-Path $nodeHome 'node.exe') -v | ForEach-Object { "  node $_" }
& (Join-Path $nodeHome 'npm.cmd') -v 2>&1 | ForEach-Object { "  npm $_" }
& (Join-Path $mavenHome 'bin\mvn.cmd') -v 2>&1 | Select-Object -First 1 | ForEach-Object { "  $_" }
$ErrorActionPreference = $previousEap

Write-Host ''
Write-Host "装好了：$Root"
Write-Host '注意：已经打开的终端 / IDEA 需要重开一次才会拿到新的 PATH。'
