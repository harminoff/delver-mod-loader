package harminoff.modtools;

import com.badlogic.gdx.Screen;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.interrupt.dungeoneer.GameApplication;
import com.interrupt.dungeoneer.screens.BaseScreen;
import com.interrupt.dungeoneer.screens.MainMenuScreen;

import java.lang.reflect.Field;

/**
 * The Mod Tools button on the game's main menu, in the row of buttons under the save slots, beside those other mods add.
 * Where they leave no room for it (the row would run into the Discord button or off the screen) it goes on the line under
 * the row, before the other mods find the row too long and shorten theirs.
 *
 * The menu's row is a private field of the game's, read by name. It is built again now and then, so this looks each frame.
 */
final class MenuButton {
    private static Field rowField, entriesField;
    /** The menu the button is on. */
    private static MainMenuScreen on;
    private static TextButton button;
    private static Table row;
    private static boolean below, failed, told;
    private static float judged;
    private static final Vector2 AT = new Vector2();

    private MenuButton() {
    }

    static void everyFrame() {
        if (failed) return;
        try {
            Screen screen = GameApplication.instance == null ? null : GameApplication.instance.getScreen();
            if (screen instanceof MainMenuScreen) onMenu((MainMenuScreen) screen);
        } catch (Throwable problem) {
            failed = true;
            ModTools.log("the Mod Tools button could not be put on the main menu", problem);
        }
    }

    private static void onMenu(MainMenuScreen screen) throws Exception {
        if (screen != on || button == null || button.getStage() == null) {
            if (rowField == null) {
                rowField = MainMenuScreen.class.getDeclaredField("buttonTable");
                rowField.setAccessible(true);
            }
            row = (Table) rowField.get(screen);
            // Not built yet, or put away while the menu asks something.
            if (row == null || row.getChildren().size == 0 || row.getStage() == null) return;
            button = new TextButton(" Mod Tools ", Look.button(false));
            button.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    Look.click();
                    ModTools.open(new ToolList());
                }
            });
            row.add(button).align(Align.right).height(20f);
            row.pack();
            on = screen;
            below = false;
            judged = 0f;
            joinController(screen);
            if (!told) ModTools.log("the Mod Tools button is on the main menu");
            told = true;
        }
        if (below || row.getStage() == null || row.getPrefWidth() == judged) return;
        // Something was added to the row, by us or by another mod: does it still fit?
        judged = row.getPrefWidth();
        if (!(row.getParent() instanceof Table) || !clashes((Table) row.getParent())) return;
        Cell<?> free = null;   // the game leaves one under the row
        for (Cell<?> cell : ((Table) row.getParent()).getCells()) if (cell.getActor() == null) free = cell;
        if (free == null) return;
        button.remove();
        row.pack();
        Table line = new Table();
        line.add(button).height(20f);
        free.setActor(line).align(Align.topRight).padTop(2f);
        below = true;
        ModTools.log("the main menu's row of buttons is full: Mod Tools is on the line under it");
    }

    /** Whether the row runs off the screen or into what stands beside it: the Discord button, the version number. */
    private static boolean clashes(Table menu) {
        Stage stage = row.getStage();
        menu.invalidateHierarchy();
        menu.validate();
        row.localToStageCoordinates(AT.set(0f, 0f));
        float left = AT.x, right = AT.x + row.getWidth(), bottom = AT.y, top = AT.y + row.getHeight();
        if (left < 2f || right > stage.getWidth() - 2f) return true;
        for (Actor beside : stage.getRoot().getChildren()) {
            if (!(beside instanceof ImageButton || beside instanceof Label) || !beside.isVisible()) continue;
            if (right > beside.getX() - 4f && left < beside.getX() + beside.getWidth() + 4f
                    && bottom < beside.getY() + beside.getHeight() && top > beside.getY()) return true;
        }
        return false;
    }

    /** A controller goes through a list of the screen's own: the button joins it. */
    private static void joinController(MainMenuScreen screen) {
        try {
            if (entriesField == null) {
                entriesField = BaseScreen.class.getDeclaredField("gamepadEntries");
                entriesField.setAccessible(true);
            }
            @SuppressWarnings("unchecked")
            Array<BaseScreen.GamepadEntry> entries = (Array<BaseScreen.GamepadEntry>) entriesField.get(screen);
            BaseScreen.GamepadEntryListener press = screen.new GamepadEntryListener() {
                @Override
                public void onPress() {
                    ToolWindow.keysUsed();
                    ModTools.open(new ToolList());
                }
            };
            entries.add(screen.new GamepadEntry(button, press, screen.new GamepadEntryListener()));
        } catch (Throwable problem) {
            ModTools.log("the Mod Tools button can't be reached with a controller", problem);
        }
    }
}
