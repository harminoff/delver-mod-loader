# Harminoff's Mod Loader

Lets [Delver](https://store.steampowered.com/app/249630/Delver/) 1.08 run mods that are code, and puts their tools inside the
game, under one Mod Tools button. Delver HD, Delver Multiplayer, Doom Delver, Delver Diorama and Delver: Expeditions need it.

`PLAN.md` says what it is to be and how the mods use it.

`API.md` is for mods: how to put a tool behind the Mod Tools button.

## Building and testing

With a JDK of 9 or later on the path, and Delver installed (its files are only read; `-GameDir` says where, if not in the usual place):

    .\tools\build.ps1                    makes item\java, item\HarminoffModLoader.jar and build\modtools.jar
    .\tools\make-test-copy.ps1           the same, and a throwaway copy of the game in test\game
    .\tools\run-test.ps1 windows         plays tests\windows.txt in the copy, with pictures in test\shots

The scripts are `windows`, `controller`, `files`, `more` and `beside` (the last wants
`make-test-copy.ps1 -With 3848328436,3855135530,3857804938`: other mods' buttons beside ours).

The installers and the Workshop page are still to come.
