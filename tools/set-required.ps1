# Makes one Workshop item require another, so that Steam offers the second to whoever subscribes to the first.
#
#   .\tools\set-required.ps1 -Dll <steam_api64.dll> -Item 3848328436 -Needs <the loader's id> -Plan     # asks Steam nothing
#   .\tools\set-required.ps1 -Dll <steam_api64.dll> -Item 3848328436 -List                               # what it requires now
#   .\tools\set-required.ps1 -Dll <steam_api64.dll> -Item 3848328436 -Needs <the loader's id>            # sets it
#   .\tools\set-required.ps1 -Dll <steam_api64.dll> -Item 3848328436 -Needs <the loader's id> -Remove    # and takes it away
#
# The Steam library Delver ships is too old for this. -Dll is the path of a newer one that came with another game, such as
# "C:\Program Files (x86)\Steam\steamapps\common\Balatro\steam_api64.dll". It is used where it is, never copied.
# Without -Needs, the loader's own id is taken, once item\modInfo.json has it. Steam must be running and signed in to the
# account that owns -Item (Steam shows that account as playing Delver for a moment). Needs Java 22 or later on the path.
param(
    [Parameter(Mandatory = $true)][string]$Dll,
    [Parameter(Mandatory = $true)][string]$Item,
    [string]$Needs,
    [switch]$List,
    [switch]$Plan,
    [switch]$Remove
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
if (-not $Needs) {
    $at = [regex]::Match((Get-Content -Raw (Join-Path $root 'item\modInfo.json')), '"?workshopId"?\s*:\s*"?(\d+)')
    if ($at.Success) { $Needs = $at.Groups[1].Value }
}
$Dll = (Resolve-Path -LiteralPath $Dll).Path
$run = Join-Path $root 'build\workshop\run'
New-Item -ItemType Directory -Force $run | Out-Null
$appId = Join-Path $run 'steam_appid.txt'
if ($Plan) { if (Test-Path -LiteralPath $appId) { Remove-Item -LiteralPath $appId } } else { [IO.File]::WriteAllText($appId, '249630') }

$arguments = @('--dll', $Dll, '--item', $Item)
if ($Needs) { $arguments += @('--needs', $Needs) }
if ($List) { $arguments += '--list' }
if ($Plan) { $arguments += '--plan' }
if ($Remove) { $arguments += '--remove' }
Push-Location $run
try { & java --enable-native-access=ALL-UNNAMED (Join-Path $PSScriptRoot 'workshop\SetRequired.java') @arguments; $code = $LASTEXITCODE } finally { Pop-Location }
exit $code
