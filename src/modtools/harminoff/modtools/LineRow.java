package harminoff.modtools;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;

/** Words: a heading, or a line of text that goes on to more lines when it is long. */
public final class LineRow extends Row<LineRow> {
    private final Label label;
    private String text;

    LineRow(ToolWindow window, String text, Color colour, float width) {
        super(window);
        this.text = text;
        label = Look.wrapped(text, colour, width);
    }

    /** Changes the words. */
    public LineRow set(String words) {
        if (words == null) words = "";
        if (!words.equals(text)) {
            text = words;
            label.setText(Look.plain(words));
            label.invalidateHierarchy();
        }
        return this;
    }

    public LineRow colour(Color colour) {
        label.setColor(colour);
        return this;
    }

    /** In green, for something that went well. */
    public LineRow good() {
        return colour(Look.GOOD);
    }

    /** In orange, for something that went wrong or that matters. */
    public LineRow bad() {
        return colour(Look.BAD);
    }

    /** In grey, for what matters less. */
    public LineRow dim() {
        return colour(Look.DIM);
    }

    @Override
    Actor actor() {
        return label;
    }
}
