# Makes the folder to upload to the Steam Workshop: Harminoff's Mod Loader as a subscriber gets it, and checks it.
#
#   .\tools\package-workshop.ps1                  # writes dist\Workshop\HarminoffModLoader
#   .\tools\package-workshop.ps1 -OutDir D:\up    # somewhere else
#
# What goes in, and nothing else:
#   java\main.txt, java\harminoff\modtools\*.class    Mod Tools, compiled by tools\build.ps1 (no source)
#   HarminoffModLoader.jar                            the loader, a Java agent, and the installer in it
#   Install.cmd, Uninstall.cmd, install.sh, uninstall.sh
#   modInfo.json                                      item\modInfo.json: the title, and the item's id once there is one
#   modPreview.png, README.txt                        from workshop\, the id put into README.txt once there is one
#   version.txt                                       which build this is
#
# The first upload (tools\upload-workshop.ps1 -Create) writes the new item's id into modInfo.json here and in item\:
# commit that, so later uploads update the same item. The version is the first "## " heading of CHANGELOG.md. Lines of
# workshop\README.txt and workshop\description.txt that start with ";;" are notes for whoever edits them, and are left out.
param(
    [string]$OutDir,
    [string]$GameDir = "C:\Program Files (x86)\Steam\steamapps\common\Delver"
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
if (-not $OutDir) { $OutDir = Join-Path $repo 'dist\Workshop\HarminoffModLoader' }
$item = Join-Path $repo 'item'

Push-Location $repo
try {
    $commit = (git rev-parse --short HEAD).Trim()
    $dirty = git status --porcelain -- src item workshop tools CHANGELOG.md
    if ($dirty) {
        Write-Host "Note: there are changes not committed; they ARE in this build (it is made from the working copy):"
        $dirty | ForEach-Object { Write-Host "   $_" }
        $commit += ' with changes not committed'
    }
} finally {
    Pop-Location
}
$heading = Select-String -LiteralPath (Join-Path $repo 'CHANGELOG.md') -Pattern '^##\s+(\S+)' | Select-Object -First 1
if (-not $heading) { throw "CHANGELOG.md has no '## <version>' heading" }
$version = "Harminoff's Mod Loader $($heading.Matches[0].Groups[1].Value), built $((Get-Date).ToString('yyyy-MM-dd HH:mm')), commit $commit"

# The id: committed in item\, or still only in the upload folder (an upload that went wrong after the item was made).
$info = [IO.File]::ReadAllText((Join-Path $item 'modInfo.json'))
$id = $null
foreach ($text in $info, $(if (Test-Path -LiteralPath (Join-Path $OutDir 'modInfo.json')) { [IO.File]::ReadAllText((Join-Path $OutDir 'modInfo.json')) })) {
    if (-not $text) { continue }
    $at = [regex]::Match($text, '"?workshopId"?\s*:\s*"?(\d+)')
    if ($at.Success) { $info = $text; $id = $at.Groups[1].Value; break }
}
function Fill([string]$text) {
    $lines = ($text -replace "`r`n", "`n") -split "`n" | Where-Object { $_ -notmatch '^\s*;;' }
    $filled = ($lines -join "`n").Trim() + "`n"
    if ($id) { $filled = $filled.Replace('{ITEM_ID}', $id) }
    return $filled
}

# Built afresh, so what goes up is what the code is now. It stops if the Loader class is not the one the other mods carry.
& (Join-Path $PSScriptRoot 'build.ps1') -GameDir $GameDir | Out-Null

if (Test-Path -LiteralPath $OutDir) { Remove-Item -LiteralPath $OutDir -Recurse -Force }
New-Item -ItemType Directory -Force $OutDir | Out-Null
Copy-Item -Recurse (Join-Path $item 'java') $OutDir
foreach ($file in 'HarminoffModLoader.jar', 'Install.cmd', 'Uninstall.cmd', 'install.sh', 'uninstall.sh') { Copy-Item (Join-Path $item $file) $OutDir }
Copy-Item (Join-Path $repo 'workshop\modPreview.png') $OutDir
$utf8 = New-Object System.Text.UTF8Encoding($false)
$readme = Fill ([IO.File]::ReadAllText((Join-Path $repo 'workshop\README.txt')))
[IO.File]::WriteAllText((Join-Path $OutDir 'README.txt'), ($readme -replace "`n", "`r`n"), $utf8)
[IO.File]::WriteAllText((Join-Path $OutDir 'version.txt'), "$version`r`n", $utf8)
[IO.File]::WriteAllText((Join-Path $OutDir 'modInfo.json'), $info, $utf8)

# ---- Checks ------------------------------------------------------------------------------------------------
$problems = New-Object System.Collections.Generic.List[string]
$files = @(Get-ChildItem -Recurse -File $OutDir)
$names = @($files | ForEach-Object { $_.FullName.Substring($OutDir.Length + 1) })
$wanted = 'java\main.txt', 'java\harminoff\modtools\ModTools.class', 'java\harminoff\modtools\ToolWindow.class', 'HarminoffModLoader.jar', 'Install.cmd', 'Uninstall.cmd',
    'install.sh', 'uninstall.sh', 'modInfo.json', 'modPreview.png', 'README.txt', 'version.txt'
foreach ($must in $wanted) { if ($names -cnotcontains $must) { $problems.Add("missing $must") } }
foreach ($name in $names) {
    if ($wanted -cnotcontains $name -and $name -notmatch '^java\\harminoff\\modtools\\[\w$]+\.class$') { $problems.Add("does not belong in the upload: $name") }
}
if (-not (Select-String -LiteralPath (Join-Path $OutDir 'java\main.txt') -Pattern '^\s*harminoff\.modtools\.ModTools\s*$' -Quiet)) { $problems.Add("java\main.txt does not name harminoff.modtools.ModTools") }

# Every class for Java 8 (class file version 52 or lower), those in the jar too.
function ClassVersion([byte[]]$bytes) {
    if ($bytes.Length -lt 8 -or $bytes[0] -ne 0xCA -or $bytes[1] -ne 0xFE) { return 999 }
    return [int]$bytes[6] * 256 + [int]$bytes[7]
}
foreach ($class in ($files | Where-Object { $_.Extension -eq '.class' })) {
    if ((ClassVersion ([IO.File]::ReadAllBytes($class.FullName))) -gt 52) { $problems.Add("$($class.Name) is not a Java 8 class") }
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::OpenRead((Join-Path $OutDir 'HarminoffModLoader.jar'))
$inJar = @()
try {
    foreach ($entry in $zip.Entries) {
        $inJar += $entry.FullName
        if (-not $entry.FullName.EndsWith('.class')) { continue }
        $stream = $entry.Open(); $memory = New-Object IO.MemoryStream
        try { $stream.CopyTo($memory) } finally { $stream.Close() }
        if ((ClassVersion $memory.ToArray()) -gt 52) { $problems.Add("the jar's $($entry.FullName) is not a Java 8 class") }
    }
} finally { $zip.Dispose() }
# The first is how the other mods' setups know that a loader is in (docs\DESIGN.md).
foreach ($must in 'delvermods/loader/Loader.class', 'harminoff/loader/Agent.class', 'harminoff/loader/Installer.class') { if ($inJar -cnotcontains $must) { $problems.Add("the jar lacks $must") } }

# Bash needs LF alone, cmd both.
foreach ($file in 'install.sh', 'uninstall.sh') { if ([IO.File]::ReadAllText((Join-Path $OutDir $file)).Contains("`r")) { $problems.Add("$file has Windows line endings: bash would not run it") } }
foreach ($file in 'Install.cmd', 'Uninstall.cmd') { if ([regex]::IsMatch([IO.File]::ReadAllText((Join-Path $OutDir $file)), "(?<!`r)`n")) { $problems.Add("$file has line endings without CR: labels may not be found") } }

function PngSize([string]$path) {
    $b = [IO.File]::ReadAllBytes($path)
    if ($b.Length -lt 24 -or $b[1] -ne 0x50 -or $b[2] -ne 0x4E -or $b[3] -ne 0x47) { return @(0, 0, $b.Length) }
    return @((([int]$b[16] -shl 24) -bor ([int]$b[17] -shl 16) -bor ([int]$b[18] -shl 8) -bor $b[19]), (([int]$b[20] -shl 24) -bor ([int]$b[21] -shl 16) -bor ([int]$b[22] -shl 8) -bor $b[23]), $b.Length)
}
$png = PngSize (Join-Path $OutDir 'modPreview.png')
if ($png[0] -eq 0 -or $png[0] -ne $png[1] -or $png[2] -ge 1MB) { $problems.Add("modPreview.png is to be a square PNG under 1 MB, not $($png[0]) by $($png[1]), $($png[2]) bytes") }
if ($id -and $readme.Contains('{ITEM_ID}')) { $problems.Add('README.txt still has {ITEM_ID} in it') }
$bytes = [Text.Encoding]::UTF8.GetByteCount((Fill ([IO.File]::ReadAllText((Join-Path $repo 'workshop\description.txt')))).Trim())
if ($bytes -ge 7900) { $problems.Add("workshop\description.txt is $bytes bytes; Steam takes under 8000") }

Write-Host ""
Write-Host "Upload folder: $OutDir"
foreach ($file in ($files | Where-Object { $_.Extension -ne '.class' })) { Write-Host ("  {0,-30} {1,9:N0} bytes" -f $file.FullName.Substring($OutDir.Length + 1), $file.Length) }
Write-Host ("  {0,-30} {1,9:N0} bytes" -f 'java\...\*.class', ($files | Where-Object { $_.Extension -eq '.class' } | Measure-Object Length -Sum).Sum)
Write-Host "Build: $version"
Write-Host "Description: $bytes bytes"
if ($id) { Write-Host "Workshop item: $id" } else { Write-Host "Workshop item: none yet (the first upload makes one, and fills in {ITEM_ID})" }
if ($problems.Count) { foreach ($problem in $problems) { Write-Host "PROBLEM: $problem" }; exit 1 }
Write-Host "Checked: everything is there and nothing else, no source, every class is Java 8, the line endings and the preview are right."
exit 0
