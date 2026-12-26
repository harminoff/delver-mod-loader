package harminoff.modtools;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import com.interrupt.dungeoneer.ui.UiSkin;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/** A slider with its number. The listener is told once it is let go, or once the keys or the controller have paused. */
public final class SliderRow extends NamedRow<SliderRow> {
    private static final float SETTLE = 0.4f, READING = 44f;
    private final Slider slider;
    private final Label reading;
    private final Consumer<Float> changed;
    private final int places;
    private Function<Float, String> words;
    private boolean quiet, moved;
    private float still, told;

    SliderRow(ToolWindow window, String text, float low, float high, final float step, float value, Consumer<Float> changed,
              float width, int line) {
        super(window, text, width, 0.45f);
        this.changed = changed;
        places = step == Math.rint(step) ? 0 : step >= 0.1f ? 1 : step >= 0.01f ? 2 : 3;
        slider = new Slider(low, high, step, false, UiSkin.getSkin().get(Slider.SliderStyle.class));
        slider.setValue(value);
        told = slider.getValue();
        reading = Look.label("", Color.WHITE);
        reading.setAlignment(Align.right);
        show();
        slider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                show();
                if (quiet) return;
                moved = true;
                still = 0f;
            }
        });
        Spot spot = new Spot(this, slider) {
            @Override
            void press(boolean byPad) {
            }

            @Override
            boolean sideways(int way) {
                // At least a fiftieth of its length a press, so a fine slider is not a long walk.
                float by = Math.max(step, Math.round((slider.getMaxValue() - slider.getMinValue()) / 50f / step) * step);
                if (row.enabled) slider.setValue(slider.getValue() + way * by);
                return true;
            }

            @Override
            void light(boolean on) {
                lightName(on);
                reading.setColor(on ? Look.LIT : Color.WHITE);
            }
        };
        spot.key = "slider:" + text;
        spot.line = line;
        table.add(slider).width(room - READING).height(16f);
        table.add(reading).width(READING);
        window.spot(spot);
    }

    private void show() {
        float value = slider.getValue();
        reading.setText(words != null ? Look.plain(words.apply(value)) : String.format(Locale.ROOT, "%." + places + "f", value));
    }

    /** What is said beside the slider for a value, in place of the number ("50%", "Off"). Short: about six letters. */
    public SliderRow reading(Function<Float, String> words) {
        this.words = words;
        show();
        return this;
    }

    public float value() {
        return slider.getValue();
    }

    /** Moves it, without telling the listener. */
    public SliderRow set(float value) {
        quiet = true;
        slider.setValue(value);
        quiet = false;
        told = slider.getValue();
        moved = false;
        return this;
    }

    @Override
    public SliderRow enabled(boolean on) {
        slider.setDisabled(!on);
        return super.enabled(on);
    }

    @Override
    void everyFrame(float delta) {
        if (!moved || slider.isDragging()) return;
        still += delta;
        if (still >= SETTLE) settle();
    }

    @Override
    void settle() {
        if (!moved) return;
        moved = false;
        if (slider.getValue() == told) return;
        told = slider.getValue();
        if (changed != null) window.safely(new Runnable() {
            @Override
            public void run() {
                changed.accept(told);
            }
        });
    }
}
