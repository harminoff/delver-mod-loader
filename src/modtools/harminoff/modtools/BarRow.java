package harminoff.modtools;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Align;

/** How far something has gone: a bar with words over it. */
public final class BarRow extends Row<BarRow> {
    private static final float PERCENT = 40f;
    private final Table table = new Table();
    private final Label words, percent;
    private final Bar bar = new Bar();
    private String said;

    BarRow(ToolWindow window, String text, float width) {
        super(window);
        said = text == null ? "" : text;
        words = Look.wrapped(said, Color.WHITE, width - PERCENT);
        percent = Look.label("", Color.WHITE);
        percent.setAlignment(Align.right);
        table.add(words).width(width - PERCENT).align(Align.left);
        table.add(percent).width(PERCENT).align(Align.topRight);
        table.row();
        table.add(bar).width(width).height(7f).padTop(2f).colspan(2);
    }

    /** How far it is, from 0 to 1, and what it is doing. Less than 0 is "not known": something then only moves in the bar. */
    public BarRow set(float part, String text) {
        bar.part = part;
        percent.setText(part < 0f ? "" : (int) (Math.min(1f, part) * 100f) + "%");
        if (text != null && !text.equals(said)) {
            said = text;
            words.setText(Look.plain(text));
            words.invalidateHierarchy();
        }
        return this;
    }

    void tone(Color colour) {
        words.setColor(colour);
    }

    @Override
    Actor actor() {
        return table;
    }

    private static final class Bar extends Widget {
        private final Drawable back = Look.tint(0f, 0f, 0f, 0.5f), front = Look.tint(0.72f, 0.58f, 0.26f, 1f);
        private float part = -1f, clock;

        @Override
        public void act(float delta) {
            super.act(delta);
            clock += delta;
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            batch.setColor(1f, 1f, 1f, parentAlpha * getColor().a);
            back.draw(batch, getX(), getY(), getWidth(), getHeight());
            float inside = getWidth() - 2f, from = 0f, wide = inside * Math.min(1f, part);
            if (part < 0f) {
                wide = inside * 0.2f;
                from = (inside - wide) * (0.5f - 0.5f * (float) Math.cos(clock * 2f));
            }
            if (wide > 0f) front.draw(batch, getX() + 1f + from, getY() + 1f, wide, getHeight() - 2f);
        }
    }
}
