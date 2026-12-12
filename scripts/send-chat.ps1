param(
    [Parameter(Mandatory = $true, Position = 0, ValueFromRemainingArguments = $true)]
    [string[]]$Command
)

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Windows.Forms
Add-Type @"
using System;
using System.Runtime.InteropServices;
public static class FpsMaxxChatWin32 {
    [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr hWnd);
    [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr hWnd, int nCmdShow);
}
"@

$mc = Get-Process java, javaw -ErrorAction SilentlyContinue |
    Where-Object { $_.MainWindowTitle -like "Minecraft*" } |
    Select-Object -First 1
if (-not $mc) { throw "Minecraft window not found" }

$hwnd = $mc.MainWindowHandle
[FpsMaxxChatWin32]::ShowWindow($hwnd, 9) | Out-Null
[FpsMaxxChatWin32]::SetForegroundWindow($hwnd) | Out-Null
Start-Sleep -Milliseconds 500

$text = $Command -join " "
Set-Clipboard -Value $text
[System.Windows.Forms.SendKeys]::SendWait("t")
Start-Sleep -Milliseconds 450
# Clear any stale chat text left by a previous aborted send.
for ($i = 0; $i -lt 80; $i++) { [System.Windows.Forms.SendKeys]::SendWait("{BACKSPACE}") }
Start-Sleep -Milliseconds 150
[System.Windows.Forms.SendKeys]::SendWait("^v")
Start-Sleep -Milliseconds 350
[System.Windows.Forms.SendKeys]::SendWait("{ENTER}")
Start-Sleep -Milliseconds 900
Write-Output "Sent: $text"
