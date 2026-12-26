;; The players' README.txt, put into the Workshop item by tools\package-workshop.ps1. Lines starting with ";;"
;; are left out; {ITEM_ID} becomes the item's id. Keep it in step with workshop\description.txt.
Harminoff's Mod Loader
======================

Lets Delver 1.08 run mods that are code, and puts their tools inside the game under one Mod Tools button.
You set it up once. After that you start Delver from Steam as you always do.

WINDOWS

1. Close Delver.
2. Double-click Install.cmd in this folder (Windows may show it as Install). It says INSTALLED.
3. Start Delver from Steam. The main menu has a Mod Tools button.

This folder is in Steam's own: in Steam, right-click Delver > Manage > Browse local files, click "steamapps"
in the bar at the top, then open workshop > content > 249630 > {ITEM_ID}.
Leave the files where they are: Install.cmd finds Delver from its own place. If it can't, drag Delver's folder
onto it.

STEAM DECK, OR ANOTHER LINUX (not tried on a real Deck yet)

1. Delver > Properties > Compatibility: force the newest numbered Proton, and let Steam download.
2. In Desktop Mode, in Konsole:

     bash ~/.local/share/Steam/steamapps/workshop/content/249630/{ITEM_ID}/install.sh

   With Delver on a memory card, open a terminal in this folder on the card and type: bash install.sh

WHAT IT CHANGES

Two files are put in Delver's folder: HarminoffModLoader.jar and delver.l4j.ini. None of the game's own files
is touched, nor your saves. Lines that were in delver.l4j.ini already are kept.

A code mod can do whatever the game can do on your PC: get only mods you trust.

UNINSTALLING

First look at Delver's launch options (right-click Delver > Properties > General). If there is a line in them
from one of the older mod setups, take it out BEFORE you unsubscribe from the mod it names, or Delver will not
start from Steam.

Then double-click Uninstall.cmd (or: bash uninstall.sh), and unsubscribe after that.

Unsubscribed already? In Delver's folder, delete delver.l4j.ini first (or, if you put lines of your own in it,
take out the one with HarminoffModLoader), then HarminoffModLoader.jar. With the line there and the jar gone,
Delver does not start.

IF SOMETHING IS WRONG

modloader-log.txt in Delver's folder says which mods were started and what went wrong; modtools-log.txt is the
same for tools.
