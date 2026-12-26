package modtoolsdriver;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.utils.ScreenUtils;
import com.interrupt.dungeoneer.GameApplication;
import com.interrupt.dungeoneer.game.Game;
import com.interrupt.dungeoneer.input.Actions;
import com.interrupt.dungeoneer.input.ControllerState;
import com.interrupt.dungeoneer.overlays.Overlay;
import com.interrupt.dungeoneer.overlays.OverlayManager;
import com.interrupt.dungeoneer.screens.BaseScreen;
import com.interrupt.dungeoneer.screens.IntroScreen;
import com.interrupt.dungeoneer.screens.MainMenuScreen;
import com.interrupt.dungeoneer.screens.SplashScreen;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.List;

/**
 * Plays a script in the test copy of the game (tests\*.txt, run by tools\run-test.ps1): presses what is on the screen
 * with the pointer, the keys or a controller, looks for words, takes pictures, and closes the game. Without the variable
 * MODTOOLS_SCRIPT it does nothing. One step a line:
 *
 *   size 1280 800        the window's size
 *   menu                 the main menu, past the title
 *   wait 0.5             seconds
 *   click Words          the pointer on the words (a whole label, or its start with a trailing *)
 *   field Name=text      the pointer on the field that holds or is named so, then the letters typed
 *   drag Name=0.8        the slider on the line named so, dragged to that part of its length
 *   wheel 3              the wheel, where the pointer is
 *   key down [times]     a key: up down left right enter escape tab pageup pagedown
 *   pad a [times]        a controller: up down left right a b rb lb
 *   see Words            fails if they are not on the screen within 5 seconds (or: see 20 Words)
 *   not Words            fails if they are
 *   open a.Window        a ToolWindow opened by its class, wherever the game is
 *   shot name            a picture, test\shots\name.png
 *   quit
 */
public final class Driver implements Runnable {
    private List<String> script;
    private int at, failures;
    private float wait, looked;
    private int keyDown, keyFrames, repeats;
    private boolean keyNew;
    private int pointerX = 5, pointerY = 5;
    private float clock;

    @Override
    public void run() {
        String file = System.getenv("MODTOOLS_SCRIPT");
        if (file == null) return;
        try {
            script = Files.readAllLines(new File(file).toPath());
        } catch (Exception problem) {
            say("no script: " + problem);
            return;
        }
        wait = 1f;
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                Gdx.app.postRunnable(this);
                try {
                    frame();
                } catch (Throwable problem) {
                    problem.printStackTrace();
                    fail("step " + at + " threw " + problem);
                    Gdx.app.exit();
                }
            }
        });
    }

    private static void say(String line) {
        System.out.println("[driver] " + line);
    }

    private void fail(String line) {
        failures++;
        say("FAILED: " + line);
    }

    private void frame() throws Exception {
        float delta = Gdx.graphics.getDeltaTime();
        clock += delta;
        if (!Proxy.isProxyClass(Gdx.input.getClass())) Gdx.input = keys(Gdx.input);
        if (clock > 180f) {
            fail("the script took too long, at step " + at);
            Gdx.app.exit();
            return;
        }
        if (keyFrames > 0) {
            keyNew = false;
            if (--keyFrames == 0) keyDown = 0;
            return;
        }
        if (wait > 0f) {
            wait -= Math.min(delta, 0.05f);
            return;
        }
        if (at >= script.size()) return;
        String line = script.get(at).trim();
        if (line.isEmpty() || line.startsWith("#")) {
            at++;
            return;
        }
        int space = line.indexOf(' ');
        String what = space < 0 ? line : line.substring(0, space), rest = space < 0 ? "" : line.substring(space + 1).trim();
        if (step(what, rest)) {
            at++;
            looked = 0f;
            repeats = 0;
        }
    }

    private boolean step(String what, String rest) throws Exception {
        if (what.equals("size")) {
            String[] size = rest.split(" ");
            Gdx.graphics.setWindowedMode(Integer.parseInt(size[0]), Integer.parseInt(size[1]));
            wait = 0.5f;
        } else if (what.equals("menu")) {
            Screen screen = GameApplication.instance.getScreen();
            if (screen instanceof IntroScreen || screen instanceof SplashScreen || screen == null) {
                GameApplication.SetScreen(new SplashScreen());   // it reads what the menu is drawn over
                GameApplication.SetScreen(new MainMenuScreen());
            }
            wait = 1.5f;
        } else if (what.equals("wait")) {
            wait = Float.parseFloat(rest);
        } else if (what.equals("click")) {
            Actor found = find(stage().getRoot(), rest);
            if (found == null) return retry("nothing to click: " + rest);
            click(found, 0.5f);
        } else if (what.equals("field")) {
            String name = rest.substring(0, rest.indexOf('=')), text = rest.substring(rest.indexOf('=') + 1);
            Actor field = beside(name, TextField.class);
            if (field == null) return retry("no field " + name);
            click(field, 0.9f);
            InputProcessor to = Gdx.input.getInputProcessor();
            for (char c : text.toCharArray()) to.keyTyped(c == '<' ? '\b' : c);
        } else if (what.equals("drag")) {
            String name = rest.substring(0, rest.indexOf('='));
            float part = Float.parseFloat(rest.substring(rest.indexOf('=') + 1));
            Actor slider = beside(name, Slider.class);
            if (slider == null) return retry("no slider " + name);
            Vector2 from = place(slider, 0.5f), to = place(slider, part);
            InputProcessor processor = Gdx.input.getInputProcessor();
            processor.touchDown((int) from.x, (int) from.y, 0, 0);
            processor.touchDragged((int) to.x, (int) to.y, 0);
            processor.touchUp((int) to.x, (int) to.y, 0, 0);
        } else if (what.equals("wheel")) {
            for (int i = 0; i < Math.abs(Integer.parseInt(rest)); i++) Gdx.input.getInputProcessor().scrolled(rest.startsWith("-") ? -1 : 1);
        } else if (what.equals("point")) {
            Actor found = find(stage().getRoot(), rest);
            if (found == null) return retry("nothing to point at: " + rest);
            Vector2 on = place(found, 0.5f);
            pointerX = (int) on.x;
            pointerY = (int) on.y;
            wait = 0.1f;
        } else if (what.equals("key")) {
            String[] parts = rest.split(" ");
            press(parts[0]);
            return ++repeats >= (parts.length > 1 ? Integer.parseInt(parts[1]) : 1);
        } else if (what.equals("pad")) {
            String[] parts = rest.split(" ");
            pad(parts[0]);
            wait = 0.06f;
            return ++repeats >= (parts.length > 1 ? Integer.parseInt(parts[1]) : 1);
        } else if (what.equals("see")) {
            float most = 5f;
            if (rest.matches("\\d+ .*")) {
                most = Float.parseFloat(rest.substring(0, rest.indexOf(' ')));
                rest = rest.substring(rest.indexOf(' ') + 1);
            }
            if (find(stage().getRoot(), rest) == null) {
                looked += Gdx.graphics.getDeltaTime();
                if (looked < most) return false;
                fail("not on the screen: " + rest);
            } else {
                say("seen: " + rest);
            }
        } else if (what.equals("not")) {
            if (find(stage().getRoot(), rest) != null) fail("on the screen, and should not be: " + rest);
            else say("not there, rightly: " + rest);
        } else if (what.equals("open")) {
            harminoff.modtools.ModTools.open((Overlay) Class.forName(rest).newInstance());
        } else if (what.equals("shot")) {
            shot(rest);
        } else if (what.equals("quit")) {
            say(failures == 0 ? "PASSED" : failures + " FAILED");
            Gdx.app.exit();
        } else {
            fail("what is \"" + what + "\"?");
        }
        return true;
    }

    private boolean retry(String problem) {
        looked += Gdx.graphics.getDeltaTime();
        if (looked < 5f) return false;
        fail(problem);
        return true;
    }

    // ---- What is on the screen ----

    private static Stage stage() throws Exception {
        Overlay overlay = OverlayManager.instance == null ? null : OverlayManager.instance.current();
        Class<?> of = overlay != null ? Overlay.class : BaseScreen.class;
        Field ui = of.getDeclaredField("ui");
        ui.setAccessible(true);
        return (Stage) ui.get(overlay != null ? overlay : GameApplication.instance.getScreen());
    }

    private static Actor find(Group in, String words) {
        for (Actor child : in.getChildren()) {
            if (!child.isVisible()) continue;
            if (child instanceof Label && matches(((Label) child).getText().toString(), words)) return child;
            if (child instanceof TextField && matches(((TextField) child).getText(), words)) return child;
            if (child instanceof Group) {
                Actor found = find((Group) child, words);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static boolean matches(String text, String words) {
        text = text.trim();
        return words.endsWith("*") ? text.startsWith(words.substring(0, words.length() - 1)) : text.equalsIgnoreCase(words);
    }

    /** What works on the line whose name is this. */
    private static Actor beside(String name, Class<?> kind) throws Exception {
        Actor label = find(stage().getRoot(), name);
        if (label == null) return null;
        for (Actor each : label.getParent().getChildren()) if (kind.isInstance(each)) return each;
        return null;
    }

    private Vector2 place(Actor actor, float along) {
        Vector2 on = actor.localToStageCoordinates(new Vector2(actor.getWidth() * along, actor.getHeight() / 2f));
        return actor.getStage().stageToScreenCoordinates(on);
    }

    private void click(Actor actor, float along) {
        Vector2 on = place(actor, along);
        pointerX = (int) on.x;
        pointerY = (int) on.y;
        InputProcessor to = Gdx.input.getInputProcessor();
        to.mouseMoved(pointerX, pointerY);
        to.touchDown(pointerX, pointerY, 0, 0);
        to.touchUp(pointerX, pointerY, 0, 0);
        wait = 0.15f;
    }

    // ---- The keys and a controller ----

    private void press(String key) {
        String[] names = {"up", "down", "left", "right", "enter", "escape", "tab", "pageup", "pagedown"};
        int[] codes = {Input.Keys.UP, Input.Keys.DOWN, Input.Keys.LEFT, Input.Keys.RIGHT, Input.Keys.ENTER, Input.Keys.ESCAPE,
                Input.Keys.TAB, Input.Keys.PAGE_UP, Input.Keys.PAGE_DOWN};
        for (int i = 0; i < names.length; i++) if (names[i].equals(key)) keyDown = codes[i];
        keyNew = true;
        keyFrames = 3;
        InputProcessor to = Gdx.input.getInputProcessor();
        to.keyDown(keyDown);
        to.keyUp(keyDown);
        wait = 0.05f;
    }

    /** The keyboard as the game asks it, with the script's key held down and the pointer where the script put it. */
    private Input keys(final Input real) {
        return (Input) Proxy.newProxyInstance(Driver.class.getClassLoader(), new Class<?>[]{Input.class}, new InvocationHandler() {
            @Override
            public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                String name = method.getName();
                if (name.equals("isKeyPressed")) return keyDown != 0 && keyDown == (Integer) args[0];
                if (name.equals("isKeyJustPressed")) return keyNew && keyDown != 0 && keyDown == (Integer) args[0];
                if (name.equals("getX") && args == null) return pointerX;
                if (name.equals("getY") && args == null) return pointerY;
                try {
                    return method.invoke(real, args);
                } catch (InvocationTargetException thrown) {
                    throw thrown.getCause();
                }
            }
        });
    }

    private void pad(String button) {
        ControllerState state = Game.gamepadManager.controllerState;
        if (button.equals("a")) {
            state.buttonEvents.add(Actions.Action.USE);
            state.menuButtonEvents.add(ControllerState.MenuButtons.SELECT);
        } else if (button.equals("b")) {
            state.buttonEvents.add(Actions.Action.INVENTORY);
            state.menuButtonEvents.add(ControllerState.MenuButtons.CANCEL);
        } else if (button.equals("rb")) {
            state.buttonEvents.add(Actions.Action.ITEM_NEXT);
        } else if (button.equals("lb")) {
            state.buttonEvents.add(Actions.Action.ITEM_PREVIOUS);
        } else {
            state.dpadEvents.add(ControllerState.DPAD.valueOf(button.toUpperCase()));
        }
    }

    private void shot(String name) {
        // This runs before the frame is drawn, so the finished picture is the one on screen.
        org.lwjgl.opengl.GL11.glReadBuffer(org.lwjgl.opengl.GL11.GL_FRONT);
        Pixmap picture = ScreenUtils.getFrameBufferPixmap(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        org.lwjgl.opengl.GL11.glReadBuffer(org.lwjgl.opengl.GL11.GL_BACK);
        Pixmap upright = new Pixmap(picture.getWidth(), picture.getHeight(), Pixmap.Format.RGB888);
        for (int y = 0; y < picture.getHeight(); y++) {
            upright.drawPixmap(picture, 0, y, 0, picture.getHeight() - 1 - y, picture.getWidth(), 1);
        }
        PixmapIO.writePNG(new FileHandle(System.getenv("MODTOOLS_SHOTS") + "/" + name + ".png"), upright);
        picture.dispose();
        upright.dispose();
        say("picture: " + name);
    }
}
