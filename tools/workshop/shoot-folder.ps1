# Takes test\shots\page-folder.png: a File Explorer window on the packaged item (dist\Workshop\HarminoffModLoader), with
# Install.cmd picked out. The picture shows names from this PC: MakePictures.java takes only the list of files from it.
$ErrorActionPreference = 'Stop'
$root = Split-Path (Split-Path $PSScriptRoot)
Add-Type -AssemblyName System.Drawing
Add-Type @"
using System; using System.Runtime.InteropServices;
public class Shoot {
    [DllImport("user32.dll")] public static extern bool PrintWindow(IntPtr window, IntPtr on, uint how);
    [DllImport("user32.dll")] public static extern bool MoveWindow(IntPtr window, int x, int y, int wide, int high, bool draw);
    [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
}
"@
[Shoot]::SetProcessDPIAware() | Out-Null
$folder = (Resolve-Path -LiteralPath (Join-Path $root 'dist\Workshop\HarminoffModLoader')).Path
$shell = New-Object -ComObject Shell.Application
$shell.Open($folder)
Start-Sleep 4
$window = @($shell.Windows() | Where-Object { $_.Document.Folder.Self.Path -eq $folder })[0]
$window.Document.CurrentViewMode = 4   # details
$handle = [IntPtr]$window.HWND
[Shoot]::MoveWindow($handle, 100, 100, 1500, 900, $true) | Out-Null
Start-Sleep 1
$install = @($window.Document.Folder.Items() | Where-Object { $_.Path -like '*\Install.cmd' })[0]
$window.Document.SelectItem($install, 29)   # picked out, and no other
Start-Sleep 1
$picture = New-Object Drawing.Bitmap 1500, 900
$on = [Drawing.Graphics]::FromImage($picture)
$dc = $on.GetHdc()
[Shoot]::PrintWindow($handle, $dc, 2) | Out-Null
$on.ReleaseHdc($dc)
$picture.Save((Join-Path $root 'test\shots\page-folder.png'))
$window.Quit()
