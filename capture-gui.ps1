# mekanism_processing_line_extension —— GUI 截图脚本
#
# 用途：不在游戏里手动点也能看到三个机器 GUI 的真实排版。
# 做法：带着 selftest 启动游戏，客户端会依次自动打开 浸出工厂 → 等离子化器 → 微缩仿星器，
#       脚本在日志里看到「client GUI opened」就抓一次窗口截图，存到 .\shots\*.png。
#
# 用法：powershell -ExecutionPolicy Bypass -File .\capture-gui.ps1 [-SkipBuild]
#
# 注意：脚本文件必须是 UTF-8 带 BOM（PS 5.1 否则按 ANSI 解析中文会炸）。
#       运行期间别挡住游戏窗口，否则截到的是别的窗口。

param(
    [int]$TimeoutSeconds = 400,
    [switch]$SkipBuild
)

$ErrorActionPreference = 'Continue'

Add-Type -AssemblyName System.Drawing
Add-Type -TypeDefinition @'
using System;
using System.Collections.Generic;
using System.Runtime.InteropServices;
using System.Text;
public class MpplWin32 {
    [StructLayout(LayoutKind.Sequential)]
    public struct RECT { public int Left, Top, Right, Bottom; }
    public delegate bool EnumProc(IntPtr hWnd, IntPtr lParam);
    [DllImport("user32.dll")] public static extern bool EnumWindows(EnumProc cb, IntPtr p);
    [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
    [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
    [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int c);
    [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
    [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] public static extern int GetWindowTextW(IntPtr h, StringBuilder s, int n);

    public static IntPtr FindByPid(uint targetPid) {
        IntPtr best = IntPtr.Zero;
        int bestArea = 0;
        EnumWindows(delegate(IntPtr h, IntPtr l) {
            uint pid;
            GetWindowThreadProcessId(h, out pid);
            if (pid != targetPid || !IsWindowVisible(h)) return true;
            RECT r;
            if (!GetWindowRect(h, out r)) return true;
            int w = r.Right - r.Left, hh = r.Bottom - r.Top;
            if (w > 320 && hh > 240 && w * hh > bestArea) {
                var sb = new StringBuilder(256);
                GetWindowTextW(h, sb, 256);
                if (sb.Length > 0) { best = h; bestArea = w * hh; }
            }
            return true;
        }, IntPtr.Zero);
        return best;
    }
}
'@

$proj = 'D:\a\Documents\mekanism_processing_line_extension'
$instance = $env:MPPL_INSTANCE
$mods = Join-Path $instance 'mods'
$launchBat = $env:MPPL_LAUNCHER
$log = Join-Path $instance 'logs\latest.log'
$shotDir = Join-Path $proj 'shots'
New-Item -ItemType Directory -Force -Path $shotDir | Out-Null

if (-not $SkipBuild) {
    if ($env:MPPL_JAVA_HOME) { $env:JAVA_HOME = $env:MPPL_JAVA_HOME }
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    & 'D:\a\Documents\.tools\gradle-8.10\bin\gradle.bat' -p $proj `
        --init-script "$proj\mirror.init.gradle" build --no-daemon --console=plain *>&1 |
        Tee-Object -FilePath "$proj\build-capture.log" | Out-Null
    if ($LASTEXITCODE -ne 0) {
        Write-Host '构建失败，见 build-capture.log' -ForegroundColor Red
        Select-String -Path "$proj\build-capture.log" -Pattern 'error:|错误:' | ForEach-Object { $_.Line }
        exit 1
    }
}

$built = Get-ChildItem "$proj\build\libs" -Filter 'mekanism_processing_line_extension-*.jar' |
    Where-Object { $_.Name -notmatch 'sources|javadoc' } |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
Get-ChildItem $mods -Filter 'mekanism_processing_line_extension*.jar' | ForEach-Object {
    try { Remove-Item $_.FullName -Force } catch { Write-Host "旧 jar 被占用：$($_.Name)" -ForegroundColor Red }
}
Copy-Item $built.FullName (Join-Path $mods $built.Name) -Force
Write-Host "已部署 $($built.Name)"

# —— 启动 ——
$lines = [System.IO.File]::ReadAllLines($launchBat, [System.Text.Encoding]::UTF8)
$cmdLine = @($lines | Where-Object { $_ -match 'bootstraplauncher' })[0]
$tokens = @($cmdLine -split '\s+' | Where-Object { $_ -ne '' })
$mainIdx = [Array]::IndexOf($tokens, 'cpw.mods.bootstraplauncher.BootstrapLauncher')
$java = ($tokens[0] -replace '^"|"$', '') -replace [regex]::Escape('C:\Users\*\'), $env:USERPROFILE
$jvm = @('-Dmekanism_processing_line_extension.selftest=true') + @($tokens[1..($mainIdx - 1)])
$prog = @($tokens[$mainIdx..($tokens.Count - 1)]) + @('--quickPlaySingleplayer', 'TEST')
$jvm = @($jvm | ForEach-Object { $_ -replace [regex]::Escape('C:\Users\*\'), $env:USERPROFILE })
$prog = @($prog | ForEach-Object { $_ -replace [regex]::Escape('C:\Users\*\'), $env:USERPROFILE })

$stdout = Join-Path $env:TEMP 'mppl_capture_out.log'
Remove-Item $stdout -ErrorAction SilentlyContinue
$started = Get-Date
$proc = Start-Process -FilePath $java -ArgumentList ($jvm + $prog) -WorkingDirectory $instance `
    -RedirectStandardOutput $stdout -PassThru
Write-Host "启动 pid=$($proc.Id) @ $($started.ToString('HH:mm:ss'))"

function Save-GameWindow([string]$name) {
    $p = Get-Process -Id $proc.Id -ErrorAction SilentlyContinue
    if (-not $p) { return $false }
    $h = $p.MainWindowHandle
    if ($h -eq [IntPtr]::Zero) { $h = [MpplWin32]::FindByPid([uint32]$proc.Id) }
    if ($h -eq [IntPtr]::Zero) { return $false }
    [MpplWin32]::ShowWindow($h, 9) | Out-Null
    [MpplWin32]::SetForegroundWindow($h) | Out-Null
    Start-Sleep -Milliseconds 200
    $r = New-Object MpplWin32+RECT
    if (-not [MpplWin32]::GetWindowRect($h, [ref]$r)) { return $false }
    $w = $r.Right - $r.Left
    $hgt = $r.Bottom - $r.Top
    if ($w -le 0 -or $hgt -le 0) { return $false }
    $bmp = New-Object System.Drawing.Bitmap($w, $hgt)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.CopyFromScreen($r.Left, $r.Top, 0, 0, $bmp.Size)
    $path = Join-Path $shotDir "$name.png"
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $bmp.Dispose()
    Write-Host "  已截图 $path ($w x $hgt)" -ForegroundColor Green
    return $true
}

# —— 轮询日志：一看到 GUI 打开就开始连续抓图（三台机器每个停留 5 秒）——
$deadline = $started.AddSeconds($TimeoutSeconds)
$started2 = $false
$nextShot = Get-Date
$shotIndex = 0
while ((Get-Date) -lt $deadline) {
    Start-Sleep -Milliseconds 300
    if (-not (Test-Path $log)) { continue }
    if (-not $started2) {
        if (Select-String -Path $log -Pattern '\[selftest\] client GUI opened' -Encoding utf8 -ErrorAction SilentlyContinue) {
            $started2 = $true
            $nextShot = (Get-Date).AddMilliseconds(500)
            Write-Host '检测到 GUI 打开，开始抓图'
        }
    }
    if ($started2 -and (Get-Date) -ge $nextShot -and $shotIndex -lt 15) {
        $name = 'gui-' + $shotIndex.ToString('00')
        if (Save-GameWindow $name) { $shotIndex++ }
        $nextShot = (Get-Date).AddSeconds(1.5)
    }
    if (Select-String -Path $log -Pattern '\[selftest\] world saved' -ErrorAction SilentlyContinue) { break }
    if ($proc.HasExited) { Write-Host '进程提前退出' -ForegroundColor Red; break }
}

Start-Sleep -Seconds 1
if (-not $proc.HasExited) { Stop-Process -Id $proc.Id -Force }
Write-Host "截图完成，共 $shotIndex 张，目录：$shotDir"
