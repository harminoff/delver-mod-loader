# Plays a script of tests\ in the test copy (make-test-copy.ps1 makes it), and says whether all it looked for was there.
# Its pictures go in test\shots, and what the game said in test\<name>.log.
#
#   .\tools\run-test.ps1 windows
param(
    [Parameter(Mandatory = $true)][string]$Name,
    [int]$Seconds = 240
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$copy = Join-Path $root 'test\game'
$java = Join-Path $copy 'jre-x64-windows\bin\java.exe'
$log = Join-Path $root "test\$Name.log"
$temp = Join-Path $root 'test\tmp'
New-Item -ItemType Directory -Force $temp | Out-Null
$env:MODTOOLS_SCRIPT = Join-Path $root "tests\$Name.txt"
$env:MODTOOLS_SHOTS = Join-Path $root 'test\shots'
if (-not (Test-Path $env:MODTOOLS_SCRIPT)) { throw "There is no tests\$Name.txt" }
try {
    $game = Start-Process -FilePath $java -WorkingDirectory $copy -PassThru -NoNewWindow -RedirectStandardOutput $log -RedirectStandardError "$log.err" `
        -ArgumentList '-Xmx884m', '-Djava.io.tmpdir=../tmp', '-javaagent:HarminoffModLoader.jar', '-jar', 'delver.jar'
    if (-not $game.WaitForExit($Seconds * 1000)) {
        $game.Kill()   # the one started here, and no other
        Write-Host "The game was still running after $Seconds seconds and was stopped."
    }
} finally {
    Remove-Item Env:MODTOOLS_SCRIPT, Env:MODTOOLS_SHOTS
}
$said = Get-Content $log | Where-Object { $_ -match '^\[(driver|modtools|modloader)\]' }
$said
if (Test-Path "$log.err") { Get-Content "$log.err" | Select-Object -First 30 }
if (-not ($said -match '\[driver\] PASSED')) { exit 1 }
