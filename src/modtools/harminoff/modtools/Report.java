package harminoff.modtools;

import java.util.Locale;

/**
 * For the work a Job does: the lines that say how it goes. Work that must also run without Mod Tools can print the same
 * lines itself. The last of done() and failed() is what counts; saying neither, and ending well, is done.
 */
public final class Report {
    private Report() {
    }

    /** How far it is, from 0 to 1 (less than 0: not known), and what it is doing, in words for the player. */
    public static void progress(double part, String doing) {
        say("@progress " + String.format(Locale.ROOT, "%.4f", part) + " " + one(doing));
    }

    public static void done(String what) {
        say("@done " + one(what));
    }

    public static void failed(String why) {
        say("@failed " + one(why));
    }

    private static void say(String line) {
        System.out.println(line);
        System.out.flush();
    }

    private static String one(String text) {
        return text == null ? "" : text.replace('\r', ' ').replace('\n', ' ').trim();
    }
}
