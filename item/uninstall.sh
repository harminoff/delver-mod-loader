#!/usr/bin/env bash
# Takes Harminoff's Mod Loader out of Delver's folder again. In a terminal:
#
#   bash uninstall.sh                      from this item's own folder: it finds Delver from there, on a memory card too
#   bash uninstall.sh "/path/to/Delver"    or it is told
#
# The line in delver.l4j.ini goes first and the jar last: with the line there and no jar, Delver would not start. Other
# lines in the ini are kept; an ini with nothing else in it is deleted.
set -u
export LC_ALL=C
JAR=HarminoffModLoader.jar
INI=delver.l4j.ini
MINE='^[[:space:]]*-javaagent:.*harminoffmodloader\.jar'

fail() {
    printf '\nNOT REMOVED. %s\n' "$1" >&2
    rm -f -- "${GAME:-/nowhere}/$INI.new"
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
GAME=$(cd -- "$WANTED" 2>/dev/null && pwd -P) || { GAME=; fail "Delver was not found at $WANTED. Start this from its own folder in Steam's Workshop folder, or give Delver's folder after it."; }
printf "Delver's folder: %s\n" "$GAME"
[ -f "$GAME/delver.jar" ] || [ -f "$GAME/$INI" ] || [ -f "$GAME/$JAR" ] || fail "There is no Delver in that folder."
running && fail "Delver is running. Close it, and run this again."

if [ ! -e "$GAME/$JAR" ] && ! grep -a -i -q -- "$MINE" "$GAME/$INI" 2>/dev/null; then
    printf "\nHarminoff's Mod Loader was not in this Delver: there was nothing to remove.\n"
    exit 0
fi
if [ -f "$GAME/$INI" ] && grep -a -i -q -- "$MINE" "$GAME/$INI"; then
    if grep -a -i -v -- "$MINE" "$GAME/$INI" | grep -a -q '[^[:space:]]'; then
        grep -a -i -v -- "$MINE" "$GAME/$INI" >"$GAME/$INI.new" && mv -f -- "$GAME/$INI.new" "$GAME/$INI" || fail "$INI could not be changed."
    else
        rm -f -- "$GAME/$INI" || fail "$INI could not be deleted."
    fi
fi
rm -f -- "$GAME/$JAR" || fail "$JAR could not be deleted."

printf '\nREMOVED. Delver starts as it did before.\n'
printf "If Delver's launch options in Steam have a line from an older mod's own setup, take that line out BEFORE you\n"
printf 'unsubscribe from the mod it names, or Delver will not start from Steam.\n'
