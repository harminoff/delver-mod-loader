# Harminoff's Mod Loader: the plan all six repositories work to

Written 2026-12-26, from what the user decided that day. The aim, in the user's words: "We want no other apps,
everything moved to delver itself."

## What a player does

1. Subscribes to any of our mods. Steam offers Harminoff's Mod Loader with it (a required item).
2. Once, on Windows: in Steam, right-click Delver > Manage > Browse local files, click `steamapps` in the address bar,
   open `workshop > content > 249630 > <loader id>` and double-click `Install.cmd`. No command to paste, no path to edit.
   Once, on Steam Deck: Properties > Compatibility, force the current stable Proton. Then, in Desktop Mode, paste in Konsole:
   `bash ~/.local/share/Steam/steamapps/workshop/content/249630/<loader id>/install.sh`
3. Presses Play in Steam. No launch options, no shortcut, no other program, for good.
4. Everything else is inside Delver: a **Mod Tools** button on the main menu.

## The five mods

| Mod | Repository (`C:\Programming\Repos\...`) | Workshop item |
|---|---|---|
| Harminoff's Mod Loader | `Delver Mod Loader` (this one) | made at its first upload |
| Delver HD | `Delver Texture Mods` | 3848328436 |
| Delver Multiplayer | `Delver Multiplayer` | 3855135530 |
| Doom Delver | `Doom Delver` | 3845461548 |
| Delver Diorama | `Delver 2d` | 3854631296 |
| Delver: Expeditions | `Delver Floors` | 3857804938 (**not to be updated on Steam yet, nor its page or required items**) |

All are public on the Workshop. All GitHub repositories are private and stay so.

## How the loader gets in (proved on Windows, 2026-12-26)

`delver.exe` is a Launch4j launcher. It reads `delver.l4j.ini` beside it and puts what is there on Java's command line. With

    -javaagent:<our jar>

in it, and an agent whose `premain` calls `ModManager.setScriptingApi(new Loader())`, a mod's code ran with the game's
own untouched `delver.jar`. With the older loader patched into `delver.jar` as well, the test mod still started once only
(the older `Boot` sets its own `Loader` after ours; both are the class `delvermods.loader.Loader`).

- Two files go into Delver's folder: `delver.l4j.ini` and the loader's jar. Nothing of the game's is changed.
- If the ini is there and the jar is not, Java does not start and neither does the game. So: the jar goes in first and
  the ini last; uninstalling takes the ini line out first and the jar last.
- An ini that is already there is not ours to throw away: add our line, keep the others.
- **How another program knows it is in**: Delver's folder has a `delver.l4j.ini` with a line that, without its quotes, starts with
  `-javaagent:` and names a jar that is there and holds `delvermods/loader/Loader.class`. The line we write is
  `-javaagent:"%EXEDIR%\HarminoffModLoader.jar"`; `%EXEDIR%` is Delver's folder. Go by the class in the jar, not the jar's name.
  This shape stays. (Expeditions' `GameFolder.agentIn` reads it so.) A mod that is running has no need to ask: code mods are on.
- Under Proton the same `delver.exe` runs, so the same two files should do. Not tried yet: the user will try it on their Deck.
- The native Linux Delver has no `delver.exe`: `install.sh` says to force Proton when there is none.

## Players who have our mods today must not be broken

1. **The old setup jars stay where they are, for good**: `setup\CustomGameSetup.jar`, `setup\DelverMultiplayerSetup.jar`,
   `DelverHD\DelverHD.jar`, each still answering `launch <Steam's command>`. Players' launch options name them. With the
   file gone, Java fails and Delver does not start at all.
2. A player with an older loader in `delver.jar` need do nothing: everything goes on working, Mod Tools too, once they
   are subscribed to the loader item. So Mod Tools is an ordinary code mod in the loader item (its `java` folder), never
   a part of the jar that is installed.
3. A mod must not fall over when the loader item is not there (an older subscriber who never saw it): it leaves its
   tools out and says once in its log why.
4. Whatever asks "is a code mod loader in?" must know both ways: patched into `delver.jar`, or our ini line and jar.

## Mod Tools: what the loader item gives the mods

An ordinary code mod in the loader item, package `harminoff.modtools`, Java 8. A **Mod Tools** button on the main menu (it
works with the mouse and a controller, and shares the row with the other mods' buttons) opens a window in the game's own
look that lists the tools of the mods that are switched on.

**Telling it about a tool.** A mod has a file `tools/modtools.json` in its own folder:

    {"tools": [{"name": "Import Doom maps", "about": "One line saying what it is for.", "window": "doomdelver.tools.ImportWindow", "order": 10}]}

`window` is a class in the mod's `java` folder that extends `harminoff.modtools.ToolWindow` and has a constructor with no
arguments. It is looked up only when the player opens it, so the order mods are loaded in does not matter.

**What it can use** (compiled against the loader's classes, which are on the class path when the loader item is on):

- `ToolWindow`: a window of the game's (`WindowOverlay`) with rows made easily: a heading, a line of text, a button, a tick
  box, a choice of several, a slider, a line to type in, a scrolling list. All of them work with the mouse, the keys and a
  controller, and fit at 1280 by 800.
- `FilePicker`: choose a file or a folder inside the game. It starts in the last folder used, else Downloads. Under Proton the
  player's own files are at `Z:\home\deck`, and that is where it starts there (the environment has `SteamDeck=1` on a Deck).
- `Job`: long work in a process of its own, on the Java the game runs on (`java.home`), without a window
  (`-Djava.awt.headless=true`), so that a bad file can't bring the game down and the game's own classes can be used with
  their single instances untouched. The work says how it goes on its output, a line at a time:
  `@progress 0.42 what it is doing`, `@done what was done`, `@failed why, in words for the player`; any other line goes in the log.
  The window shows a bar and can stop it. The game goes on meanwhile.

The exact names and signatures are in `API.md`, written first, with the classes behind it, so that the HD and Doom
threads can build against them.

## What each mod does

**Loader (this repository).** The installers and uninstallers, the agent, Mod Tools, `API.md`, a build script, tests in a
throwaway copy of the game, the Workshop page (with a picture of the folder and `Install.cmd` in it), a package script and
an upload script, and `tools\workshop\SetRequired` (below).

**Delver HD.** The app goes. Everything it does that the game does not already (settings, presets and choosing a look are in
the game since 2026-12-13) moves into Mod Tools windows: converting a Minecraft pack, deleting a converted pack, making maps
for the game's own and Doom's textures, the config kept with each look, which other mods get along. Its launch line's work
moves into the mod: the HD filter chosen the first time (and left alone if the player then turns it off), a second copy
switched off, settings put back after an update. On a Deck with nothing chosen yet, it starts with the Handheld preset.
`DelverHD.jar` stays, for `launch` and as the converter's helper, with no window; the Start menu shortcut it once made is taken away.

**Doom Delver.** The importer's window goes; importing, listing, renaming, reordering, removing and updating maps, the
Doom textures, sprites, sounds and music, and switching on the mods it needs move into Mod Tools windows. The work is done
by the importer's own classes as a `Job` (`MyMaps` can already be run without its window). It gets an upload script.

**Delver Multiplayer and Delver Diorama.** The page and README tell the new setup. Multiplayer's setup jar stays.

**Delver: Expeditions.** The page and README tell the new setup, and the notice board and quest log work with a
controller. It is merged but **not** uploaded.

## Required on Steam

Each mod's item lists the loader as a required item: Steam's `ISteamUGC::AddDependency(parent, child)`. The Steam library
that comes with Delver is too old to have it. Newer copies of `steam_api64.dll` in other games on this PC do (for one,
`steamapps\common\Balatro\steam_api64.dll`): the script takes the path of one and never copies it into a repository.

## Order

Loader first: merged, uploaded public, its id known. Then Delver HD, Multiplayer, Doom Delver and Diorama, each merged,
uploaded and given its required item. Expeditions is merged only. The conductor thread ("Steam Deck mod support", in
the Delver Floors project) merges and uploads; the other threads stop at an open pull request that is ready to merge.

## Rules for every thread

- Never change the player's real game (`C:\Program Files (x86)\Steam\steamapps\common\Delver`), its saves or the
  Workshop folders: read and copy from them only. Try things in a throwaway copy inside your own worktree, git-ignored, without
  `steam_appid.txt`, so that Steam does not start with it. Other threads' games run at the same time: stop only the ones you started,
  by the folder they run from, and use ports of your own.
- No game code or art, and no Steam library, in any repository. The decompiled game is read-only, at
  `C:\Programming\Repos\Doom Delver\reference\delver-decompiled`.
- Work only in your own repository's worktree. Don't touch the main checkouts: some hold the user's unfinished changes.
- Nothing is uploaded to Steam and nothing is merged by a worker thread.
- Say in the pull request what was tried, and what was not. Look at a picture of every window you make.
- Plain words and British spelling for anything a player reads. Match each repository's own style and `CLAUDE.md`.
