package harminoff.loader;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What Install.cmd and Uninstall.cmd do, run on Delver's own Java (install.sh and uninstall.sh do the same in bash).
 *
 * Delver's folder gets two files, and nothing of the game's is changed:
 *
 *   HarminoffModLoader.jar   this jar
 *   delver.l4j.ini           what delver.exe adds to Java's command line; one line of it is ours
 *
 * If the ini names a jar that is not there, Java does not start and neither does Delver. So the jar goes in first and the
 * line last, and they come out the other way round. Other lines in the ini are not ours, and are kept as they are.
 */
public final class Installer {
    static final String JAR = "HarminoffModLoader.jar", INI = "delver.l4j.ini";
    /** delver.exe puts its own folder in place of %EXEDIR%; the quotes are for the spaces in it. */
    static final String LINE = "-javaagent:\"%EXEDIR%\\" + JAR + "\"";
    /** Every byte is a letter and comes back as it was, whatever the file was written in. */
    private static final Charset BYTES = StandardCharsets.ISO_8859_1;

    private static final class Problem extends Exception {
        Problem(String words) {
            super(words);
        }
    }

    private Installer() {
    }

    /** install or uninstall, then Delver's folder. Ends with 0 if it worked and 1 if not, having said which. */
    public static void main(String[] args) {
        int code = 1;
        boolean in = args.length > 0 && args[0].equals("install");
        try {
            if (args.length != 2 || !in && !args[0].equals("uninstall")) throw new Problem("Start Install.cmd or Uninstall.cmd instead.");
            Path game = new File(args[1]).getCanonicalFile().toPath();
            say("Delver's folder: " + game);
            say("");
            if (in) install(game);
            else uninstall(game);
            code = 0;
        } catch (Problem problem) {
            say((in ? "NOT INSTALLED. " : "NOT REMOVED. ") + problem.getMessage());
        } catch (Throwable problem) {
            say((in ? "NOT INSTALLED. " : "NOT REMOVED. ") + "Windows did not allow it: " + problem);
            say("Close Delver and anything else that uses its folder, and try again.");
        }
        System.exit(code);
    }

    private static void install(Path game) throws Exception {
        check(game);
        File from = new File(Installer.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        byte[] jar = Files.readAllBytes(from.toPath());
        Path to = game.resolve(JAR), ini = game.resolve(INI);
        boolean there = Files.isRegularFile(to) && Files.isRegularFile(ini) && mine(lines(ini)) > 0;

        if (!Files.isRegularFile(to) || !Arrays.equals(jar, Files.readAllBytes(to))) write(to, jar);
        if (!Arrays.equals(jar, Files.readAllBytes(to))) throw new Problem(JAR + " could not be copied whole.");

        List<String> lines = Files.isRegularFile(ini) ? lines(ini) : new ArrayList<String>();
        // One line of ours, as it should be, is left where it is.
        if (mine(lines) != 1 || !lines.contains(LINE)) {
            without(lines);
            lines.add(LINE);
            save(ini, lines);
        }
        say(there ? "INSTALLED. It was there already, and is up to date now." : "INSTALLED.");
        say("");
        say("Start Delver from Steam as you always do. The main menu has a Mod Tools button now.");
        say("You need not do this again, not even after an update of Delver or of a mod.");
    }

    private static void uninstall(Path game) throws Exception {
        check(game);
        Path jar = game.resolve(JAR), ini = game.resolve(INI);
        boolean there = Files.exists(jar);
        if (Files.isRegularFile(ini)) {
            List<String> lines = lines(ini);
            if (mine(lines) > 0) {
                there = true;
                without(lines);
                boolean empty = true;
                for (String line : lines) empty &= line.trim().isEmpty();
                if (empty) Files.delete(ini);
                else save(ini, lines);
            }
        }
        Files.deleteIfExists(jar);
        say(there ? "REMOVED. Delver starts as it did before." : "Harminoff's Mod Loader was not in this Delver: there was nothing to remove.");
        say("");
        say("If Delver's launch options in Steam have a line from an older mod's own setup, take that line out BEFORE you");
        say("unsubscribe from the mod it names, or Delver will not start from Steam.");
    }

    // ---- Delver's folder ---------------------------------------------------------------------------------------

    private static void check(Path game) throws Exception {
        if (!Files.isRegularFile(game.resolve("delver.exe")) || !Files.isRegularFile(game.resolve("delver.jar"))) {
            throw new Problem("There is no Delver in that folder.");
        }
        // Another program's look at the file (a virus scanner's) is over in a moment; Delver's lasts.
        for (int i = 0; inUse(game.resolve("delver.jar")); i++) {
            if (i == 6) throw new Problem("Delver is running. Close it, and start this again.");
            Thread.sleep(500);
        }
    }

    /**
     * Whether a program has the file open. Windows only lets this open it, sharing it with nobody, if none has; the file
     * is not touched. The game's Java has delver.jar open for as long as it runs.
     */
    private static boolean inUse(Path file) throws Exception {
        List<OpenOption> alone = new ArrayList<OpenOption>();
        alone.add(StandardOpenOption.READ);
        // Not to read, write or delete it: Java's own for Windows, by name as javac does not show it for Java 8.
        for (Object each : Class.forName("com.sun.nio.file.ExtendedOpenOption").getEnumConstants()) alone.add((OpenOption) each);
        try {
            Files.newByteChannel(file, alone.toArray(new OpenOption[0])).close();
            return false;
        } catch (AccessDeniedException notAllowed) {
            throw notAllowed;
        } catch (FileSystemException held) {
            return true;
        }
    }

    /** Written under another name and moved into place, so there is never half a file. */
    private static void write(Path to, byte[] bytes) throws IOException {
        Path half = to.resolveSibling(to.getFileName() + ".new");
        try {
            Files.write(half, bytes);
            try {
                Files.move(half, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException plain) {
                Files.move(half, to, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(half);
        }
    }

    // ---- The ini -----------------------------------------------------------------------------------------------

    private static List<String> lines(Path ini) throws IOException {
        List<String> lines = new ArrayList<String>(Arrays.asList(new String(Files.readAllBytes(ini), BYTES).split("\r\n|\n|\r", -1)));
        if (lines.get(lines.size() - 1).isEmpty()) lines.remove(lines.size() - 1);   // what follows the last line's end
        return lines;
    }

    private static void save(Path ini, List<String> lines) throws IOException {
        StringBuilder all = new StringBuilder();
        for (String line : lines) all.append(line).append("\r\n");
        write(ini, all.toString().getBytes(BYTES));
    }

    private static boolean isMine(String line) {
        String low = line.toLowerCase(Locale.ROOT).replace("\u00ef\u00bb\u00bf", "").trim();   // the mark some editors put first
        return low.startsWith("-javaagent:") && low.contains(JAR.toLowerCase(Locale.ROOT));
    }

    private static int mine(List<String> lines) {
        int count = 0;
        for (String line : lines) if (isMine(line)) count++;
        return count;
    }

    private static void without(List<String> lines) {
        for (int i = lines.size() - 1; i >= 0; i--) if (isMine(lines.get(i))) lines.remove(i);
    }

    private static void say(String line) {
        System.out.println(line);
    }
}
