package harminoff.modtools;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.interrupt.dungeoneer.Audio;
import com.interrupt.dungeoneer.gfx.GlRenderer;
import com.interrupt.dungeoneer.ui.UiSkin;

/** What the windows are drawn with: the game's own skin and font, and a white pixel for what the skin has nothing for. */
final class Look {
    static final Color HEADING = new Color(0.82f, 0.56f, 0.32f, 1f), HINT = new Color(0.82f, 0.82f, 0.82f, 1f),
            DIM = new Color(0.6f, 0.6f, 0.6f, 1f), GOOD = new Color(0.55f, 0.85f, 0.45f, 1f),
            BAD = new Color(1f, 0.55f, 0.35f, 1f), LIT = new Color(0.9294f, 0.7882f, 0.1921f, 1f);
    private static Texture white, arrow;

    private Look() {
    }

    private static TextureRegionDrawable white() {
        if (white == null) {
            Pixmap dot = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            dot.setColor(Color.WHITE);
            dot.fill();
            white = texture(dot);
        }
        return new TextureRegionDrawable(new TextureRegion(white));
    }

    private static Texture texture(Pixmap from) {
        Texture made = new Texture(from);
        from.dispose();
        // Making it bound it: the game is told nothing is bound, so it binds its own again.
        Gdx.gl.glBindTexture(GL20.GL_TEXTURE_2D, 0);
        GlRenderer.clearBoundTexture();
        return made;
    }

    /** A small arrow head: the game's font has other pictures where "<" and ">" are. */
    static Image arrow(boolean left) {
        if (arrow == null) {
            Pixmap dots = new Pixmap(4, 7, Pixmap.Format.RGBA8888);
            dots.setColor(Color.WHITE);
            for (int x = 0; x < 4; x++) dots.drawLine(x, x, x, 6 - x);
            arrow = texture(dots);
        }
        TextureRegion region = new TextureRegion(arrow);
        if (left) region.flip(true, false);
        return new Image(region);
    }

    static Drawable tint(float r, float g, float b, float a) {
        return white().tint(new Color(r, g, b, a));
    }

    static Label label(String text, Color colour) {
        Label made = new Label(plain(text), UiSkin.getSkin().get(Label.LabelStyle.class));
        made.setColor(colour);
        return made;
    }

    /** A label that goes on to more lines, its height known at once from its width. */
    static Label wrapped(String text, Color colour, float width) {
        Label made = label(text, colour);
        made.setWrap(true);
        made.setWidth(width);
        return made;
    }

    static TextButton.TextButtonStyle button(boolean lit) {
        return UiSkin.getSkin().get(lit ? "gamepad-selected" : "default", TextButton.TextButtonStyle.class);
    }

    static ScrollPane pane(Actor inside, boolean framed) {
        ScrollPane.ScrollPaneStyle style = new ScrollPane.ScrollPaneStyle();
        if (framed) style.background = tint(0f, 0f, 0f, 0.35f);
        style.vScroll = tint(0f, 0f, 0f, 0.35f);
        style.vScroll.setMinWidth(4f);
        style.vScrollKnob = tint(0.75f, 0.68f, 0.52f, 1f);
        style.vScrollKnob.setMinWidth(4f);
        style.vScrollKnob.setMinHeight(8f);
        ScrollPane pane = new ScrollPane(inside, style);
        pane.setFlickScroll(false);
        pane.setFadeScrollBars(false);
        pane.setScrollingDisabled(true, false);
        pane.setScrollbarsOnTop(false);
        pane.setOverscroll(false, false);
        return pane;
    }

    /** The game's skin has nothing for a line to type in: one made from its font. */
    static TextField.TextFieldStyle field() {
        TextField.TextFieldStyle style = new TextField.TextFieldStyle();
        style.font = UiSkin.getSkin().getFont("default-font");
        style.fontColor = Color.WHITE;
        style.messageFontColor = DIM;
        style.cursor = tint(1f, 1f, 1f, 1f);
        style.cursor.setMinWidth(1f);
        style.selection = tint(0.3f, 0.4f, 0.7f, 1f);
        style.background = tint(0f, 0f, 0f, 0.45f);
        style.background.setLeftWidth(3f);
        style.background.setRightWidth(3f);
        return style;
    }

    static float lineHeight() {
        return UiSkin.getFont().getLineHeight();
    }

    /**
     * Text as the game's font can draw it: "[" starts a colour there unless it is written twice, ";" is not drawn, and
     * where "<", ">" and "=" should be there are other pictures.
     */
    static String plain(String text) {
        if (text == null) return "";
        BitmapFont.BitmapFontData font = UiSkin.getFont().getData();
        StringBuilder out = new StringBuilder(text.length() + 8);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '[': out.append("[["); break;
                case ';': out.append(','); break;
                case '<': out.append('('); break;
                case '>': out.append(')'); break;
                case '=': out.append(':'); break;
                case '\r': break;
                case '\t': out.append("  "); break;
                case '\n': case ' ': out.append(c); break;
                case '\u2018': case '\u2019': out.append('\''); break;
                case '\u201c': case '\u201d': out.append('"'); break;
                case '\u2013': case '\u2014': out.append('-'); break;
                case '\u2026': out.append("..."); break;
                default: out.append(font.getGlyph(c) == null ? '?' : c);
            }
        }
        return out.toString();
    }

    static void click() {
        Audio.playSound("/ui/ui_button_click.mp3", 0.1f);
    }
}
