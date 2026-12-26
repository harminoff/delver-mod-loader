package harminoff.modtools;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;

import java.util.function.Consumer;

/**
 * A line to type in. The listener is told at every letter, so what a window keeps is always what is shown. A controller's
 * A opens a window of letters to choose from.
 */
public final class FieldRow extends NamedRow<FieldRow> {
    final TextField field;
    private final Consumer<String> changed;
    private Runnable entered;

    FieldRow(ToolWindow in, final String text, String value, Consumer<String> changed, float width, int line) {
        super(in, text, width, 0.32f);
        this.changed = changed;
        field = new TextField(value == null ? "" : value, Look.field());
        field.setFocusTraversal(false);   // Tab is the window's
        field.setTextFieldListener(new TextField.TextFieldListener() {
            @Override
            public void keyTyped(TextField typed, char c) {
                if (c != '\r' && c != '\n' && c != '\t') tell();
            }
        });
        Spot spot = new Spot(this, field) {
            @Override
            void press(boolean byPad) {
                if (!row.enabled) return;
                if (byPad) new KeysWindow(FieldRow.this, text).open();
                else if (entered != null) row.window.safely(entered);
            }

            @Override
            void light(boolean on) {
                lightName(on);
            }
        };
        spot.key = "field:" + text;
        spot.line = line;
        table.add(field).width(room).height(16f);
        window.spot(spot);
    }

    private void tell() {
        if (changed != null) window.safely(new Runnable() {
            @Override
            public void run() {
                changed.accept(field.getText());
            }
        });
    }

    /** What Enter does while typing in it (a controller's Done in the window of letters does it too). */
    public FieldRow entered(Runnable action) {
        entered = action;
        return this;
    }

    /** The most letters it takes. */
    public FieldRow most(int letters) {
        field.setMaxLength(letters);
        return this;
    }

    /** Shown in grey while it is empty. */
    public FieldRow example(String words) {
        field.setMessageText(Look.plain(words));
        return this;
    }

    public String text() {
        return field.getText();
    }

    /** Changes what it holds, without telling the listener. */
    public FieldRow set(String text) {
        field.setText(text == null ? "" : text);
        field.setCursorPosition(field.getText().length());
        return this;
    }

    /** What was made in the window of letters. */
    void typed(String text) {
        set(text);
        tell();
        if (entered != null) window.safely(entered);
    }

    /** Whether the keyboard writes in it. */
    void focus(boolean on) {
        Stage stage = field.getStage();
        if (stage == null) return;
        if (on && enabled) stage.setKeyboardFocus(field);
        else if (stage.getKeyboardFocus() == field) stage.setKeyboardFocus(null);
    }

    @Override
    public FieldRow enabled(boolean on) {
        field.setDisabled(!on);
        field.getStyle().fontColor = on ? Color.WHITE : Look.DIM;
        return super.enabled(on);
    }
}
