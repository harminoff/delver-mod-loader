package harminoff.modtools;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.interrupt.dungeoneer.GameApplication;
import com.interrupt.dungeoneer.overlays.Overlay;
import com.interrupt.dungeoneer.overlays.OverlayManager;
import com.interrupt.dungeoneer.screens.MainMenuScreen;
import com.interrupt.dungeoneer.screens.OverlayWrapperScreen;

import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.Date;

/**
 * Mod Tools: a button on the game's main menu, and behind it the tools of the mods that are switched on. An ordinary
 * code mod, started by the code mod loader (item\java\main.txt). API.md says how a mod uses it.
 *
 * No class of the game is changed. If anything here fails, it is said in modtools-log.txt and the game carries on.
 */
public final class ModTools implements Runnable {
    private static final String LOG = "modtools-log.txt";
    private static boolean started;
    private static PrintWriter log;
    private static boolean logFailed;

    /** The version of what API.md describes. It goes up when something is added; nothing is taken away. */
    public static int api() {
        return 1;
    }

    /** Started once by the loader, however many copies of this mod there are. */
    @Override
    public void run() {
        synchronized (ModTools.class) {
            if (started) return;
            started = true;
        }
        log("Mod Tools " + api() + " is on, from " + Job.placeOf(ModTools.class));
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                Gdx.app.postRunnable(this);
                Job.everyFrame();
                MenuButton.everyFrame();
            }
        });
    }

    /** Opens a window over the main menu, over another window, or over the game being played. */
    public static void open(Overlay window) {
        if (OverlayManager.instance == null) OverlayManager.instance = new OverlayManager();
        Screen screen = GameApplication.instance == null ? null : GameApplication.instance.getScreen();
        if (screen instanceof MainMenuScreen) GameApplication.SetScreen(new OverlayWrapperScreen(window));
        else OverlayManager.instance.push(window);
    }

    /** Writes a line in modtools-log.txt, beside the game. It starts afresh each time Delver does. */
    public static void log(String line) {
        log(line, null);
    }

    /** Writes a line and what went wrong in modtools-log.txt. */
    public static synchronized void log(String line, Throwable problem) {
        System.out.println("[modtools] " + line + (problem == null ? "" : ": " + problem));
        if (logFailed) return;
        try {
            if (log == null) {
                log = new PrintWriter(new OutputStreamWriter(new FileOutputStream(LOG), "UTF-8"));
                log.println("Delver Mod Tools, " + new Date());
            }
            log.println(line);
            if (problem != null) problem.printStackTrace(log);
            log.flush();
        } catch (Throwable cannotWrite) {
            logFailed = true;   // the game's folder may not be writable: the console has it
        }
    }
}
