package modtoolsexample;

import harminoff.modtools.FilePicker;
import harminoff.modtools.LineRow;
import harminoff.modtools.ListRow;
import harminoff.modtools.ModTools;
import harminoff.modtools.ToolWindow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** One of each kind of row, and what is told to the window when it is used. */
public final class RowsWindow extends ToolWindow {
    private final List<String> maps = new ArrayList<String>(Arrays.asList("Hangar", "Nuclear Plant", "Toxin Refinery",
            "Command Control", "Phobos Lab", "Central Processing", "Computer Station", "Phobos Anomaly"));
    private int inUse = 1, quality = 2;
    private boolean sounds = true;
    private float brightness = 1f;
    private String name = "My maps";
    private LineRow last;

    public RowsWindow() {
        super("Every kind of row");
    }

    @Override
    protected void build() {
        about("Point at a row, or move to it with the arrow keys or a controller, to read about it here.");
        heading("Words");
        text("A line of text goes on to another line when it is too long for the window, as this one does.");
        last = text("Nothing has been changed yet.").dim();

        heading("Settings");
        tickBox("Bring the sounds as well", sounds, on -> {
            sounds = on;
            changed("sounds " + (on ? "on" : "off"));
        }).hint("A tick box. Enter, A or a click changes it.");
        choice("Quality", new String[]{"Low", "Medium", "High"}, quality, index -> {
            quality = index;
            changed("quality " + index);
        }).hint("A choice of several. Left and right go through them.");
        slider("Brightness", 0f, 2f, 0.05f, brightness, value -> {
            brightness = value;
            changed("brightness " + value);
        }).hint("A slider. Its window is told once it is let go.");
        field("Name", name, text -> {
            name = text;
            changed("name " + text);
        }).entered(() -> say("The name is " + name)).most(40).hint("A line to type in. A controller's A opens letters to choose from.");

        heading("Lists and buttons");
        ListRow list = list(5).empty("There are no maps.");
        for (int i = 0; i < maps.size(); i++) {
            final int index = i;
            list.item(maps.get(i), "E1M" + (i + 1), i == inUse, () -> {
                inUse = index;
                changed("map " + maps.get(index));
                rebuild();
            });
        }
        list.hint("A list that scrolls. Left and right go through it a page at a time.");
        buttons().add("Up", () -> move(-1)).add("Down", () -> move(1)).add("Remove", this::remove)
                .hint("Buttons side by side, for the map in use.");
        button("Can't be used", () -> { }).enabled(false).hint("A row that can't be used is dimmed, and says why here.");
        button("One that fails", () -> {
            throw new IllegalStateException("thrown by the example, to see what the window does");
        }).hint("What a mistake in a mod does: the log has it, and the game goes on.");
        button("Choose a folder", () -> FilePicker.folder("Choose a folder").then(folder -> changed("folder " + folder)).open());
        bar("A bar").set(0.35f, "How far something has gone");
        footButton("Log a line", () -> ModTools.log("a line from the example")).hint("Writes in modtools-log.txt.");
    }

    private void changed(String what) {
        last.set("Changed: " + what);
    }

    private void move(int by) {
        int to = inUse + by;
        if (to < 0 || to >= maps.size()) return;
        maps.add(to, maps.remove(inUse));
        inUse = to;
        rebuild();
    }

    private void remove() {
        if (maps.isEmpty()) return;
        ask("Remove " + maps.get(inUse) + " from the list? (Only this example's list.)", "Remove", () -> {
            maps.remove(inUse);
            inUse = Math.max(0, Math.min(inUse, maps.size() - 1));
            rebuild();
        });
    }
}
