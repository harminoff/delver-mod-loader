package harminoff.modtools;

import com.badlogic.gdx.scenes.scene2d.Actor;

/** One thing in a window that the keys or a controller can be on: a button, a tick box, an item of a list. */
abstract class Spot {
    final Actor actor;
    final Row<?> row;
    /** Which line of the window it is on: up and down go between lines, left and right along one. */
    int line;
    /** What it is known by when the window is drawn again, so the place is kept. */
    String key = "";
    /** Said at the window's foot; null for the row's own. */
    String hint;

    Spot(Row<?> row, Actor actor) {
        this.row = row;
        this.actor = actor;
    }

    /** Enter, or a controller's A (byPad). */
    abstract void press(boolean byPad);

    abstract void light(boolean on);

    /** Left (-1) or right (1); false if it does nothing with them, and they move along the line. */
    boolean sideways(int way) {
        return false;
    }

    /** Whether it is part of a list, through which left and right go a page at a time. */
    boolean paged() {
        return false;
    }
}
