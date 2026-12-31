# Putting Harminoff's Mod Loader on the Steam Workshop

`tools\upload-workshop.ps1` uploads, with the Steam account that is signed in on this PC; it asks for no name or password.
Steam must be running. Close Delver and any test game first: the uploader uses the Steam library in `DelvEdit.jar`, which
can't reach Steam while a game has it open. It needs a JDK 22 or later on the path. Commit before uploading.

## The first upload

```powershell
.\tools\package-workshop.ps1                          # builds and checks dist\Workshop\HarminoffModLoader
.\tools\upload-workshop.ps1 -Plan -Create             # what would be sent; asks Steam nothing
.\tools\upload-workshop.ps1 -Check -Create            # Steam answers; nothing is made
.\tools\upload-workshop.ps1 -Create -Visibility public
```

`-Create` makes the item, writes its id into `item\modInfo.json`, puts it into the page and `README.txt` (`{ITEM_ID}`),
and uploads. Without `-Visibility` a new item is friends-only. Then:

1. **Commit `item\modInfo.json`**, so that every later upload updates the same item. Also if the upload went wrong after
   the item was made: then run `.\tools\upload-workshop.ps1 -Visibility public`, without `-Create`.
2. If it says the Workshop agreement is still to be accepted, accept it on the page it names: the item is hidden until then.
3. Look at the page signed out, and try it as a subscriber: the page's own steps.

## Making the other mods require it

```powershell
$dll = "C:\Program Files (x86)\Steam\steamapps\common\Balatro\steam_api64.dll"     # any newer one of another game's
.\tools\set-required.ps1 -Dll $dll -Item 3848328436 -Plan       # asks Steam nothing
.\tools\set-required.ps1 -Dll $dll -Item 3848328436 -List       # what it requires now
.\tools\set-required.ps1 -Dll $dll -Item 3848328436             # sets it
```

`-Needs` is the loader's id; left out, it is read from `item\modInfo.json`. `-Remove` takes the requirement away again.
Do it for an item once its own new version is up. The items are listed in `docs\DESIGN.md`; **not** Expeditions (3857804938) yet.

## Updating

A new `## <version> (<date>)` at the top of `CHANGELOG.md`, the notes for Steam in `workshop\changenotes.txt`, commit, and
`.\tools\upload-workshop.ps1`. Players get Mod Tools' new classes by themselves. The jar in Delver's folder stays the one
they installed, until they run `Install.cmd` again: change the loader itself only when it can't be helped.

## The pictures

```powershell
.\tools\make-test-copy.ps1 -NoBroken
.\tools\run-test.ps1 page                             # the game's three
.\tools\workshop\shoot-folder.ps1                     # the folder; a File Explorer window opens for some seconds
java tools\workshop\MakePictures.java test\shots workshop
```

Pictures 3 and 4 on the page now are of a game with our real mods in it (Mod Tools' list, and Diorama's settings), taken the same way.

They are to show no folder, user or account name from the PC they are made on: look at each before committing.
