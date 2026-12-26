package harminoff.modtools;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.interrupt.dungeoneer.game.Game;
import com.interrupt.dungeoneer.input.Actions;
import com.interrupt.dungeoneer.input.ControllerState;
import com.interrupt.dungeoneer.overlays.OverlayManager;
import com.interrupt.dungeoneer.overlays.WindowOverlay;
import com.interrupt.dungeoneer.ui.UiSkin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * A window in the game's own look, made of rows. A mod extends it, names it, and says in build() what is in it:
 *
 *     public final class ImportWindow extends ToolWindow {
 *         public ImportWindow() { super("Import maps"); }
 *         protected void build() {
 *             text("Choose a file.");
 *             button("Choose a file", () -> FilePicker.file("Choose a file", "wad").then(this::take).open());
 *         }
 *     }
 *
 * Every row works with the mouse, the keys (arrows, Tab, Enter, Escape, Page Up and Down) and a controller (the stick or
 * the D-pad, A, B, the shoulder buttons). What doesn't fit scrolls. All of it runs on the game's own thread, and so must
 * whatever changes a window: work that takes longer than a moment is a Job.
 */
public abstract class ToolWindow extends WindowOverlay {
    /** The windows that are up, the front one last. */
    private static final List<ToolWindow> UP = new ArrayList<ToolWindow>();
    /** Whether the keys or a controller were used last, rather than the pointer: a new window then starts with a place chosen. */
    private static boolean byKeys;
    private static final float REPEAT_FIRST = 0.35f, REPEAT = 0.07f, SAID_FOR = 5f, SCROLL_BAR = 6f;
    private static final int LEAP = 8;

    private String title;
    private final List<Row<?>> rows = new ArrayList<Row<?>>();
    private final Array<Spot> spots = new Array<Spot>();
    private final Map<Actor, Object> hinted = new IdentityHashMap<Actor, Object>();
    private Table body, foot;
    private Cell<?> paneCell;
    private ScrollPane pane;
    private Label hint;
    private float width = 340f, bodyHeight;
    private int line, hintLines = 2;
    private boolean building, closed, broken, deaf, stale;
    private boolean again, fromTop;
    private Spot chosen, pointed;
    private Row<?> pointedRow;
    private boolean pointerLast;
    private float pointerX = -1f, pointerY = -1f;
    private String about = "", said = "";
    private float saidFor = SAID_FOR;
    private long frames;
    private float held;
    private int heldKey;
    private float laidOutW, laidOutH;
    private Skin skinThen;
    private final Vector2 at = new Vector2();

    protected ToolWindow(String title) {
        this.title = title;
        dimScreen = Game.instance != null && Game.instance.player != null;
    }

    // ---- What a mod's window says and does ---------------------------------------------------------------------

    /** Puts the rows in the window, from the top down. Called when it opens and at each rebuild(). */
    protected abstract void build();

    /** Once a frame while this window is the one in front. */
    protected void everyFrame(float delta) {
    }

    /** Back was asked for (Escape, B or the Back button). True if the window did something else with it, such as going back a page. */
    protected boolean onBack() {
        return false;
    }

    /** The window has closed. */
    protected void onClosed() {
    }

    // ---- Opening, closing, drawing again -----------------------------------------------------------------------

    /** Opens this window: over the main menu, over another window, or over the game being played. */
    public final void open() {
        ModTools.open(this);
    }

    /** Closes it. What was under it is in front again. */
    public final void close() {
        if (closed || !UP.contains(this)) return;
        OverlayManager.instance.remove(this);
    }

    /** Whether it is up, in front or not. */
    public final boolean isOpen() {
        return UP.contains(this);
    }

    /** Calls build() again before the next frame is drawn, keeping the place in the window. */
    public final void rebuild() {
        again = true;
    }

    /** The same, from the top: for another page. */
    public final void rebuildFromTop() {
        again = true;
        fromTop = true;
    }

    /** Changes the title: in build(), or before a rebuild(). */
    public final void title(String text) {
        title = text;
    }

    /** What the line at the foot says while nothing is pointed at. In build(). */
    public final void about(String text) {
        about = text == null ? "" : text;
    }

    /** Says something at the window's foot for a few seconds. */
    public final void say(String text) {
        said = text == null ? "" : text;
        saidFor = 0f;
    }

    /** Asks before something that can't be undone: a small window with the question, Cancel and a button that does it. */
    public final void ask(String question, String yes, Runnable action) {
        new AskWindow(this, question, yes, action).open();
    }

    // ---- The rows ----------------------------------------------------------------------------------------------

    /** A heading over the rows that follow. */
    public final LineRow heading(String text) {
        LineRow row = new LineRow(here(), text, Look.HEADING, inside());
        return add(row, rows.isEmpty() ? 0f : 5f, 1f);
    }

    /** A line of text, going on to more lines when it is long. */
    public final LineRow text(String text) {
        return add(new LineRow(here(), text, Color.WHITE, inside()), 0f, 3f);
    }

    /** A button across the window. */
    public final ButtonsRow button(String text, Runnable action) {
        return add(new ButtonsRow(here(), true, nextLine()), 0f, 2f).add(text, action);
    }

    /** Several buttons side by side: buttons().add("Up", ...).add("Down", ...). */
    public final ButtonsRow buttons() {
        return add(new ButtonsRow(here(), true, nextLine()), 0f, 2f);
    }

    /** A tick box. */
    public final TickRow tickBox(String text, boolean on, Consumer<Boolean> changed) {
        return add(new TickRow(here(), text, on, changed, inside(), nextLine()), 0f, 2f);
    }

    /** A choice of several, one shown at a time. chosen counts from 0, and so does what the listener is told. */
    public final ChoiceRow choice(String text, List<String> choices, int chosen, IntConsumer changed) {
        return add(new ChoiceRow(here(), text, choices, chosen, changed, inside(), nextLine()), 0f, 2f);
    }

    public final ChoiceRow choice(String text, String[] choices, int chosen, IntConsumer changed) {
        return choice(text, Arrays.asList(choices), chosen, changed);
    }

    /** A slider with its number. The listener is told when it is let go, not at every step. */
    public final SliderRow slider(String text, float low, float high, float step, float value, Consumer<Float> changed) {
        return add(new SliderRow(here(), text, low, high, step, value, changed, inside(), nextLine()), 0f, 2f);
    }

    /** A line to type in. The listener is told at every letter. */
    public final FieldRow field(String text, String value, Consumer<String> changed) {
        return add(new FieldRow(here(), text, value, changed, inside(), nextLine()), 0f, 2f);
    }

    /** A list that scrolls, that many lines high; 0 for all the room there is. Add its items before the next row. */
    public final ListRow list(int lines) {
        return add(new ListRow(here(), lines, inside()), 0f, 3f);
    }

    /** How far something has gone; set() moves it. */
    public final BarRow bar(String text) {
        return add(new BarRow(here(), text, inside()), 1f, 3f);
    }

    /** How far a job is, with a button to stop it. It keeps itself up to date, and the window is
     * built again when the job ends. */
    public final JobRow job(Job job) {
        return add(new JobRow(here(), job, inside(), nextLine()), 1f, 3f);
    }

    /** A little room between rows. */
    public final void gap() {
        here();
        body.add().height(6f);
        body.row();
    }

    /** A button at the window's foot, beside Back, always in view. */
    public final ButtonsRow footButton(String text, Runnable action) {
        ButtonsRow row = new ButtonsRow(here(), false, Integer.MAX_VALUE);
        row.add(text, action);
        rows.add(row);
        foot.add(row.actor()).padLeft(3f);
        hinted.put(row.actor(), row);
        return row;
    }

    private <R extends Row<?>> R add(R row, float above, float below) {
        rows.add(row);
        body.add(row.actor()).width(inside()).padTop(above).padBottom(below).align(Align.left);
        body.row();
        hinted.put(row.actor(), row);
        return row;
    }

    private ToolWindow here() {
        if (!building) throw new IllegalStateException("rows are added in build(): change what it reads, then call rebuild()");
        return this;
    }

    final float inside() {
        return width - SCROLL_BAR;
    }

    final int nextLine() {
        return line++;
    }

    final void spot(Spot spot) {
        spots.add(spot);
        hinted.put(spot.actor, spot);
    }

    /** Runs what a mod gave: if it fails, the log has why, the window says so, and the game goes on. */
    final void safely(Runnable action) {
        if (action == null) return;
        try {
            action.run();
        } catch (Throwable problem) {
            ModTools.log("\"" + title + "\": something in the window failed", problem);
            say("That did not work. modtools-log.txt, in Delver's folder, says why.");
        }
    }

    // ---- The game's side ---------------------------------------------------------------------------------------

    @Override
    public final void onShow() {
        closed = false;
        frames = 0;
        stageTable = null;   // a window opened again has a new stage
        pane = null;
        if (!UP.contains(this)) UP.add(this);
        super.onShow();
        ui.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) back();
                return false;
            }
        });
    }

    @Override
    public final void onHide() {
        super.onHide();
        if (closed) return;
        closed = true;
        settle();
        UP.remove(this);
        safely(new Runnable() {
            @Override
            public void run() {
                onClosed();
            }
        });
    }

    final void back() {
        if (!front() || closed) return;
        final boolean[] done = new boolean[1];
        safely(new Runnable() {
            @Override
            public void run() {
                done[0] = onBack();
            }
        });
        if (!done[0]) close();
    }

    private void settle() {
        for (Row<?> row : new ArrayList<Row<?>>(rows)) row.settle();
    }

    /** Whether it is the window in front: those under it are neither drawn nor worked. */
    private boolean front() {
        return !UP.isEmpty() && UP.get(UP.size() - 1) == this && running;
    }

    @Override
    protected final void draw(float delta) {
        if (front()) super.draw(delta);
    }

    @Override
    public final Table makeContent() {
        building = true;
        rows.clear();
        spots.clear();
        hinted.clear();
        chosen = null;
        pointed = null;
        pointedRow = null;
        stale = true;
        line = 0;
        about = "";
        width = Math.min(340f, Math.max(200f, ui.getWidth() - 40f));
        body = new Table();
        body.align(Align.topLeft);
        foot = new Table();
        Table backSide = new Table();
        foot.add(backSide).expandX().align(Align.left);
        try {
            build();
            broken = false;
        } catch (Throwable problem) {
            broken = true;
            ModTools.log("\"" + title + "\": the window could not be made", problem);
            rows.clear();
            spots.clear();
            hinted.clear();
            body.clearChildren();
            foot.clearChildren();
            backSide = new Table();
            foot.add(backSide).expandX().align(Align.left);
            text("This tool failed. modtools-log.txt, in Delver's folder, says why.").bad();
        }
        // Back is the first at the foot; the controller and the keys come to it after the rows.
        Array<Spot> last = new Array<Spot>();
        for (int i = spots.size - 1; i >= 0; i--) if (spots.get(i).line == Integer.MAX_VALUE) last.insert(0, spots.removeIndex(i));
        ButtonsRow back = new ButtonsRow(this, false, Integer.MAX_VALUE).add(backText(), new Runnable() {
            @Override
            public void run() {
                back();
            }
        });
        spots.addAll(last);
        backSide.add(back.actor());
        building = false;

        pane = Look.pane(body, false);
        hint = Look.wrapped("", Look.HINT, width);
        hint.setAlignment(Align.topLeft);
        hintLines = hintLines();
        Table content = new Table();
        content.add(Look.label(title, Color.WHITE)).width(width).align(Align.left).padBottom(7f);
        content.row();
        paneCell = content.add(pane).width(width).height(20f);
        content.row();
        content.add(hint).width(width).height(hintLines * Look.lineHeight() + 2f).padTop(4f);
        content.row();
        content.add(foot).width(width).padTop(3f);
        return content;
    }

    /** What the button that goes back says. */
    String backText() {
        return "Back";
    }

    /** Room for the longest thing the foot will have to say, between two lines and five. */
    private int hintLines() {
        float most = Look.wrapped(about, Color.WHITE, width).getPrefHeight();
        for (Row<?> row : rows) if (row.hint != null) most = Math.max(most, Look.wrapped(row.hint, Color.WHITE, width).getPrefHeight());
        for (Spot spot : spots) if (spot.hint != null) most = Math.max(most, Look.wrapped(spot.hint, Color.WHITE, width).getPrefHeight());
        return Math.max(2, Math.min(5, (int) Math.ceil(most / Look.lineHeight() - 0.2f)));
    }

    @Override
    protected final void makeLayout() {
        settle();
        // What to keep: where the keys were, how far the window and its lists were scrolled, what was being typed.
        Spot was = chosen;
        int wasAt = was == null ? -1 : spots.indexOf(was, true);
        String key = was == null ? null : was.key;
        float scrolled = pane == null ? 0f : pane.getScrollY();
        Map<Integer, Float> lists = new HashMap<Integer, Float>();
        for (int i = 0; i < rows.size(); i++) if (rows.get(i) instanceof ListRow) lists.put(i, ((ListRow) rows.get(i)).pane.getScrollY());
        String typing = null;
        int cursor = 0;
        Actor focus = ui.getKeyboardFocus();
        for (Spot spot : spots) {
            if (spot.actor != focus || !(focus instanceof TextField)) continue;
            typing = spot.key;
            cursor = ((TextField) focus).getCursorPosition();
        }
        boolean top = fromTop || pane == null;
        again = false;
        fromTop = false;
        skinThen = UiSkin.getSkin();

        super.makeLayout();
        fit();

        if (!top) {
            for (int i = 0; i < rows.size(); i++) {
                if (!(rows.get(i) instanceof ListRow) || !lists.containsKey(i)) continue;
                ScrollPane list = ((ListRow) rows.get(i)).pane;
                list.setScrollY(lists.get(i));
                list.updateVisualScroll();
            }
            pane.setScrollY(scrolled);
            pane.updateVisualScroll();
        }
        Spot now = null;
        if (key != null && !top) {
            // The same thing if it is still there, the nearest of them if there are several; else what is in its place.
            for (int i = 0; i < spots.size; i++) {
                if (spots.get(i).key.equals(key) && (now == null || Math.abs(i - wasAt) < Math.abs(spots.indexOf(now, true) - wasAt))) now = spots.get(i);
            }
            if (now == null && spots.size > 0) now = spots.get(Math.min(wasAt, spots.size - 1));
        } else if (byKeys && spots.size > 0) {
            now = spots.first();
        }
        // With the mouse the window stays where it was scrolled to: only the keys need their row in view.
        if (now != null) choose(now, byKeys && (!top || rows.isEmpty()));
        if (typing != null) {
            for (Spot spot : spots) {
                if (!spot.key.equals(typing) || !(spot.actor instanceof TextField)) continue;
                ui.setKeyboardFocus(spot.actor);
                ((TextField) spot.actor).setCursorPosition(Math.min(cursor, ((TextField) spot.actor).getText().length()));
                break;
            }
        }
        ui.setScrollFocus(pane);
    }

    /** Gives the rows the height the screen leaves them, and draws the window smaller where even its frame is too big. */
    private void fit() {
        laidOutW = ui.getWidth();
        laidOutH = ui.getHeight();
        ListRow stretching = null;
        for (Row<?> row : rows) if (row instanceof ListRow && ((ListRow) row).lines == 0) stretching = (ListRow) row;
        if (stretching != null) stretching.height(0f);
        bodyHeight = body.getPrefHeight();
        paneCell.height(0f);
        stageTable.invalidateHierarchy();
        pane.invalidateHierarchy();
        Table frame = (Table) stageTable.getChildren().first();
        // Whole numbers: the layout rounds, and a window a hair too short would show a bar to scroll by nothing.
        float room = (float) Math.floor(laidOutH - frame.getPrefHeight() - 10f);
        if (stretching != null) {
            stretching.height(Math.max(4 * ListRow.ITEM, room - bodyHeight));
            bodyHeight = body.getPrefHeight();
        }
        paneCell.height(Math.max(24f, Math.min(bodyHeight, Math.max(60f, room))));
        pane.invalidateHierarchy();
        stageTable.validate();
        float wide = frame.getPrefWidth(), high = frame.getPrefHeight();
        float scale = Math.min(1f, Math.min((laidOutW - 4f) / wide, (laidOutH - 4f) / high));
        frame.setTransform(scale < 1f);
        frame.setOrigin(wide / 2f, high / 2f);
        frame.setScale(scale);
    }

    @Override
    public final void tick(float delta) {
        if (running) timer += delta;
        if (!front()) return;
        frames++;
        controllerState = Game.gamepadManager.controllerState;
        try {
            // Loading another look loads the menu's art again too: the frame is made afresh from it.
            if (skinThen != UiSkin.getSkin()) {
                background = new NinePatchDrawable(new NinePatch(UiSkin.getSkin().getRegion("window"), 11, 11, 11, 11));
                again = true;
            }
            if (ui.getWidth() != laidOutW || ui.getHeight() != laidOutH) again = true;
            // The press that opened the window is still down in its first frame: it is not one for the window.
            if (frames > 1) steer(delta);
            if (front() && !broken) {
                for (int i = 0; i < rows.size(); i++) rows.get(i).everyFrame(delta);
                try {
                    if (!deaf) everyFrame(delta);
                } catch (Throwable problem) {
                    deaf = true;   // said once, not every frame
                    ModTools.log("\"" + title + "\": everyFrame failed, and is not called again", problem);
                }
            }
            if (front()) {
                if (again) makeLayout();
                else if (Math.abs(body.getPrefHeight() - bodyHeight) > 0.5f) fit();   // a line went on to another line
                point();
                showHint(delta);
            }
        } catch (Throwable problem) {
            ModTools.log("\"" + title + "\": the window stopped working and was closed", problem);
            close();
        }
        Game.gamepadManager.menuMode = true;
        Game.gamepadManager.tick(delta);
    }

    static void keysUsed() {
        byKeys = true;
    }

    // ---- The keys and the controller ---------------------------------------------------------------------------

    private void steer(float delta) {
        int across = 0, down = 0;
        boolean pad = false;
        boolean typing = ui.getKeyboardFocus() instanceof TextField;
        int key = Gdx.input.isKeyPressed(Input.Keys.UP) ? Input.Keys.UP : Gdx.input.isKeyPressed(Input.Keys.DOWN) ? Input.Keys.DOWN
                : Gdx.input.isKeyPressed(Input.Keys.LEFT) ? Input.Keys.LEFT : Gdx.input.isKeyPressed(Input.Keys.RIGHT) ? Input.Keys.RIGHT
                : Gdx.input.isKeyPressed(Input.Keys.PAGE_UP) ? Input.Keys.PAGE_UP : Gdx.input.isKeyPressed(Input.Keys.PAGE_DOWN) ? Input.Keys.PAGE_DOWN
                : Gdx.input.isKeyPressed(Input.Keys.TAB) ? Input.Keys.TAB : 0;
        boolean step = false;
        if (key != 0 && key == heldKey) {
            held -= delta;
            if (held <= 0f) {
                step = true;
                held = REPEAT;
            }
        } else if (key != 0) {
            step = true;
            held = REPEAT_FIRST;
        }
        heldKey = key;
        boolean back = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
        if (step) {
            if (key == Input.Keys.UP || key == Input.Keys.TAB && back) down = -1;
            else if (key == Input.Keys.DOWN || key == Input.Keys.TAB) down = 1;
            else if (key == Input.Keys.PAGE_UP) down = -LEAP;
            else if (key == Input.Keys.PAGE_DOWN) down = LEAP;
            else if (!typing) across = key == Input.Keys.LEFT ? -1 : 1;
        }
        Array<Actions.Action> buttons = controllerState.buttonEvents;
        Array<ControllerState.MenuButtons> menu = controllerState.menuButtonEvents;
        // An arrow key is also given to the menus as a press of the D-pad: only one of them counts.
        if (key == 0 && controllerState.dpadEvents.size > 0) {
            pad = true;
            switch (controllerState.dpadEvents.first()) {
                case UP: down = -1; break;
                case DOWN: down = 1; break;
                case LEFT: across = -1; break;
                default: across = 1;
            }
        }
        if (buttons.contains(Actions.Action.ITEM_NEXT, true)) {
            pad = true;
            down = LEAP;
        } else if (buttons.contains(Actions.Action.ITEM_PREVIOUS, true)) {
            pad = true;
            down = -LEAP;
        }
        if (menu.contains(ControllerState.MenuButtons.CANCEL, true)) {
            byKeys = true;
            back();
            return;
        }
        boolean padPress = menu.contains(ControllerState.MenuButtons.SELECT, true) || buttons.contains(Actions.Action.USE, true);
        boolean press = padPress || Gdx.input.isKeyJustPressed(Input.Keys.ENTER);
        if (across == 0 && down == 0 && !press || spots.size == 0) return;
        byKeys = true;
        pointerLast = false;
        // A field clicked on with the pointer is where the keys are.
        if (typing) for (Spot spot : spots) if (spot.actor == ui.getKeyboardFocus() && spot != chosen) choose(spot, false);
        if (chosen == null || spots.indexOf(chosen, true) < 0) {
            choose(spots.first(), true);
            if (!pad && !padPress) focusField(chosen);
            return;
        }
        if (press) {
            chosen.press(padPress);
            return;
        }
        if (across != 0) {
            if (chosen.sideways(across)) return;
            if (chosen.paged()) down = across * LEAP;
        }
        Spot next = down != 0 ? upOrDown(down) : along(across);
        if (next == null) return;
        choose(next, true);
        // With the keyboard, coming to a field is enough to type in it; a controller presses A for its letters.
        if (pad) ui.setKeyboardFocus(null);
        else focusField(next);
    }

    private void focusField(Spot spot) {
        ui.setKeyboardFocus(null);
        if (spot.row instanceof FieldRow) ((FieldRow) spot.row).focus(true);
    }

    private static boolean reachable(Spot spot) {
        return spot.actor.isVisible();
    }

    /** The spot that many lines away, the one nearest across; round to the other end from the first or the last. */
    private Spot upOrDown(int by) {
        int way = by < 0 ? -1 : 1, i = spots.indexOf(chosen, true);
        Spot found = null;
        int lines = 0, last = chosen.line;
        for (int j = i + way; j >= 0 && j < spots.size && lines < Math.abs(by); j += way) {
            Spot spot = spots.get(j);
            if (!reachable(spot) || spot.line == last) continue;
            // A page through a list stops at its end before going on past it.
            if (Math.abs(by) > 1 && chosen.paged() && spot.row != chosen.row) break;
            last = spot.line;
            lines++;
            found = spot;
        }
        if (found == null) {
            if (Math.abs(by) > 1 && chosen.paged()) return upOrDown(way);
            for (int j = way > 0 ? 0 : spots.size - 1; j >= 0 && j < spots.size && found == null; j += way) if (reachable(spots.get(j))) found = spots.get(j);
            if (found == null || found.line == chosen.line) return null;
        }
        float x = middle(chosen), best = Float.MAX_VALUE;
        Spot nearest = found;
        for (Spot spot : spots) {
            if (spot.line != found.line || !reachable(spot)) continue;
            float off = Math.abs(middle(spot) - x);
            // From something as wide as the window, the first of the line.
            if (chosen.actor.getWidth() > width * 0.8f) off = middle(spot);
            if (off < best) {
                best = off;
                nearest = spot;
            }
        }
        return nearest;
    }

    private float middle(Spot spot) {
        return spot.actor.localToStageCoordinates(at.set(spot.actor.getWidth() / 2f, 0f)).x;
    }

    private Spot along(int way) {
        for (int i = spots.indexOf(chosen, true) + way; i >= 0 && i < spots.size && spots.get(i).line == chosen.line; i += way) {
            if (reachable(spots.get(i))) return spots.get(i);
        }
        return null;
    }

    private void choose(Spot spot, boolean show) {
        if (chosen != null) chosen.light(false);
        chosen = spot;
        spot.light(true);
        if (!show) return;
        stageTable.validate();
        // Every list it is in is scrolled to it, the inner one first; then that list is what is brought into view.
        Actor part = spot.actor;
        for (Actor a = spot.actor.getParent(); a != null; a = a.getParent()) {
            if (!(a instanceof ScrollPane)) continue;
            ScrollPane around = (ScrollPane) a;
            part.localToAscendantCoordinates(around.getWidget(), at.set(0f, 0f));
            around.scrollTo(at.x, at.y - 2f, part.getWidth(), part.getHeight() + 4f);
            part = around;
        }
        // The first and the last bring what is over and under them, which the keys can't stop at.
        if (spots.first() == spot) pane.setScrollY(0f);
        else if (spot.line == line - 1) pane.setScrollY(pane.getMaxY());
    }

    // ---- The pointer and the line at the foot ------------------------------------------------------------------

    private void point() {
        float x = Gdx.input.getX(), y = Gdx.input.getY();
        boolean moved = x != pointerX || y != pointerY, first = pointerX < 0f;
        if (!moved && !stale) return;
        stale = false;
        pointerX = x;
        pointerY = y;
        ui.screenToStageCoordinates(at.set(x, y));
        Actor under = ui.hit(at.x, at.y, true);
        ScrollPane wheel = null;
        Object found = null;
        for (Actor a = under; a != null; a = a.getParent()) {
            if (found == null) found = hinted.get(a);
            if (wheel == null && a instanceof ScrollPane && ((ScrollPane) a).getMaxY() > 0f) wheel = (ScrollPane) a;
        }
        ui.setScrollFocus(wheel == null ? pane : wheel);
        if (moved && !first) {
            pointerLast = true;
            byKeys = false;
        }
        pointed = found instanceof Spot ? (Spot) found : null;
        pointedRow = found instanceof Row ? (Row<?>) found : null;
    }

    private void showHint(float delta) {
        saidFor += delta;
        String text;
        Spot spot = pointerLast ? pointed : chosen;
        Row<?> row = spot != null ? spot.row : pointerLast ? pointedRow : null;
        if (saidFor < SAID_FOR && !said.isEmpty()) text = said;
        else if (spot != null && spot.hint != null) text = spot.hint;
        else if (row != null && row.hint != null) text = row.hint;
        else text = about;
        String drawn = Look.plain(text);
        if (!hint.textEquals(drawn)) hint.setText(drawn);
    }
}
