package harminoff.modtools;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;

/** A row with its name on the left and something to work on the right. */
abstract class NamedRow<R extends Row<R>> extends Row<R> {
    final Table table = new Table();
    final Label name;
    /** The width left for what is on the right. */
    final float room;

    NamedRow(ToolWindow window, String text, float width, float share) {
        super(window);
        float left = Math.round(width * share);
        room = width - left - 4f;
        name = Look.wrapped(text, Color.WHITE, left);
        table.add(name).width(left).padRight(4f).align(Align.left);
    }

    void lightName(boolean on) {
        name.setColor(on ? Look.LIT : Color.WHITE);
    }

    @Override
    Actor actor() {
        return table;
    }
}
