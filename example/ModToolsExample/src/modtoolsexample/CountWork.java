package modtoolsexample;

import com.interrupt.dungeoneer.game.Game;
import harminoff.modtools.Report;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/** The work of CountWindow, in a process of its own. It can use the game's classes: here only the version it says it is. */
public final class CountWork {
    public static void main(String[] args) throws Exception {
        File file = new File(args[0]);
        boolean slowly = Boolean.parseBoolean(args[1]);
        System.out.println("Counting " + file + " beside Delver " + Game.VERSION);   // goes in modtools-log.txt
        List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        if (lines.isEmpty()) {
            Report.failed(file.getName() + " is empty: choose one with something in it.");
            return;
        }
        int letters = 0;
        for (int i = 0; i < lines.size(); i++) {
            letters += lines.get(i).length();
            Report.progress((i + 1) / (double) lines.size(), "Line " + (i + 1) + " of " + lines.size());
            if (slowly) Thread.sleep(Math.max(5, 6000 / lines.size()));
        }
        Report.done(file.getName() + " has " + lines.size() + " lines and " + letters + " letters.");
    }
}
