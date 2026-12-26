package harminoff.modtools;

import com.badlogic.gdx.scenes.scene2d.Actor;

/**
 * One row of a ToolWindow, as given back by the method that made it (heading, text, button and so on). It can be changed
 * while the window shows, without drawing the window again. R is the row's own class, so calls can be put one after another.
 */
public abstract class Row<R extends Row<R>> {
    final ToolWindow window;
    String hint;
    boolean enabled = true;

    Row(ToolWindow window) {
        this.window = window;
    }

    /** What the line at the window's foot says while the pointer, the keys or the controller are on this row. */
    public R hint(String text) {
        hint = text;
        return self();
    }

    /** Whether it can be used. A row that can't is dimmed; its hint can say why. */
    public R enabled(boolean on) {
        enabled = on;
        actor().getColor().a = on ? 1f : 0.45f;
        return self();
    }

    public boolean enabled() {
        return enabled;
    }

    @SuppressWarnings("unchecked")
    final R self() {
        return (R) this;
    }

    /** What is put in the window. */
    abstract Actor actor();

    /** Once a frame while the window is in front. */
    void everyFrame(float delta) {
    }

    /** The window is going, or is about to be drawn again: anything not yet told to a listener is told now. */
    void settle() {
    }
}
