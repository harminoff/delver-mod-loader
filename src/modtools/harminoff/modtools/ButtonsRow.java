package harminoff.modtools;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;

/** One button, or several side by side. */
public final class ButtonsRow extends Row<ButtonsRow> {
    private final Table table = new Table();
    private final boolean fill;
    private final int line;
    private TextButton last;
    private Spot lastSpot;

    ButtonsRow(ToolWindow window, boolean fill, int line) {
        super(window);
        this.fill = fill;
        this.line = line;
    }

    /** Adds a button to the row. */
    public ButtonsRow add(String text, final Runnable action) {
        final TextButton button = new TextButton(" " + Look.plain(text) + " ", Look.button(false));
        final Spot spot = new Spot(this, button) {
            @Override
            void press(boolean byPad) {
                if (!row.enabled) return;
                Look.click();
                row.window.safely(action);
            }

            @Override
            void light(boolean on) {
                button.setStyle(Look.button(on));
            }
        };
        spot.key = "button:" + text;
        spot.line = line;
        button.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                spot.press(false);
            }
        });
        if (table.getCells().size > 0) table.getCells().peek().padRight(3f);
        if (fill) table.add(button).height(18f).expandX().fillX();
        else table.add(button).height(18f);
        window.spot(spot);
        last = button;
        lastSpot = spot;
        return this;
    }

    /** What is said at the window's foot of the button added last; hint() is for all of them. */
    public ButtonsRow about(String text) {
        if (lastSpot != null) lastSpot.hint = text;
        return this;
    }

    /** Changes the words on the button added last. */
    public ButtonsRow set(String text) {
        if (last != null) last.setText(" " + Look.plain(text) + " ");
        return this;
    }

    /** Makes the buttons there are all as wide as each other. */
    public ButtonsRow even() {
        int count = table.getCells().size;
        for (Cell<?> cell : table.getCells()) cell.width((float) Math.floor((window.inside() - 3f * (count - 1)) / count));
        return this;
    }

    void shown(boolean on) {
        for (Actor button : table.getChildren()) button.setVisible(on);
    }

    @Override
    Actor actor() {
        return table;
    }
}
