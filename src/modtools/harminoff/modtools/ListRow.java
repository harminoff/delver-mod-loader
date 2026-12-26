package harminoff.modtools;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;

/** A list that scrolls, of items that can be pressed. Left and right go through it a page at a time. */
public final class ListRow extends Row<ListRow> {
    static final float ITEM = 14f;
    private final Table outer = new Table(), items = new Table();
    final ScrollPane pane;
    final int lines;
    private final float width;
    private Label none;
    private Spot last;
    private int count;

    ListRow(ToolWindow window, int lines, float width) {
        super(window);
        this.width = width;
        this.lines = lines;
        items.align(Align.topLeft);
        pane = Look.pane(items, true);
        outer.add(pane).width(width).height(lines * ITEM);
        none = Look.label("", Look.DIM);
        items.add(none).height(ITEM).padLeft(4f).align(Align.left);
    }

    /** Adds an item. */
    public ListRow item(String text, Runnable action) {
        return item(text, "", false, action);
    }

    /** Adds an item with a few words in grey at its right-hand end. */
    public ListRow item(String text, String detail, Runnable action) {
        return item(text, detail, false, action);
    }

    /** Adds an item, marked with an arrow if it is the one chosen or in use. */
    public ListRow item(String text, String detail, final boolean chosen, final Runnable action) {
        if (none != null) {
            items.clearChildren();
            none = null;
        }
        final Table item = new Table();
        final Label words = Look.label(text, chosen ? Look.GOOD : Color.WHITE);
        words.setEllipsis(true);
        Label end = Look.label(detail, Look.DIM);
        float inside = width - 5f;   // the bar at the side
        float right = Math.min(end.getPrefWidth(), inside * 0.45f);
        end.setEllipsis(true);
        end.setAlignment(Align.right);
        if (chosen) item.add(Look.arrow(false)).size(4f, 7f).padLeft(4f);
        item.add(words).width(inside - right - (chosen ? 20f : 12f)).padLeft(4f).padRight(4f).align(Align.left);
        item.add(end).width(right).padRight(4f);
        item.setTouchable(Touchable.enabled);
        final Spot spot = new Spot(this, item) {
            @Override
            void press(boolean byPad) {
                if (!row.enabled || action == null) return;
                Look.click();
                row.window.safely(action);
            }

            @Override
            void light(boolean on) {
                words.setColor(on ? Look.LIT : chosen ? Look.GOOD : Color.WHITE);
                item.setBackground(on ? Look.tint(1f, 1f, 1f, 0.12f) : null);
            }

            @Override
            boolean paged() {
                return true;
            }
        };
        spot.key = "item:" + text;
        spot.line = window.nextLine();
        item.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                spot.press(false);
            }
        });
        items.add(item).width(inside).height(ITEM);
        items.row();
        window.spot(spot);
        last = spot;
        count++;
        return this;
    }

    /** What is said at the window's foot of the item added last; hint() is for all of them. */
    public ListRow about(String text) {
        if (last != null) last.hint = text;
        return this;
    }

    /** What is shown while there are no items. */
    public ListRow empty(String text) {
        if (none != null) none.setText(Look.plain(text));
        return this;
    }

    /** For a list that takes the room there is. */
    void height(float high) {
        outer.getCell(pane).height(high);
        outer.invalidateHierarchy();
    }

    /** How many items there are. */
    public int size() {
        return count;
    }

    @Override
    Actor actor() {
        return outer;
    }
}
