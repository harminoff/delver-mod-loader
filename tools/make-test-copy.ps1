# Makes test\game: a throwaway copy of Delver, with its own untouched jar, this loader as a Java agent, Mod Tools, the
# example mod and the driver that plays the scripts in tests\. The real game is only read. The copy has no
# steam_appid.txt, so Steam stays off and no Workshop mod is found. Run it again after a change.
#
#   .\tools\make-test-copy.ps1
#   .\tools\make-test-copy.ps1 -With 3848328436,3855135530     (copies of those Workshop items too, from this PC)
#   .\tools\make-test-copy.ps1 -NoBroken                       (without the mods whose tools are broken: for pictures)
param(
    [string[]]$With = @(),
    [string]$GameDir = "C:\Program Files (x86)\Steam\steamapps\common\Delver",
    [string]$Copy,
    [switch]$NoBroken
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
if (-not $Copy) { $Copy = Join-Path $root 'test\game' }
& (Join-Path $PSScriptRoot 'build.ps1') -GameDir $GameDir

$gameJar = Join-Path $GameDir 'delver.jar.original'
if (-not (Test-Path -LiteralPath $gameJar)) { $gameJar = Join-Path $GameDir 'delver.jar' }
New-Item -ItemType Directory -Force (Join-Path $Copy 'save'), (Join-Path $root 'test\shots') | Out-Null
if (-not (Test-Path (Join-Path $Copy 'delver.jar'))) {
    Copy-Item $gameJar (Join-Path $Copy 'delver.jar')
    Copy-Item -Recurse (Join-Path $GameDir 'jre-x64-windows') $Copy
}
# Each script starts with every save slot of the copy empty.
Get-ChildItem -LiteralPath (Join-Path $Copy 'save') -Filter 'game_*' | Remove-Item -Force
$appid = Join-Path $Copy 'steam_appid.txt'
if (Test-Path $appid) { Remove-Item -Force $appid }
[IO.File]::WriteAllText((Join-Path $Copy 'save\options.txt'), "{`n`"fullScreen`": false,`n`"musicVolume`": 0,`n`"sfxVolume`": 0,`n`"fpsLimit`": 60`n}`n")
Copy-Item -Force (Join-Path $root 'item\HarminoffModLoader.jar') $Copy

$mods = Join-Path $Copy 'mods'
if (Test-Path $mods) { Remove-Item -Recurse -Force $mods }
New-Item -ItemType Directory -Force $mods | Out-Null
Copy-Item -Recurse (Join-Path $root 'item') (Join-Path $mods 'HarminoffModLoader')
foreach ($made in @{ from = 'example\ModToolsExample'; to = 'ModToolsExample' }, @{ from = 'tests\driver'; to = 'ModToolsDriver' },
        @{ from = 'tests\broken'; to = 'ModToolsBroken' }, @{ from = 'tests\unreadable'; to = 'ModToolsUnreadable' }) {
    if ($NoBroken -and $made.to -in 'ModToolsBroken', 'ModToolsUnreadable') { continue }
    $from = Join-Path $root $made.from
    $java = Join-Path $mods "$($made.to)\java"
    New-Item -ItemType Directory -Force $java | Out-Null
    if (Test-Path (Join-Path $from 'src')) {
    $sources = @(Get-ChildItem -Recurse -Filter *.java (Join-Path $from 'src') | ForEach-Object { $_.FullName })
    & javac -Xlint:-options -XDsuppressNotes --release 8 -encoding UTF-8 -cp "$gameJar;$(Join-Path $root 'build\modtools.jar')" -d $java @sources
    if ($LASTEXITCODE -ne 0) { throw "javac failed on $($made.from)" }
    }
    foreach ($part in 'tools', 'modInfo.json', 'java\main.txt') {
        if (Test-Path (Join-Path $from $part)) { Copy-Item -Recurse -Force (Join-Path $from $part) (Join-Path $mods "$($made.to)\$part") }
    }
}
# Files for the file picker and the jobs to be tried on.
$files = Join-Path $root 'test\files'
New-Item -ItemType Directory -Force (Join-Path $files 'a folder') | Out-Null
$lines = (1..40 | ForEach-Object { "Line $_ of a plain file" }) -join "`n"
$odd = '[ [odd] name ' + [char]0xFC + ' ' + [char]0x65E5 + [char]0x672C + '.txt'
[IO.File]::WriteAllText((Join-Path $files 'plain.txt'), $lines)
[IO.File]::WriteAllText((Join-Path $files $odd), $lines)
[IO.File]::WriteAllText((Join-Path $files 'empty.txt'), '')
[IO.File]::WriteAllBytes((Join-Path $files 'not text.txt'), [byte[]](0xFF, 0xFE, 0xC3, 0x28))
[IO.File]::WriteAllBytes((Join-Path $files 'picture.png'), [byte[]](1..200))
[IO.File]::WriteAllText((Join-Path $files '.hidden.txt'), 'hidden')

foreach ($id in $With) {
    $item = Join-Path $GameDir "..\..\workshop\content\249630\$id"
    Copy-Item -Recurse $item (Join-Path $mods $id)
}
Write-Host "The test copy is $Copy"
