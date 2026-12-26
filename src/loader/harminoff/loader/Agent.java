package harminoff.loader;

import com.interrupt.dungeoneer.game.ModManager;
import delvermods.loader.Loader;

/**
 * Switches code mods on with the game's own files untouched. delver.l4j.ini has Java start with this jar as an agent;
 * premain runs before the game and fills in the hook Delver 1.08 still has for a script loader.
 *
 * Whatever goes wrong here, the game starts: an agent that throws would stop Java.
 */
public final class Agent {
    private Agent() {
    }

    public static void premain(String arguments) {
        try {
            ModManager.setScriptingApi(new Loader());
        } catch (Throwable problem) {
            System.out.println("[modloader] Could not switch code mods on; the game starts without them: " + problem);
        }
    }
}
