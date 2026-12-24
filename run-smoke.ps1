# mekanism_processing_line_extension —— 实机冒烟脚本
#
# 用法：
#   pwsh -File .\run-smoke.ps1                  # 构建（可选）+ 部署 + 启动 + 自检 + 汇总
#   pwsh -File .\run-smoke.ps1 -SkipBuild       # 直接部署现有 jar
#
# 关键坑（不要随意改）：
 #   1. PCL 生成的「启动脚本.bat」是 **UTF-8**，用 GBK 读会把含中文的实例路径读成乱码，导致路径全错。
 #   2. bat 里 java.exe 路径带引号（`"C:\Users\...\java.exe"`），拆 token 后必须去掉首尾引号。
#   3. `-Dmekanism_processing_line_extension.selftest=true` 必须是 **JVM 参数**（放在主类之前）。
#   4. `--quickPlaySingleplayer TEST` 追加在 `--launchTarget forgeclient` 之后即可。
#   5. latest.log 每次启动会被截断，所以用「本次启动后出现的新标记」判断，不要和旧文件做 delta。

 param(
     [int]$TimeoutSeconds = 300,
     [switch]$SkipBuild,
     [string]$World = 'TEST',
     # 以下三项也可用环境变量提供：MPPL_INSTANCE / MPPL_LAUNCHER / MPPL_JAVA_HOME
     [string]$Instance = $env:MPPL_INSTANCE,
     [string]$LauncherBat = $env:MPPL_LAUNCHER,
     [string]$JavaHome = $env:MPPL_JAVA_HOME
 )

$ErrorActionPreference = 'Continue'

 $proj = $PSScriptRoot
 if (-not $Instance) {
     Write-Host '请用 -Instance <整合包实例目录> 或环境变量 MPPL_INSTANCE 指定实例（含 mods/logs 的版本目录）' -ForegroundColor Red
     exit 1
 }
 $instance = $Instance
 $mods = Join-Path $instance 'mods'
 # 启动脚本优先级：-LauncherBat / MPPL_LAUNCHER / 实例目录下的常见启动脚本
 $launchCandidates = @()
 if ($LauncherBat) { $launchCandidates += $LauncherBat }
 $launchCandidates += @((Join-Path $instance 'LatestLaunch.bat'), (Join-Path $instance '..\..\LatestLaunch.bat'))
$launchBat = $null
$log = Join-Path $instance 'logs\latest.log'
$crashDir = Join-Path $instance 'crash-reports'

 if (-not $SkipBuild) {
     if ($JavaHome) {
         $env:JAVA_HOME = $JavaHome
         $env:Path = "$env:JAVA_HOME\bin;$env:Path"
     }
     $gradle = if ($env:GRADLE_EXE) { $env:GRADLE_EXE } else { 'gradle' }
     & $gradle -p $proj --init-script "$proj\mirror.init.gradle" build --no-daemon --console=plain *>&1 |
         Tee-Object -FilePath "$proj\build-smoke.log" | Out-Null
    if ($LASTEXITCODE -ne 0) {
        Write-Host '构建失败，见 build-smoke.log' -ForegroundColor Red
        Select-String -Path "$proj\build-smoke.log" -Pattern 'error:|错误:' | ForEach-Object { $_.Line }
        exit 1
    }
}

# —— 部署（自动取 build/libs 里最新的非 sources/javadoc jar，保留一个 .bak 可回滚）——
$built = Get-ChildItem "$proj\build\libs" -Filter 'mekanism_processing_line_extension-*.jar' |
    Where-Object { $_.Name -notmatch 'sources|javadoc' } |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $built) { Write-Host 'build/libs 里没有 jar，先构建' -ForegroundColor Red; exit 1 }
$jarName = $built.Name

# 先清掉部署目录里的旧副本（.jar 会被加载，.bak 不会，但别让它们无限堆积）
$failed = @()
Get-ChildItem $mods -Filter 'mekanism_processing_line_extension*.jar' |
    Where-Object { $_.Name -ne $jarName } | ForEach-Object {
        try { Remove-Item $_.FullName -Force } catch { $failed += $_.Name }
    }
if ($failed.Count -gt 0) {
    Write-Host "部署中止：旧 jar 被占用（游戏还在跑？）：$($failed -join ', ')" -ForegroundColor Red
    Write-Host "请先退出游戏，再重跑本脚本。否则两个同 modid 的 jar 会导致加载失败、自检不执行。" -ForegroundColor Yellow
    exit 1
}
Get-ChildItem $mods -Filter 'mekanism_processing_line_extension*.jar.bak' |
    Sort-Object LastWriteTime -Descending | Select-Object -Skip 1 |
    ForEach-Object { try { Remove-Item $_.FullName -Force } catch { } }
$current = Get-ChildItem $mods -Filter 'mekanism_processing_line_extension*.jar' | Select-Object -First 1
if ($current) { Move-Item $current.FullName "$($current.FullName).bak" -Force }

Copy-Item $built.FullName (Join-Path $mods $jarName) -Force
$jar = Get-Item (Join-Path $mods $jarName)
Write-Host "已部署 $($jar.Name) $($jar.Length) B @ $($jar.LastWriteTime)"

$crashBefore = @(Get-ChildItem $crashDir -File -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Name)

# —— 解析启动命令 ——
$cmdLine = $null
foreach ($candidate in $launchCandidates) {
    if (-not (Test-Path $candidate)) { continue }
    # UTF-8 用「严格模式」：GBK 文件按 UTF-8 读会直接抛异常，从而正确回退到 cp936
    $strictUtf8 = New-Object System.Text.UTF8Encoding($false, $true)
    foreach ($enc in @($strictUtf8, [System.Text.Encoding]::GetEncoding(936))) {
        try {
            $text = [System.IO.File]::ReadAllText($candidate, $enc)
        } catch {
            continue
        }
        $found = @($text -split "`r?`n" | Where-Object { $_ -match 'bootstraplauncher' })
        if ($found.Count -gt 0) {
            $cmdLine = $found[0]
            $launchBat = $candidate
            Write-Host "启动脚本：$candidate（编码 $($enc.WebName)）"
            break
        }
    }
    if ($cmdLine) { break }
}
if (-not $cmdLine) { Write-Host "找不到启动命令，候选：$($launchCandidates -join ' , ')" -ForegroundColor Red; exit 1 }
$tokens = @($cmdLine -split '\s+' | Where-Object { $_ -ne '' })
$mainIdx = [Array]::IndexOf($tokens, 'cpw.mods.bootstraplauncher.BootstrapLauncher')
$java = ($tokens[0] -replace '^"|"$', '') -replace [regex]::Escape('C:\Users\*\'), $env:USERPROFILE
$jvm = @('-Dmekanism_processing_line_extension.selftest=true') + @($tokens[1..($mainIdx - 1)])
$prog = @($tokens[$mainIdx..($tokens.Count - 1)]) + @('--quickPlaySingleplayer', $World)
$jvm = @($jvm | ForEach-Object { $_ -replace [regex]::Escape('C:\Users\*\'), $env:USERPROFILE })
$prog = @($prog | ForEach-Object { $_ -replace [regex]::Escape('C:\Users\*\'), $env:USERPROFILE })

$stdout = Join-Path $env:TEMP 'mppl_smoke_out.log'
$stderr = Join-Path $env:TEMP 'mppl_smoke_err.log'
Remove-Item $stdout, $stderr -ErrorAction SilentlyContinue

$started = Get-Date
 # 直接用 Start-Process 传参会因 ANSI 编码把中文路径变成 `?`，
# 所以写一个 GBK(cp936) 的临时 bat，再让 cmd 执行 —— 控制台码页与文件编码一致，中文才不丢。
$launchBatTemp = Join-Path $env:TEMP 'mppl_launch.bat'
$batContent = "@echo off`r`nchcp 936>nul`r`ncd /D `"$instance`"`r`n`"$java`" $($jvm -join ' ') $($prog -join ' ')`r`n"
[System.IO.File]::WriteAllText($launchBatTemp, $batContent, [System.Text.Encoding]::GetEncoding(936))
$proc = Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', "`"$launchBatTemp`"" `
    -WorkingDirectory $instance -RedirectStandardOutput $stdout -RedirectStandardError $stderr -PassThru
$launchPid = $proc.Id
Write-Host "启动 pid=$launchPid @ $($started.ToString('HH:mm:ss'))，stdout=$stdout"

# —— 等待自检落盘标记（cleanup 后 saveEverything）——
$deadline = $started.AddSeconds($TimeoutSeconds)
$saved = $false
while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 5
    if ((Test-Path $log) -and (Select-String -Path $log -Pattern '\[selftest\] world saved' -ErrorAction SilentlyContinue)) {
        $saved = $true; break
    }
    if ($proc.HasExited) { Write-Host "进程提前退出 code=$($proc.ExitCode)" -ForegroundColor Red; break }
}
Start-Sleep -Seconds 2
if (-not $proc.HasExited) { Stop-Process -Id $proc.Id -Force }
Write-Host "自检完成标记=$saved 用时=$([int]((Get-Date) - $started).TotalSeconds)s" -ForegroundColor $(if ($saved) { 'Green' } else { 'Red' })

# —— 收尾：结束游戏实例（cmd 启动时 $proc 是 cmd，必须树杀才能带走 java 子进程）——
try { & taskkill.exe /T /F /PID $launchPid 2>$null | Out-Null } catch { }
Start-Sleep -Seconds 2
Get-Process java, javaw -ErrorAction SilentlyContinue |
    Where-Object { $_.StartTime -ge $started } |
    ForEach-Object { try { Stop-Process -Id $_.Id -Force -ErrorAction Stop } catch { } }
Write-Host "游戏实例已结束"

Write-Host "`n===== 自检结果 ====="
Select-String -Path $log -Pattern '\[selftest\]' -ErrorAction SilentlyContinue |
    Where-Object { $_.Line -match 'PASS|FAIL|extra slot|client GUI|gui probe|world saved|cleanup|done|series|recipes|tiers|storageBlocks|grinding GUI|tungsten drops' } |
    ForEach-Object { ($_.Line -replace '^\[[^\]]*\]\s*', '') -replace '^\[[^\]]*\]\s*\[[^\]]*\]:\s*', '' }

Write-Host "`n===== 本模组模型/贴图加载 ====="
$modelErrors = @(Select-String -Path $log -ErrorAction SilentlyContinue -Pattern @(
    'Failed to load model mekanism_processing_line_extension',
    "Unable to load model: 'mekanism_processing_line_extension",
    'Failed to load texture mekanism_processing_line_extension',
    "blockstate definition: 'mekanism_processing_line_extension"
))
if ($modelErrors.Count -eq 0) {
    Write-Host '无模型/贴图加载错误（PASS）' -ForegroundColor Green
} else {
    $modelErrors | Select-Object -First 20 | ForEach-Object { Write-Host $_.Line -ForegroundColor Red }
    if ($modelErrors.Count -gt 20) { Write-Host "... 还有 $($modelErrors.Count - 20) 条" -ForegroundColor Red }
}

Write-Host "`n===== 新增崩溃报告 ====="
$crashAfter = @(Get-ChildItem $crashDir -File -ErrorAction SilentlyContinue |
    Where-Object { $crashBefore -notcontains $_.Name })
if ($crashAfter.Count -eq 0) {
    Write-Host '无（PASS）' -ForegroundColor Green
} else {
    $crashAfter | ForEach-Object { Write-Host "  $($_.Name)" -ForegroundColor Red }
}
