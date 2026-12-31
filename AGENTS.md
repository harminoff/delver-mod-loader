# Harminoff's Mod Loader

Lets **Delver 1.08** (Java 8, libGDX 1.9.9, Steam app 249630) run code mods, and puts their tools in the game under one Mod
Tools button. Delver HD, Delver Multiplayer, Doom Delver, Delver Diorama and Delver: Expeditions build on it.

- `docs/DESIGN.md`: how the loader gets in, what must stay true for players who have it, and the rules of all six repositories.
  Read it first.
- `API.md`: what other mods use. **Version 1 is in use by them: add to it, never change or remove.** Adding: raise
  `ModTools.api()` and say in `API.md` since which version a thing is there.
- `workshop/UPLOAD.md`: uploading, required items, the page's pictures.

## The parts

| | |
|---|---|
| `src/loader/delvermods/loader/Loader.java` | Loads mods' `java` folders. **The same class, byte for byte, as the other mods' setups carry**, since both can be on the class path; `build.ps1` checks its hash. Don't touch it. |
| `src/loader/harminoff/loader/Agent.java` | `premain`: hands the game the Loader. Must never throw, or Java doesn't start. |
| `src/loader/harminoff/loader/Installer.java` | What `Install.cmd` and `Uninstall.cmd` run, on the game's own Java. `item/install.sh` and `item/uninstall.sh` do the same in bash: keep them in step. |
| `src/modtools/harminoff/modtools/` | Mod Tools: an ordinary code mod in the item. |
| `item/` | The Workshop item as far as it is written by hand. `build.ps1` adds the classes and the jar (git-ignored). |
| `example/ModToolsExample` | The mod `API.md` takes its example from. |
| `tests/` | Scripts the driver mod (`tests/driver`) plays in a copy of the game, and mods whose tools are broken. |

## How it gets in

`delver.exe` (Launch4j 3.10) reads `delver.l4j.ini` beside it: `-javaagent:"%EXEDIR%\HarminoffModLoader.jar"`. It puts its own
folder for `%EXEDIR%`, whatever folder it was started from. The quotes are for spaces. **With the line there and the jar gone, Java
does not start and neither does Delver**: the jar goes in first and the line last, and out the other way round.

## Working on it

```powershell
.\tools\make-test-copy.ps1        # builds, and makes test\game, a throwaway copy of the game
.\tools\run-test.ps1 windows      # also: controller, files, more; beside (needs -With ...); page (needs -NoBroken)
.\tools\test-installers.ps1       # after make-test-copy: the installers, and delver.exe with the ini. Four minutes
```

Look at the pictures in `test\shots` after a change to a window: passing says only that the words were there.

- Never change the real game, its saves or the Workshop folders. No `steam_appid.txt` in a test copy. Stop only games you
  started, known by the folder they run from. No game code, art or Steam library in the repository.
- Pictures from the tests show this PC's folder names: don't publish them. The page's are made another way (UPLOAD.md).
- Windows PowerShell 5.1: no `&&`; `.Count` of a single thing can be null, so wrap in `@(...)`.
- `.sh` files need LF and `.cmd` files CRLF (`.gitattributes`; `package-workshop.ps1` checks).
- What players read is in plain words and British spelling. `workshop/description.txt` and `workshop/README.txt` say the same.

## Things the game does that surprised us

- Every overlay is drawn and ticked, not just the top one: `ToolWindow` keeps its own list of which is in front.
- Arrow keys also arrive as D-pad presses in menus; `ToolWindow.steer` counts one of them.
- `Game.gamepadManager.tick` must be called once a frame, by the front window only.
- The font has no `;`, `<`, `>` or `=`, and `[` starts a colour: `Look.plain` sees to it.
- Layouts round to whole units: a height with a fraction gives a scroll bar that scrolls by nothing.

## Not tried yet

A real controller, a Steam Deck, Proton (the installer's `.sh` files were tried with Git Bash only).
