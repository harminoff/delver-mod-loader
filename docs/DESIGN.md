# How it is made, and why

Decided on 2026-12-26. The aim: no app beside the game, everything inside Delver itself.

## What a player does

1. Subscribes to any of our mods. Steam offers Harminoff's Mod Loader with it (a required item).
2. Once: double-clicks `Install.cmd` in the item's folder, or runs `install.sh` on a Steam Deck.
3. Presses Play in Steam. No launch options, no shortcut, no other program, for good.
4. Everything else is inside Delver: a **Mod Tools** button on the main menu.

## The mods

| Mod | Repository | Workshop item |
|---|---|---|
| Harminoff's Mod Loader | `delver-mod-loader` (this one) | 3863781492 |
| Delver HD | `delver-texture-mods` | 3848328436 |
| Delver Multiplayer | `delver-multiplayer` | 3855135530 |
| Doom Delver | `doom-delver` | 3845461548 |
| Delver Diorama | `DelverDiorama` | 3854631296 |
| Delver: Expeditions | `delver-floors` | 3857804938 |

## How the loader gets in

`delver.exe` is a Launch4j launcher. It reads `delver.l4j.ini` beside it and puts what is there on Java's command line. With

    -javaagent:<our jar>

in it, and an agent whose `premain` calls `ModManager.setScriptingApi(new Loader())`, a mod's code runs with the game's
own untouched `delver.jar`. With the older loader patched into `delver.jar` as well, a mod still starts once only
(the older `Boot` sets its own `Loader` after ours; both are the class `delvermods.loader.Loader`).

- Two files go into Delver's folder: `delver.l4j.ini` and the loader's jar. Nothing of the game's is changed.
- If the ini is there and the jar is not, Java does not start and neither does the game. So: the jar goes in first and
  the ini last; uninstalling takes the ini line out first and the jar last.
- An ini that is already there is not ours to throw away: add our line, keep the others.
- **How another program knows it is in**: Delver's folder has a `delver.l4j.ini` with a line that, without its quotes, starts with
  `-javaagent:` and names a jar that is there and holds `delvermods/loader/Loader.class`. The line we write is
  `-javaagent:"%EXEDIR%\HarminoffModLoader.jar"`; `%EXEDIR%` is Delver's folder. Go by the class in the jar, not the jar's name.
  This shape stays. (Expeditions' `GameFolder.agentIn` reads it so.) A mod that is running has no need to ask: code mods are on.
- Under Proton the same `delver.exe` runs, so the same two files should do. Not tried yet.
- The native Linux Delver has no `delver.exe`: `install.sh` says to force Proton when there is none.

## Players set up before the loader must not be broken

1. **The old setup jars stay where they are, for good**: `setup\CustomGameSetup.jar`, `setup\DelverMultiplayerSetup.jar`,
   `DelverHD\DelverHD.jar`, each still answering `launch <Steam's command>`. Players' launch options name them. With the
   file gone, Java fails and Delver does not start at all.
2. A player with an older loader in `delver.jar` need do nothing: everything goes on working, Mod Tools too, once they
   are subscribed to the loader item. So Mod Tools is an ordinary code mod in the loader item (its `java` folder), never
   a part of the jar that is installed.
3. A mod must not fall over when the loader item is not there: it leaves its tools out and says once in its log why.
4. Whatever asks "is a code mod loader in?" must know both ways: patched into `delver.jar`, or our ini line and jar.

## Mod Tools

An ordinary code mod in the loader item, package `harminoff.modtools`, Java 8. Its button on the main menu opens a list of the tools of
the mods that are switched on. A mod names its tools in `tools/modtools.json`; a tool's window class is looked up only when the
player opens it, so the order mods are loaded in does not matter. Long work runs as a `Job`, a process of its own on the
game's Java, so that a bad file can't bring the game down. `API.md` has the exact names.

## Required items on Steam

Each mod's item lists the loader as a required item: Steam's `ISteamUGC::AddDependency(parent, child)`. The Steam library
that comes with Delver is too old to have it. Newer copies of `steam_api64.dll` that come with other games do:
`tools\set-required.ps1` takes the path of one, and never copies it into a repository.

## Rules for all six repositories

- Never change the player's real game, its saves or the Workshop folders: read and copy from them only. Try things in a throwaway
  copy, git-ignored, without `steam_appid.txt`, so that Steam does not start with it. Stop only the games you started, known by the
  folder they run from.
- No game code or art, and no Steam library, in any repository. The decompiled game is read-only reference, made on your own PC
  by `tools\setup-reference.ps1` of `doom-delver`.
- Nothing goes to the Steam Workshop unless the maintainer asks for it.
- Say what was tried, and what was not. Look at a picture of every window you make.
- Plain words and British spelling for anything a player reads. Match each repository's own style and `AGENTS.md`.
