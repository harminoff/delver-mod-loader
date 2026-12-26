package modtoolsbroken;

import harminoff.modtools.ToolWindow;

/** For the tests: a window whose build() fails half way. */
public final class BrokenWindow extends ToolWindow {
    public BrokenWindow() {
        super("Broken");
    }

    @Override
    protected void build() {
        button("Never seen", null);
        throw new IllegalStateException("broken on purpose");
    }
}
