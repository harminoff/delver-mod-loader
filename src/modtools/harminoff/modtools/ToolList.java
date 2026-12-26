package harminoff.modtools;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.interrupt.dungeoneer.game.Game;
import com.interrupt.dungeoneer.overlays.Overlay;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The window behind the Mod Tools button: the tools of the mods that are switched on, mod by mod. */
final class ToolList extends ToolWindow {
    /** Where a mod says what tools it has, in its own folder. */
    private static final String FILE = "tools/modtools.json";

    private static final class Tool {
        String mod, name, about, window;
        int order;
    }

    private final List<Tool> tools = new ArrayList<Tool>();

    private int jobs;

    ToolList() {
        super("Mod Tools");
        read();
    }

    @Override
    protected void build() {
        about("Tools that came with your mods.");
        List<Job> running = Job.running();
        for (Job job : running) job(job);
        jobs = running.size();
        if (tools.isEmpty()) {
            text("None of the mods that are switched on has a tool.");
            return;
        }
        String mod = null;
        for (final Tool tool : tools) {
            if (!tool.mod.equals(mod)) heading(tool.mod);
            mod = tool.mod;
            button(tool.name, new Runnable() {
                @Override
                public void run() {
                    open(tool);
                }
            }).hint(tool.about);
        }
    }

    @Override
    protected void everyFrame(float delta) {
        if (Job.running().size() != jobs) rebuild();
    }

    private void open(Tool tool) {
        Object made;
        try {
            made = Class.forName(tool.window).newInstance();
        } catch (ClassNotFoundException notLoaded) {
            ModTools.log(tool.mod + ": no class " + tool.window, notLoaded);
            say("This tool is not loaded. If you have just switched its mod on, start Delver again.");
            return;
        } catch (Throwable problem) {
            ModTools.log(tool.mod + ": could not open " + tool.window, problem);
            say("This tool could not be opened. modtools-log.txt, in Delver's folder, says why.");
            return;
        }
        if (made instanceof Overlay) {
            ModTools.open((Overlay) made);
        } else {
            ModTools.log(tool.mod + ": " + tool.window + " is not a ToolWindow");
            say("This tool could not be opened: its mod names the wrong thing.");
        }
    }

    private void read() {
        if (Game.modManager == null) return;
        Set<String> seen = new HashSet<String>();
        final Map<String, Integer> first = new HashMap<String, Integer>();
        for (String mod : Game.modManager.modsFound) {
            FileHandle file = Game.getInternal(mod + "/" + FILE);
            if (!file.exists()) continue;
            try {
                String name = Game.modManager.getModName(mod);
                JsonValue list = new JsonReader().parse(file.readString("UTF-8")).get("tools");
                if (list == null) throw new IllegalArgumentException("it has no \"tools\"");
                for (JsonValue each = list.child; each != null; each = each.next) {
                    Tool tool = new Tool();
                    tool.mod = name;
                    tool.name = each.getString("name");
                    tool.about = each.getString("about", "");
                    tool.window = each.getString("window");
                    tool.order = each.getInt("order", 100);
                    // Two copies of one mod (the Workshop's and one in mods) have one set of tools.
                    if (!seen.add(tool.window + "|" + tool.name)) continue;
                    tools.add(tool);
                    Integer lowest = first.get(name);
                    if (lowest == null || tool.order < lowest) first.put(name, tool.order);
                }
            } catch (Throwable problem) {
                ModTools.log("could not read " + file.path(), problem);
            }
        }
        // Mods by their lowest order, then by name; a mod's own tools by order, then as it wrote them.
        Collections.sort(tools, new Comparator<Tool>() {
            @Override
            public int compare(Tool a, Tool b) {
                int by = first.get(a.mod).compareTo(first.get(b.mod));
                if (by == 0) by = a.mod.compareToIgnoreCase(b.mod);
                return by != 0 ? by : Integer.compare(a.order, b.order);
            }
        });
    }
}
