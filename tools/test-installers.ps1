# Tries Install.cmd, Uninstall.cmd, install.sh and uninstall.sh on a throwaway Steam library in test\, laid out as Steam's
# is, with spaces in its path, and starts Delver there by delver.exe, from another working folder, as Steam might. The real
# game is only read. Takes some minutes. Run make-test-copy.ps1 first: its mods are what is started.
#
#   .\tools\test-installers.ps1
param(
    [string]$GameDir = "C:\Program Files (x86)\Steam\steamapps\common\Delver",
    [string]$Bash = "C:\Program Files\Git\bin\bash.exe"
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$copy = Join-Path $root 'test\game'
$library = Join-Path $root "test\a Steam (library) & more"
$game = Join-Path $library 'steamapps\common\Delver'
$item = Join-Path $library 'steamapps\workshop\content\249630\1234567890'
$ini = Join-Path $game 'delver.l4j.ini'
$jar = Join-Path $game 'HarminoffModLoader.jar'
$ours = '-javaagent:"%EXEDIR%\HarminoffModLoader.jar"'
if (-not (Test-Path (Join-Path $copy 'mods'))) { throw "Run tools\make-test-copy.ps1 first" }
$untouched = Join-Path $GameDir 'delver.jar.original'
$patched = Join-Path $GameDir 'delver.jar'
if (-not (Test-Path -LiteralPath $untouched)) { $untouched = $patched; $patched = $null }

if (Test-Path -LiteralPath $library) { Remove-Item -LiteralPath $library -Recurse -Force }
New-Item -ItemType Directory -Force $game, $item | Out-Null
Copy-Item -LiteralPath (Join-Path $GameDir 'delver.exe') $game
Copy-Item -LiteralPath $untouched (Join-Path $game 'delver.jar')
foreach ($folder in 'jre-x64-windows', 'mods') { Copy-Item -LiteralPath (Join-Path $copy $folder) $game -Recurse }
New-Item -ItemType Directory (Join-Path $game 'save') | Out-Null
Copy-Item -LiteralPath (Join-Path $copy 'save\options.txt') (Join-Path $game 'save')
foreach ($file in 'Install.cmd', 'Uninstall.cmd', 'install.sh', 'uninstall.sh', 'HarminoffModLoader.jar') { Copy-Item (Join-Path $root "item\$file") $item }

$script:failures = 0
function Check([string]$what, [bool]$ok) {
    if ($ok) { Write-Host "  ok      $what" } else { $script:failures++; Write-Host "  FAILED  $what" }
}

# Runs one of the item's files as a double-click does, a key pressed at once. Gives its exit code and what it said.
function Run([string]$file, [string]$folder = $item, [string]$argument = '') {
    $out = Join-Path $root 'test\installer.txt'
    $key = Join-Path $root 'test\key.txt'
    [IO.File]::WriteAllText($key, "`r`n")
    $info = @{ WorkingDirectory = $env:TEMP; NoNewWindow = $true; Wait = $true; PassThru = $true; RedirectStandardOutput = $out; RedirectStandardError = "$out.err"; RedirectStandardInput = $key }
    if ($file.EndsWith('.sh')) {
        $line = "`"$($folder.Replace('\', '/'))/$file`""
        if ($argument) { $line += " `"$($argument.Replace('\', '/'))`"" }
        $done = Start-Process $Bash -ArgumentList $line @info
    } else {
        $line = "/c `"`"$folder\$file`""
        if ($argument) { $line += " `"$argument`"" }
        $done = Start-Process "$env:SystemRoot\System32\cmd.exe" -ArgumentList ($line + '"') @info
    }
    $said = ((Get-Content $out) + (Get-Content "$out.err")) -join "`n"
    $said -split "`n" | Where-Object { $_ -match '^(INSTALLED|REMOVED|NOT |Harminoff''s Mod Loader was)' } | ForEach-Object { Write-Host "          $file says: $_" }
    return @{ code = $done.ExitCode; said = $said }
}

# Only what runs from the test library's folder.
function Mine { @(Get-CimInstance Win32_Process | Where-Object { $_.ExecutablePath -and $_.ExecutablePath.StartsWith($game + '\', 'OrdinalIgnoreCase') }) }

function StartGame([string]$script) {
    Remove-Item -LiteralPath (Join-Path $game 'modloader-log.txt') -ErrorAction SilentlyContinue
    $env:MODTOOLS_SCRIPT = Join-Path $root "tests\$script.txt"
    $env:MODTOOLS_SHOTS = Join-Path $root 'test\shots'
    try { Start-Process -FilePath (Join-Path $game 'delver.exe') -WorkingDirectory $env:TEMP | Out-Null }
    finally { Remove-Item Env:MODTOOLS_SCRIPT, Env:MODTOOLS_SHOTS }
}
function Log { if (Test-Path -LiteralPath (Join-Path $game 'modloader-log.txt')) { @(Get-Content -LiteralPath (Join-Path $game 'modloader-log.txt')) } else { @() } }
function Finish { Mine | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }; Start-Sleep 1 }

# The game started by delver.exe: each code mod started once, and the script it plays ended the game by itself.
function StartsMods([string]$what) {
    StartGame 'start'
    Start-Sleep 4
    $until = (Get-Date).AddSeconds(60)
    while (@(Mine).Count -gt 0 -and (Get-Date) -lt $until) { Start-Sleep 1 }
    $ended = @(Mine).Count -eq 0
    Finish
    Check "$what`: the test mod started once" (@(Log | Where-Object { $_ -eq 'Started modtoolsdriver.Driver' }).Count -eq 1)
    Check "$what`: Mod Tools started once" (@(Log | Where-Object { $_ -eq 'Started harminoff.modtools.ModTools' }).Count -eq 1)
    Check "$what`: the main menu was reached, and the game ended by itself" $ended
}

# The game started by delver.exe, still there after a while, and no code mod started.
function StartsPlain([string]$what) {
    StartGame 'start'
    Start-Sleep 15
    Check "$what`: Delver runs" (@(Mine | Where-Object { $_.Name -eq 'javaw.exe' }).Count -ne 0)
    Check "$what`: no code mod was started" (@(Log).Count -eq 0)
    Finish
}
function Ini { if (Test-Path -LiteralPath $ini) { [IO.File]::ReadAllText($ini) } else { $null } }

Write-Host 'Before anything is installed'
StartsPlain 'untouched jar'
$r = Run 'Uninstall.cmd'
Check 'Uninstall.cmd with nothing there: nothing to do' ($r.code -eq 0 -and $r.said -match 'nothing to remove')

$texts = @{}
foreach ($kind in 'cmd', 'sh') {
    $in = if ($kind -eq 'cmd') { 'Install.cmd' } else { 'install.sh' }
    $out = if ($kind -eq 'cmd') { 'Uninstall.cmd' } else { 'uninstall.sh' }
    if ($kind -eq 'sh' -and -not (Test-Path $Bash)) { Write-Host "No bash at $Bash`: the .sh files are not tried"; continue }

    Write-Host "$in and $out"
    $r = Run $in
    Check 'installs' ($r.code -eq 0 -and $r.said -match '(?m)^INSTALLED')
    Check 'the ini is our line and no other' ((Ini) -eq "$ours`r`n")
    Check 'the jar is whole' ((Get-FileHash -LiteralPath $jar).Hash -eq (Get-FileHash (Join-Path $item 'HarminoffModLoader.jar')).Hash)
    StartsMods 'untouched jar'
    $r = Run $in
    Check 'a second time changes nothing' ($r.code -eq 0 -and (Ini) -eq "$ours`r`n")

    if ($kind -eq 'cmd') {
        StartGame 'stay'
        Start-Sleep 12
    } else {
        # Git Bash sees no Windows processes, so a stand-in: one with Proton's way of naming delver.exe in its command line.
        $unix = (& $Bash -c 'cygpath -u "$0"' $game).Trim()
        $stand = Start-Process $Bash -ArgumentList "-c `"sleep 60; true`" `"Z:$($unix.Replace('/', '\'))\delver.exe`"" -NoNewWindow -PassThru
        Start-Sleep 2
    }
    $r = Run $in
    Check 'refuses while Delver is running' ($r.code -eq 1 -and $r.said -match 'Delver is running')
    $r = Run $out
    Check 'refuses to remove while Delver is running' ($r.code -eq 1 -and $r.said -match 'Delver is running' -and (Ini) -eq "$ours`r`n" -and (Test-Path -LiteralPath $jar))
    if ($kind -eq 'cmd') { Finish } else { & taskkill /T /F /PID $stand.Id | Out-Null }

    $r = Run $out
    Check 'removes both files' ($r.code -eq 0 -and $r.said -match '(?m)^REMOVED' -and -not (Test-Path -LiteralPath $ini) -and -not (Test-Path -LiteralPath $jar))
    StartsPlain 'after removing'

    # An ini that was there: our line from an older try in it, a remark, no end to the last line, a letter that is not ASCII.
    $latin = [Text.Encoding]::GetEncoding(28591)
    [IO.File]::WriteAllText($ini, "# m$([char]0xFC)ll`r`n-javaagent:HarminoffModLoader.jar`r`n-Dmodtools.test=kept", $latin)
    $r = Run $in
    $now = [IO.File]::ReadAllText($ini, $latin)
    Check 'the lines of an ini that was there are kept, and ours is in it once' ($r.code -eq 0 -and ($now -replace "`r", '') -eq "# m$([char]0xFC)ll`n-Dmodtools.test=kept`n$ours`n")
    StartsMods 'with other lines in the ini'
    $r = Run $out
    $now = [IO.File]::ReadAllText($ini, $latin)
    Check 'they are still there after removing' ($r.code -eq 0 -and ($now -replace "`r", '') -eq "# m$([char]0xFC)ll`n-Dmodtools.test=kept`n" -and -not (Test-Path -LiteralPath $jar))
    Remove-Item -LiteralPath $ini

    $elsewhere = Join-Path $root 'test\not in Steam\an item'
    New-Item -ItemType Directory -Force $elsewhere | Out-Null
    Copy-Item (Join-Path $item '*') $elsewhere -Force
    $r = Run $in $elsewhere
    Check 'says so when there is no Delver' ($r.code -eq 1 -and $r.said -match 'Delver was not found')
    $r = Run $in $elsewhere $game
    Check "takes Delver's folder when it is given" ($r.code -eq 0 -and (Ini) -eq "$ours`r`n")
    $r = Run $out $elsewhere $game
    Check 'and to remove' ($r.code -eq 0 -and -not (Test-Path -LiteralPath $jar))
}

if ($patched) {
    Write-Host 'A delver.jar with the older loader in it'
    Copy-Item -LiteralPath $patched (Join-Path $game 'delver.jar') -Force
    StartsMods 'older jar alone'
    $r = Run 'Install.cmd'
    StartsMods 'older jar and ours'
    $r = Run 'Uninstall.cmd'
    StartsMods 'older jar, ours removed'
}
if ($script:failures) { Write-Host "$($script:failures) FAILED"; exit 1 }
Write-Host 'PASSED'
