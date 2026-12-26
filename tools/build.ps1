# Compiles Harminoff's Mod Loader against the game's own untouched jar, and makes:
#   item\java\harminoff\modtools   Mod Tools, the code mod in the Workshop item (item\java\main.txt starts it)
#   item\HarminoffModLoader.jar    what goes in Delver's folder: the code mod loader, as a Java agent, and the installer
#   build\modtools.jar             the same Mod Tools classes in one file, for another mod to compile against
#
#   .\tools\build.ps1
#   .\tools\build.ps1 -ApiTo "C:\some\mod\lib\modtools.jar"     (also copies build\modtools.jar there)
param(
    [string]$GameDir = "C:\Program Files (x86)\Steam\steamapps\common\Delver",
    [string]$ApiTo
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$gameJar = Join-Path $GameDir 'delver.jar.original'
if (-not (Test-Path -LiteralPath $gameJar)) { $gameJar = Join-Path $GameDir 'delver.jar' }
if (-not (Test-Path -LiteralPath $gameJar)) { throw "delver.jar not found in $GameDir (pass -GameDir)" }

$build = Join-Path $root 'build'
$classes = Join-Path $build 'loader'
foreach ($old in $classes, (Join-Path $root 'item\java\harminoff')) { if (Test-Path $old) { Remove-Item -Recurse -Force $old } }
New-Item -ItemType Directory -Force $classes | Out-Null

function Compile($from, $to) {
    $sources = @(Get-ChildItem -Recurse -Filter *.java (Join-Path $root $from) | ForEach-Object { $_.FullName })
    & javac -Xlint:-options -XDsuppressNotes --release 8 -encoding UTF-8 -cp $gameJar -d $to @sources
    if ($LASTEXITCODE -ne 0) { throw "javac failed on $from with exit code $LASTEXITCODE" }
}
Compile 'src\loader' $classes
Compile 'src\modtools' (Join-Path $root 'item\java')

# Loader must stay the class the older setups put into delver.jar (Delver HD's, Multiplayer's, Expeditions'), as both can
# be on the class path at once. Its source is a copy of theirs, and this is what it compiles to there.
$loader = (Get-FileHash -Algorithm SHA256 (Join-Path $classes 'delvermods\loader\Loader.class')).Hash
if ($loader -ne 'D1E914907301C05957051F886B2DE7C0C920F5340A2CE8DD0C8B517F95AA954C') {
    throw "delvermods\loader\Loader.class is not the class the other mods carry (sha256 $loader)"
}

$manifest = Join-Path $build 'agent.mf'
[IO.File]::WriteAllText($manifest, "Premain-Class: harminoff.loader.Agent`nMain-Class: harminoff.loader.Installer`nImplementation-Title: Harminoff's Mod Loader`n")
$agent = Join-Path $root 'item\HarminoffModLoader.jar'
& jar --create --file $agent --manifest $manifest -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar failed with exit code $LASTEXITCODE" }
$api = Join-Path $build 'modtools.jar'
& jar --create --file $api -C (Join-Path $root 'item\java') harminoff
if ($LASTEXITCODE -ne 0) { throw "jar failed with exit code $LASTEXITCODE" }
Write-Host "Built item\java, $agent and $api"

if ($ApiTo) {
    New-Item -ItemType Directory -Force (Split-Path $ApiTo) | Out-Null
    Copy-Item -Force $api $ApiTo
    Write-Host "Copied Mod Tools to $ApiTo"
}
