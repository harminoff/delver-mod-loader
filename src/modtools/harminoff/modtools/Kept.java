package harminoff.modtools;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.Properties;

/** What Mod Tools remembers from one game to the next, in modtools-settings.txt beside the game. */
final class Kept {
    private static final File FILE = new File("modtools-settings.txt");
    private static Properties kept;

    private Kept() {
    }

    static synchronized String get(String key) {
        if (kept == null) {
            kept = new Properties();
            if (FILE.isFile()) {
                try (InputStreamReader in = new InputStreamReader(new FileInputStream(FILE), "UTF-8")) {
                    kept.load(in);
                } catch (Throwable unreadable) {
                    ModTools.log("could not read " + FILE, unreadable);
                }
            }
        }
        return kept.getProperty(key);
    }

    static synchronized void set(String key, String value) {
        if (value.equals(get(key))) return;
        kept.setProperty(key, value);
        try (OutputStreamWriter out = new OutputStreamWriter(new FileOutputStream(FILE), "UTF-8")) {
            kept.store(out, "Delver Mod Tools");
        } catch (Throwable unwritable) {
            ModTools.log("could not write " + FILE, unwritable);
        }
    }
}
