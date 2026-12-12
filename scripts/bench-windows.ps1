param(
    [int]$Seconds = 60,
    [int]$Runs = 3,
    [string]$Label = "baseline",
    [switch]$NoCameraReset,
    [switch]$Spark
)

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Windows.Forms
Add-Type @"
using System;
using System.Runtime.InteropServices;
public static class FpsMaxxWin32 {
    [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr hWnd);
    [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr hWnd, int nCmdShow);
    [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
}
"@

$mc = Get-Process java, javaw -ErrorAction SilentlyContinue |
    Where-Object { $_.MainWindowTitle -like "Minecraft*" } |
    Select-Object -First 1
if (-not $mc) { throw "Minecraft window not found" }
$hwnd = $mc.MainWindowHandle
[FpsMaxxWin32]::ShowWindow($hwnd, 9) | Out-Null
[FpsMaxxWin32]::SetForegroundWindow($hwnd) | Out-Null
Start-Sleep -Milliseconds 600

$configDir = Join-Path (Get-Location) "run\config"
$resultsDir = Join-Path (Get-Location) "bench-results"
New-Item -ItemType Directory -Force -Path $resultsDir | Out-Null

function Send-ChatCommand([string]$text) {
    [FpsMaxxWin32]::SetForegroundWindow($hwnd) | Out-Null
    Start-Sleep -Milliseconds 250
    [System.Windows.Forms.SendKeys]::SendWait("t")
    Start-Sleep -Milliseconds 350
    [System.Windows.Forms.SendKeys]::SendWait($text)
    Start-Sleep -Milliseconds 250
    [System.Windows.Forms.SendKeys]::SendWait("{ENTER}")
    Start-Sleep -Milliseconds 700
}

function Wait-NewReport($before, [int]$timeoutSeconds) {
    $deadline = (Get-Date).AddSeconds($timeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 2
        $candidate = Get-ChildItem $configDir -Filter "fpsmaxx-benchmark-*.txt" -ErrorAction SilentlyContinue |
            Where-Object { $before -notcontains $_.FullName } |
            Sort-Object LastWriteTime -Descending |
            Select-Object -First 1
        if ($candidate) { return $candidate }
    }
    return $null
}

for ($run = 1; $run -le $Runs; $run++) {
    Write-Output "=== $Label run $run/$Runs : ${Seconds}s ==="
    if (-not $NoCameraReset) {
        Send-ChatCommand "/function fpsmaxx_bench:camera"
        Start-Sleep -Seconds 1
    }
    $before = @(Get-ChildItem $configDir -Filter "fpsmaxx-benchmark-*.txt" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName)
    if ($Spark) {
        # spark's --save-to-file flag writes profile-<timestamp>.sparkprofile into config/spark.
        Send-ChatCommand "/sparkc profiler start --timeout $($Seconds + 15) --save-to-file --comment fpsmaxx-$Label"
        Start-Sleep -Seconds 2
    }
    Send-ChatCommand "/fpsmaxx benchmark $Seconds"
    $report = Wait-NewReport $before ($Seconds + 35)
    if (-not $report) {
        Write-Output "NO REPORT for $Label run $run"
        break
    }
    $target = Join-Path $resultsDir ("{0}-run{1}-{2}.txt" -f $Label, $run, (Get-Date -Format "yyyyMMdd-HHmmss"))
    Copy-Item $report.FullName $target -Force
    Write-Output "REPORT: $($report.FullName)"
    Get-Content $report.FullName | Select-String -Pattern "Average FPS|1% low|Worst frame|Worst 1-second|Visible radius|Simulation distance|Dynamic resolution|Effective entity cull|Governor:|Culling:|Section update|Mixin mode|Measured:" | ForEach-Object { $_.Line }
    Write-Output "SAVED: $target"
    if ($Spark) {
        Start-Sleep -Seconds 18
        $sparkDir = Join-Path (Get-Location) "run\config\spark"
        $profile = Get-ChildItem $sparkDir -Filter "*.sparkprofile" -ErrorAction SilentlyContinue |
            Sort-Object LastWriteTime -Descending |
            Select-Object -First 1
        if ($profile) {
            $profileTarget = Join-Path $resultsDir ("{0}-{1}.sparkprofile" -f $Label, (Get-Date -Format "yyyyMMdd-HHmmss"))
            Copy-Item $profile.FullName $profileTarget -Force
            Write-Output "SPARK: $profileTarget"
        } else {
            Write-Output "SPARK: no profile written to $sparkDir"
        }
    }
    Start-Sleep -Seconds 2
}
