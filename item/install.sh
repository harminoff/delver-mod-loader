#!/usr/bin/env bash
# Harminoff's Mod Loader, for the Windows Delver under Proton (a Steam Deck, or another Linux). In a terminal:
#
#   bash install.sh                      from this item's own folder: it finds Delver from there, on a memory card too
#   bash install.sh "/path/to/Delver"    or it is told
#
# It does what Install.cmd does on Windows. Delver's folder gets two files, and nothing of the game's is changed:
# HarminoffModLoader.jar first, then a line in delver.l4j.ini, which delver.exe reads. If the line were there without the
# jar, Delver would not start. Other lines in the ini are kept.
set -u
export LC_ALL=C
JAR=HarminoffModLoader.jar
INI=delver.l4j.ini
LINE='-javaagent:"%EXEDIR%\HarminoffModLoader.jar"'
MINE='^[[:space:]]*-javaagent:.*harminoffmodloader\.jar'

fail() {
    printf '\nNOT INSTALLED. %s\n' "$1" >&2
    rm -f -- "${GAME:-/nowhere}/$JAR.new" "${GAME:-/nowhere}/$INI.new"
    exit 1
}

# Delver's processes have the way to delver.exe in their command line, Proton's own and the game's.
running() {
    local one words here
    here=$(printf '%s' "$GAME/delver." | tr '[:upper:]\\' '[:lower:]/')
    for one in /proc/[0-9]*/cmdline; do
        words=$(tr '\0\\[:upper:]' ' /[:lower:]' <"$one" 2>/dev/null) || continue
        case $words in *"${here}exe"* | *"${here}jar"*) return 0 ;; esac
    done 2>/dev/null
    return 1
}

HERE=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P) || exit 1
WANTED=${1:-$HERE/../../../../common/Delver}
printf "Harminoff's Mod Loader\n\n"
GAME=$(cd -- "$WANTED" 2>/dev/null && pwd -P) || { GAME=; fail "Delver was not found at $WANTED. Is it installed? Start this from its own folder in Steam's Workshop folder, or give Delver's folder after it."; }
printf "Delver's folder: %s\n" "$GAME"

[ -f "$GAME/delver.exe" ] || fail "This is the Linux Delver, and the mods need the Windows one. In Steam: Delver, Properties, Compatibility, tick Force the use of a specific Steam Play compatibility tool, choose the newest numbered Proton, let Steam download, and run this again."
[ -f "$GAME/delver.jar" ] || fail "delver.jar is missing there. In Steam: Delver, Properties, Installed Files, Verify integrity of game files."
[ -f "$HERE/$JAR" ] || fail "$JAR is not beside this file. Steam may still be downloading the mod: try again in a while."
running && fail "Delver is running. Close it, and run this again."

# Under another name and moved into place, so there is never half a file.
cp -- "$HERE/$JAR" "$GAME/$JAR.new" && mv -f -- "$GAME/$JAR.new" "$GAME/$JAR" || fail "$JAR could not be copied into Delver's folder."
{
    if [ -f "$GAME/$INI" ]; then
        # The others' lines as they are; the last one may lack its end.
        grep -a -i -v -- "$MINE" "$GAME/$INI" | sed -e '$a\'
    fi
    printf '%s\r\n' "$LINE"
} >"$GAME/$INI.new" && mv -f -- "$GAME/$INI.new" "$GAME/$INI" && grep -a -q -F -- "$LINE" "$GAME/$INI" || fail "$INI could not be written in Delver's folder."

printf '\nINSTALLED. Start Delver from Steam as you always do. The main menu has a Mod Tools button now.\n'
printf 'You need not do this again, not even after an update of Delver or of a mod.\n'
