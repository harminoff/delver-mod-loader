package harminoff.modtools;

import java.io.File;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.DosFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Chooses a file or a folder without leaving the game.
 *
 *     FilePicker.file("Choose a map pack", "wad", "zip").then(this::take).open();
 *
 * It starts in the folder last chosen from under the same title (or remember() key), or else in the player's Downloads.
 * Under Proton the player's own files are on drive Z, and that is where it starts there.
 */
public final class FilePicker extends ToolWindow {
    private static final int MOST = 1500;

    private final boolean files, folders;
    private final List<String> endings = new ArrayList<String>();
    private final Map<String, File> places = new LinkedHashMap<String, File>();
    private String key;
    private File start, folder;
    private Consumer<File> then;
    private Runnable cancelled;
    private boolean chosen, showPlaces, showHidden;
    private String typed;

    /** What was found in the folder, read on a thread of its own: a sleeping disc or a network folder takes a while. */
    private static final class Found {
        File folder;
        final List<Entry> entries = new ArrayList<Entry>();
        boolean more, hidden;
        String problem;
    }

    private static final class Entry {
        String name, detail;
        boolean isFolder;
    }

    private volatile Found arrived;
    private Found found;

    private FilePicker(String title, boolean files, boolean folders, String... endings) {
        super(title);
        this.files = files;
        this.folders = folders;
        for (String ending : endings) this.endings.add((ending.startsWith(".") ? ending : "." + ending).toLowerCase(Locale.ROOT));
        key = title;
    }

    /** To choose a file, with one of these endings ("wad", "zip"), or any if none is given. */
    public static FilePicker file(String title, String... endings) {
        return new FilePicker(title, true, false, endings);
    }

    /** To choose a folder. */
    public static FilePicker folder(String title) {
        return new FilePicker(title, false, true);
    }

    /** To choose either: a file with one of these endings, or a folder. */
    public static FilePicker fileOrFolder(String title, String... endings) {
        return new FilePicker(title, true, true, endings);
    }

    /** What is chosen goes to this, on the game's thread, once the window has closed. */
    public FilePicker then(Consumer<File> listener) {
        then = listener;
        return this;
    }

    /** Called if the window is closed with nothing chosen. */
    public FilePicker cancelled(Runnable listener) {
        cancelled = listener;
        return this;
    }

    /** Pickers with the same key share the folder last used. The title is the key if none is given. */
    public FilePicker remember(String key) {
        this.key = key;
        return this;
    }

    /** Starts in this folder (if it is there) whatever was used last. */
    public FilePicker start(File where) {
        start = where;
        return this;
    }

    /** Adds a folder to the list of places, if it is there: a game's own folder, say. */
    public FilePicker place(String name, File where) {
        if (where != null) places.put(name, where);
        return this;
    }

    // ---- The window --------------------------------------------------------------------------------------------

    @Override
    protected void build() {
        if (folder == null) go(startingFolder());
        if (showPlaces) placesPage();
        else folderPage();
    }

    /** The file by its whole name, with no ".." in it. */
    private static File whole(File file) {
        try {
            return file.getCanonicalFile();
        } catch (IOException odd) {
            return file.getAbsoluteFile();
        }
    }

    private void folderPage() {
        about(folders && files ? "Choose a file, or go into a folder and press Choose this folder."
                : folders ? "Go into the folder and press Choose this folder."
                : endings.isEmpty() ? "Choose a file." : "Choose a file ending in " + String.join(" or ", endings) + ".");
        text(folder.getPath()).dim();
        ButtonsRow row = buttons();
        final File up = folder.getParentFile();
        row.add("Up", new Runnable() {
            @Override
            public void run() {
                if (up == null) placesPage(true);
                else go(up);
            }
        }).about(up == null ? "The places to look in." : "To " + up.getPath());
        row.add("Places", new Runnable() {
            @Override
            public void run() {
                placesPage(true);
            }
        }).about("Downloads, the desktop, other drives, or a folder to type.");
        row.add(showHidden ? "Hidden: shown" : "Hidden: not shown", new Runnable() {
            @Override
            public void run() {
                showHidden = !showHidden;
                go(folder);
            }
        }).about("Whether hidden files and folders are in the list.");
        ListRow list = list(0);
        if (found == null) {
            list.empty("Looking...");
        } else {
            list.empty(found.problem != null ? found.problem : files ? "There is nothing here to choose." : "There are no folders in this one.");
            for (final Entry entry : found.entries) {
                final File file = new File(found.folder, entry.name);
                list.item(entry.name + (entry.isFolder ? "/" : ""), entry.detail, new Runnable() {
                    @Override
                    public void run() {
                        if (entry.isFolder) go(file);
                        else choose(file);
                    }
                });
            }
            if (found.more) say("There is more in this folder than can be shown: the first " + MOST + " are.");
        }
        if (folders) footButton("Choose this folder", new Runnable() {
            @Override
            public void run() {
                choose(folder);
            }
        }).hint("Chooses " + folder.getPath());
    }

    private void placesPage(boolean show) {
        showPlaces = show;
        typed = "";
        rebuildFromTop();
    }

    private void placesPage() {
        about("Where to look.");
        final Runnable goTyped = new Runnable() {
            @Override
            public void run() {
                File where = new File(typed.trim().replace("\"", ""));
                if (where.isDirectory()) go(whole(where));
                else if (where.isFile() && files && wanted(where.getName())) choose(whole(where));
                else say("There is no folder " + typed.trim());
            }
        };
        ListRow list = list(0);
        for (Map.Entry<String, File> place : allPlaces().entrySet()) {
            final File where = place.getValue();
            list.item(place.getKey(), new Runnable() {
                @Override
                public void run() {
                    go(where);
                }
            }).about(where.getPath());
        }
        field("Go to", typed, new Consumer<String>() {
            @Override
            public void accept(String text) {
                typed = text;
            }
        }).entered(goTyped).example(folder.getPath()).hint("A folder's whole name. Enter goes there.");
        footButton("Go", goTyped);
    }

    @Override
    protected boolean onBack() {
        if (!showPlaces) return false;
        showPlaces = false;
        rebuildFromTop();
        return true;
    }

    @Override
    protected void onClosed() {
        if (!chosen && cancelled != null) cancelled.run();
    }

    @Override
    protected void everyFrame(float delta) {
        Found now = arrived;
        if (now == null || now == found || !now.folder.equals(folder) || now.hidden != showHidden) return;
        found = now;
        rebuildFromTop();
    }

    private void choose(File file) {
        chosen = true;
        File kept = file.getParentFile();
        if (kept != null) Kept.set("folder." + key, kept.getPath());
        close();
        if (then != null) then.accept(file);
    }

    private void go(File where) {
        folder = where;
        found = null;
        showPlaces = false;
        rebuildFromTop();
        final boolean hidden = showHidden;
        final File looking = where;
        Thread reader = new Thread("modtools-files") {
            @Override
            public void run() {
                Found result = read(looking, hidden);
                arrived = result;
            }
        };
        reader.setDaemon(true);
        reader.start();
    }

    private boolean wanted(String name) {
        if (endings.isEmpty()) return true;
        String low = name.toLowerCase(Locale.ROOT);
        for (String ending : endings) if (low.endsWith(ending)) return true;
        return false;
    }

    private Found read(File where, boolean hidden) {
        Found result = new Found();
        result.folder = where;
        result.hidden = hidden;
        List<Entry> inFiles = new ArrayList<Entry>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(where.toPath())) {
            for (Path path : stream) {
                String name = path.getFileName().toString();
                try {
                    BasicFileAttributes about = Files.readAttributes(path, BasicFileAttributes.class);
                    if (!hidden && (name.startsWith(".") || isHidden(path))) continue;
                    Entry entry = new Entry();
                    entry.name = name;
                    entry.isFolder = about.isDirectory();
                    if (!entry.isFolder && (!files || !wanted(name))) continue;
                    entry.detail = entry.isFolder ? "" : size(about.size());
                    (entry.isFolder ? result.entries : inFiles).add(entry);
                } catch (IOException notAllowed) {
                    // One the player can't open either.
                }
            }
        } catch (Throwable problem) {
            result.problem = "This folder can't be opened.";
        }
        java.util.Comparator<Entry> byName = new java.util.Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return a.name.compareToIgnoreCase(b.name);
            }
        };
        Collections.sort(result.entries, byName);
        Collections.sort(inFiles, byName);
        result.entries.addAll(inFiles);
        if (result.entries.size() > MOST) {
            result.entries.subList(MOST, result.entries.size()).clear();
            result.more = true;
        }
        return result;
    }

    private static boolean isHidden(Path path) {
        try {
            DosFileAttributes dos = Files.readAttributes(path, DosFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            return dos.isHidden() || dos.isSystem();
        } catch (Throwable notWindows) {
            return false;
        }
    }

    private static String size(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return bytes / 1024 + " KB";
        if (bytes < 1024L * 1024 * 1024) return String.format(Locale.ROOT, "%.1f MB", bytes / 1048576.0);
        return String.format(Locale.ROOT, "%.1f GB", bytes / 1073741824.0);
    }

    // ---- Where to start ----------------------------------------------------------------------------------------

    private File startingFolder() {
        if (start != null && start.isDirectory()) return start.getAbsoluteFile();
        String last = Kept.get("folder." + key);
        if (last != null && new File(last).isDirectory()) return new File(last);
        File home = home();
        File downloads = new File(home, "Downloads");
        return downloads.isDirectory() ? downloads : home;
    }

    private Map<String, File> allPlaces() {
        Map<String, File> all = new LinkedHashMap<String, File>();
        for (Map.Entry<String, File> own : places.entrySet()) there(all, own.getKey(), own.getValue());
        File home = home();
        for (String name : new String[]{"Downloads", "Desktop", "Documents"}) there(all, name, new File(home, name));
        there(all, "Your files", home);
        // A Steam Deck's memory card.
        File[] cards = new File("Z:\\run\\media").listFiles();
        if (cards != null && underProton()) {
            for (File card : cards) {
                there(all, "Card " + card.getName(), card);
                File[] inside = card.listFiles();
                if (inside != null && inside.length < 6) for (File each : inside) there(all, "Card " + each.getName(), each);
            }
        }
        there(all, "Delver's folder", new File("").getAbsoluteFile());
        File[] drives = File.listRoots();
        if (drives != null) for (File drive : drives) there(all, "Drive " + drive.getPath(), drive);
        return all;
    }

    private static void there(Map<String, File> all, String name, File where) {
        if (where.isDirectory() && !all.containsKey(name)) all.put(name, where);
    }

    /** Whether the game runs under Proton (or another Wine), where the player's own files are on drive Z. */
    static boolean underProton() {
        return "1".equals(System.getenv("SteamDeck")) || System.getenv("STEAM_COMPAT_DATA_PATH") != null || System.getenv("WINEPREFIX") != null;
    }

    /** The player's own folder: under Proton the Deck's, or the only one there is on another Linux. */
    static File home() {
        if (underProton()) {
            File homes = new File("Z:\\home");
            File deck = new File(homes, "deck");
            if (deck.isDirectory()) return deck;
            File[] all = homes.listFiles();
            if (all != null) for (File each : all) if (each.isDirectory() && each.canRead() && new File(each, ".steam").exists()) return each;
        }
        File home = new File(System.getProperty("user.home"));
        return home.isDirectory() ? home : new File("").getAbsoluteFile();
    }
}
