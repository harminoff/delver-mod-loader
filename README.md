# Harminoff's Mod Loader

Lets [Delver](https://store.steampowered.com/app/249630/Delver/) 1.08 run mods that are code, and puts their tools inside the
game, under one **Mod Tools** button. It changes none of the game's own files.
[On the Steam Workshop](https://steamcommunity.com/sharedfiles/filedetails/?id=3863781492).

![Mod Tools on Delver's main menu](workshop/screenshots/screenshot-3-mod-tools.png)

## Installing it

1. Subscribe to [the Workshop item](https://steamcommunity.com/sharedfiles/filedetails/?id=3863781492).
2. On Windows: in Steam, right-click Delver > Manage > Browse local files. Click `steamapps` in the address bar, open
   `workshop > content > 249630 > 3863781492` and double-click `Install.cmd`.
   On a Steam Deck (not tried on one yet): in Delver's Properties > Compatibility, force the current stable Proton. Then, in Desktop
   Mode, paste in Konsole: `bash ~/.local/share/Steam/steamapps/workshop/content/249630/3863781492/install.sh`
3. Press Play in Steam. The main menu has a **Mod Tools** button.

`Uninstall.cmd` (or `uninstall.sh`), beside the installer, takes it out again.

**Code mods are not sandboxed.** A mod with a `java` folder can do on your PC whatever the game can. Switch on only those you trust.

## Making a mod for it

- A mod's classes go in its `java` folder, compiled for Java 8, and `java/main.txt` names the class to start.
- To put a tool behind the Mod Tools button (windows, a file picker, long jobs with a progress bar), read [API.md](API.md).
  [example/ModToolsExample](example/ModToolsExample) is a small mod that does it.

## Building it

You need Windows, Delver 1.08 and a JDK of 9 or later on the path. Scripts look for Delver in `C:\Program Files (x86)\Steam\steamapps\common\Delver`, and take `-GameDir` for anywhere else. The game's own files are only read.

```powershell
.\tools\build.ps1               # item\java, item\HarminoffModLoader.jar and build\modtools.jar
.\tools\make-test-copy.ps1      # the same, and a throwaway copy of the game in test\game
.\tools\run-test.ps1 windows    # plays tests\windows.txt in that copy; pictures in test\shots
.\tools\test-installers.ps1     # tries the installers on a throwaway Steam library (four minutes)
```

## Where to read on

| | |
|---|---|
| [AGENTS.md](AGENTS.md) | For whoever changes this code, person or AI agent: the parts, the rules, how to test |
| [API.md](API.md) | For other mods: tools behind the Mod Tools button |
| [docs/DESIGN.md](docs/DESIGN.md) | How the loader gets into the game, and what must stay true for players who have it |
| [workshop/UPLOAD.md](workshop/UPLOAD.md) | Putting a new version on the Workshop |
| [CHANGELOG.md](CHANGELOG.md) | What changed |

## The other Delver mods

| Repository | What it is |
|---|---|
| [delver-texture-mods](https://github.com/harminoff/delver-texture-mods) | Delver HD: light, water, lava and solid things; Minecraft packs made into Delver ones. |
| [delver-multiplayer](https://github.com/harminoff/delver-multiplayer) | Co-op. |
| [doom-delver](https://github.com/harminoff/doom-delver) | Doom maps, converted and played in Delver. |
| [DelverDiorama](https://github.com/harminoff/DelverDiorama) | Delver seen from above, in 2.5D. |
| [delver-floors](https://github.com/harminoff/delver-floors) | Delver: Expeditions: an outdoor adventure, and dungeons of stacked floors. |

## Licence

[MIT](LICENSE): use it, change it and share it, and keep the notice.

The licence covers what was made for this mod, not what is other people's:

- Delver, its art and its data are Priority Interrupt's, also where they show in pictures.

This is an unofficial fan mod, and needs your own copy of the game. No game code is in here.
