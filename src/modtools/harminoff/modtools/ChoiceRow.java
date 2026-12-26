package harminoff.modtools;

import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;

import java.util.List;
import java.util.function.IntConsumer;

/** A choice of several, one shown at a time. A click on its left half goes back one, and on its right half on one. */
public final class ChoiceRow extends NamedRow<ChoiceRow> {
    private final String[] choices;
    private final IntConsumer changed;
    private final TextButton button;
    private int index;

    ChoiceRow(ToolWindow window, String text, List<String> choices, int chosen, IntConsumer changed, float width, int line) {
        super(window, text, width, 0.45f);
        this.choices = choices.toArray(new String[0]);
        this.changed = changed;
        button = new TextButton("", Look.button(false));
        button.getLabel().setEllipsis(true);
        button.clearChildren();
        if (this.choices.length > 1) button.add(Look.arrow(true)).size(4f, 7f).padLeft(3f);
        button.add(button.getLabel()).width(room - 28f);
        if (this.choices.length > 1) button.add(Look.arrow(false)).size(4f, 7f).padRight(3f);
        Spot spot = new Spot(this, button) {
            @Override
            void press(boolean byPad) {
                step(1);
            }

            @Override
            boolean sideways(int way) {
                step(way);
                return true;
            }

            @Override
            void light(boolean on) {
                button.setStyle(Look.button(on));
                lightName(on);
            }
        };
        spot.key = "choice:" + text;
        spot.line = line;
        button.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                step(x < button.getWidth() / 2f ? -1 : 1);
            }
        });
        table.add(button).width(room).height(18f);
        window.spot(spot);
        set(chosen);
    }

    private void step(int by) {
        if (!enabled || choices.length < 2) return;
        Look.click();
        set((index + by + choices.length) % choices.length);
        if (changed != null) window.safely(new Runnable() {
            @Override
            public void run() {
                changed.accept(index);
            }
        });
    }

    /** Which is chosen, counted from 0. */
    public int index() {
        return index;
    }

    /** The words of the one chosen. */
    public String value() {
        return choices.length == 0 ? "" : choices[index];
    }

    /** Chooses one, without telling the listener. */
    public ChoiceRow set(int chosen) {
        index = Math.max(0, Math.min(choices.length - 1, chosen));
        button.setText(Look.plain(value()));
        return this;
    }
}
