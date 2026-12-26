package harminoff.modtools;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import com.interrupt.dungeoneer.ui.UiSkin;

import java.util.function.Consumer;

/** A tick box with words after it. */
public final class TickRow extends Row<TickRow> {
    private final CheckBox box;
    private boolean quiet;

    TickRow(ToolWindow in, String text, boolean on, final Consumer<Boolean> changed, float width, int line) {
        super(in);
        box = new CheckBox(Look.plain(text), UiSkin.getSkin());
        box.setChecked(on);
        float words = width - 22f;
        box.getLabel().setWrap(true);
        box.getLabel().setAlignment(Align.left);
        box.getLabel().setWidth(words);
        box.getLabelCell().width(words).padLeft(4f).align(Align.left);
        box.align(Align.left);
        box.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (quiet) return;
                Look.click();
                if (changed == null) return;
                window.safely(new Runnable() {
                    @Override
                    public void run() {
                        changed.accept(box.isChecked());
                    }
                });
            }
        });
        Spot spot = new Spot(this, box) {
            @Override
            void press(boolean byPad) {
                if (row.enabled) box.toggle();
            }

            @Override
            void light(boolean lit) {
                box.getLabel().setColor(lit ? Look.LIT : Color.WHITE);
            }
        };
        spot.key = "tick:" + text;
        spot.line = line;
        window.spot(spot);
    }

    public boolean on() {
        return box.isChecked();
    }

    /** Ticks it or not, without telling the listener. */
    public TickRow set(boolean on) {
        quiet = true;
        box.setChecked(on);
        quiet = false;
        return this;
    }

    @Override
    public TickRow enabled(boolean on) {
        box.setDisabled(!on);
        return super.enabled(on);
    }

    @Override
    Actor actor() {
        return box;
    }
}
