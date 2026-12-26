package harminoff.modtools;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Long work, done by a class with a main of its own in a process of its own, on the Java the game runs on, with no window.
 * The game goes on meanwhile, a bad file can't bring it down, and the game's own classes can be used without touching
 * what the game holds in them.
 *
 *     Job job = new Job("Import maps", ImportWork.class).args(file.getPath()).then(ended -> rebuild()).start();
 *
 * The work says how it goes a line at a time on its output (Report has these ready made):
 *
 *     @progress 0.42 what it is doing
 *     @done what was done
 *     @failed why, in words for the player
 *
 * Any other line goes in modtools-log.txt. A job goes on when its window is closed; find() gives it to the next window.
 * It ends with the game.
 */
public final class Job {
    public enum State {
        /** Made, and not started. */
        WAITING, RUNNING, DONE, FAILED,
        /** Stopped by the player, or by stop(). */
        STOPPED
    }

    /** Jobs started since the game was, the newest last. */
    private static final List<Job> ALL = new ArrayList<Job>();
    private static boolean endsWithGame;

    private final String name, main;
    private final List<String> args = new ArrayList<String>();
    private final List<File> first = new ArrayList<File>();
    private final Map<String, String> environment = new TreeMap<String, String>();
    private final List<Consumer<Job>> then = new ArrayList<Consumer<Job>>();
    private File folder;
    private int memory;

    private Process process;
    private volatile State state = State.WAITING;
    private volatile float progress = -1f;
    private volatile String message = "";
    /** Set by the thread that listens to the work, once it is over; the game's thread then tells the listeners. */
    private volatile State ended;
    /** Its last words, kept back until the process is gone too, so that they are never read of a job still running. */
    private volatile String outcome = "";
    private volatile boolean stopping;

    /** name is what the player reads and what find() knows it by. main is the class whose main does the work. */
    public Job(String name, String main) {
        this.name = name;
        this.main = main;
    }

    public Job(String name, Class<?> main) {
        this(name, main.getName());
        File place = placeOf(main);
        if (place != null) first.add(place);
    }

    // ---- Before it starts --------------------------------------------------------------------------------------

    /** What main is given; more calls add more. Any letters will do, and any length. */
    public Job args(String... more) {
        args.addAll(Arrays.asList(more));
        return this;
    }

    /** Jars and folders to look for classes in, before the game's jar and the mods' java folders, which it always has. */
    public Job classPath(File... more) {
        first.addAll(Arrays.asList(more));
        return this;
    }

    /** The most memory it may take, in megabytes. Java decides if it isn't said. */
    public Job memory(int megabytes) {
        memory = megabytes;
        return this;
    }

    /** The folder it works in. Delver's own if it isn't said. */
    public Job folder(File where) {
        folder = where;
        return this;
    }

    public Job environment(String key, String value) {
        environment.put(key, value);
        return this;
    }

    /** Called on the game's thread once it has ended, however it ended: ask state(). Before or after start(). */
    public Job then(Consumer<Job> listener) {
        then.add(listener);
        return this;
    }

    /** Starts it. If even that fails the job has FAILED, and then() is told as for any other. */
    public Job start() {
        if (state != State.WAITING) throw new IllegalStateException(name + " was started already: make another Job");
        state = State.RUNNING;
        synchronized (ALL) {
            ALL.add(this);
            if (!endsWithGame) {
                endsWithGame = true;
                Runtime.getRuntime().addShutdownHook(new Thread("modtools-jobs") {
                    @Override
                    public void run() {
                        for (Job job : all()) if (job.process != null) job.process.destroy();
                    }
                });
            }
        }
        ModTools.log("[" + name + "] started: " + main);
        try {
            ProcessBuilder builder = new ProcessBuilder(command());
            builder.redirectErrorStream(true);
            if (folder != null) builder.directory(folder);
            builder.environment().putAll(environment);
            process = builder.start();
            // Given on its input, not the command line, which on Windows loses letters and has a longest length. The
            // input is then left open: when it closes the game has gone, and the work stops (JobRunner).
            DataOutputStream out = new DataOutputStream(process.getOutputStream());
            out.writeInt(args.size() + 1);
            write(out, main);
            for (String arg : args) write(out, arg);
            out.flush();
        } catch (Throwable problem) {
            ModTools.log("[" + name + "] could not be started", problem);
            if (process != null) process.destroy();
            outcome = "It could not be started: " + problem.getMessage();
            ended = State.FAILED;
            return this;
        }
        Thread listener = new Thread("modtools-job") {
            @Override
            public void run() {
                listen();
            }
        };
        listener.setDaemon(true);
        listener.start();
        return this;
    }

    private static void write(DataOutputStream out, String text) throws IOException {
        byte[] bytes = (text == null ? "" : text).getBytes("UTF-8");
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    // ---- While it runs, and after ------------------------------------------------------------------------------

    /** Stops it at once, wherever it is. Work that must not leave half a file writes it under another name and renames it last. */
    public void stop() {
        if (state != State.RUNNING || ended != null) return;
        stopping = true;
        process.destroy();
    }

    public String name() {
        return name;
    }

    public State state() {
        return state;
    }

    public boolean isRunning() {
        return state == State.RUNNING;
    }

    /** How far it is, from 0 to 1; less than 0 while it hasn't said. */
    public float progress() {
        return progress;
    }

    /** What it said last: what it is doing, then what was done or why it failed. */
    public String message() {
        return message;
    }

    /** The newest job of that name started since the game was, running or ended; null if there is none. */
    public static Job find(String name) {
        List<Job> all = all();
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).name.equals(name)) return all.get(i);
        return null;
    }

    /** The jobs that are running now. */
    public static List<Job> running() {
        List<Job> running = new ArrayList<Job>();
        for (Job job : all()) if (job.isRunning()) running.add(job);
        return running;
    }

    private static List<Job> all() {
        synchronized (ALL) {
            return new ArrayList<Job>(ALL);
        }
    }

    /** Once a frame, on the game's thread: jobs that are over are said to be, and their listeners told. */
    static void everyFrame() {
        if (ALL.isEmpty()) return;
        for (Job job : all()) {
            if (job.ended == null || job.state != State.RUNNING) continue;
            job.message = job.outcome;
            job.state = job.ended;
            ModTools.log("[" + job.name + "] " + job.state.name().toLowerCase(java.util.Locale.ROOT) + ": " + job.message);
            for (Consumer<Job> listener : job.then) {
                try {
                    listener.accept(job);
                } catch (Throwable problem) {
                    ModTools.log("[" + job.name + "] what was to follow it failed", problem);
                }
            }
        }
    }

    /** On a thread of its own: reads what the work says until it is over. */
    private void listen() {
        State last = null;
        int code = -1;
        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream(), "UTF-8"));
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                if (line.startsWith("@progress")) {
                    progressed(line.substring(9).trim());
                } else if (line.startsWith("@done")) {
                    last = State.DONE;
                    outcome = line.substring(5).trim();
                    progress = 1f;
                } else if (line.startsWith("@failed")) {
                    last = State.FAILED;
                    outcome = line.substring(7).trim();
                } else {
                    ModTools.log("[" + name + "] " + line);
                }
            }
        } catch (IOException gone) {
            // Stopped in the middle of a line.
        }
        try {
            code = process.waitFor();
        } catch (InterruptedException ignored) {
            // The game is going.
        }
        if (stopping && last == null) {
            outcome = "Stopped.";
            last = State.STOPPED;
        } else if (last == null) {
            last = code == 0 ? State.DONE : State.FAILED;
            outcome = code == 0 ? "Done." : "It stopped before it was done. modtools-log.txt, in Delver's folder, may say why.";
        }
        if (outcome.isEmpty()) outcome = last == State.DONE ? "Done." : "It failed.";
        ended = last;
    }

    private void progressed(String said) {
        int space = said.indexOf(' ');
        String number = space < 0 ? said : said.substring(0, space);
        try {
            float value = Float.parseFloat(number);
            progress = value < 0f || Float.isNaN(value) ? -1f : Math.min(1f, value);
            if (space >= 0) message = said.substring(space + 1).trim();
        } catch (NumberFormatException noNumber) {
            message = said;
        }
    }

    // ---- The command -------------------------------------------------------------------------------------------

    private List<String> command() {
        File bin = new File(System.getProperty("java.home"), "bin");
        File java = new File(bin, "javaw.exe");   // no black window beside the game
        if (!java.isFile()) java = new File(bin, "java.exe");
        if (!java.isFile()) java = new File(bin, "java");
        Set<String> places = new LinkedHashSet<String>();
        for (File each : first) places.add(each.getAbsolutePath());
        places.add(String.valueOf(placeOf(Job.class)));
        ClassLoader loader = ClassLoader.getSystemClassLoader();
        if (loader instanceof URLClassLoader) for (URL url : ((URLClassLoader) loader).getURLs()) places.add(String.valueOf(file(url)));
        for (String each : System.getProperty("java.class.path").split(File.pathSeparator)) places.add(new File(each).getAbsolutePath());
        StringBuilder path = new StringBuilder();
        for (String each : places) {
            if (each.equals("null")) continue;
            if (path.length() > 0) path.append(File.pathSeparator);
            path.append(each);
        }
        List<String> command = new ArrayList<String>();
        command.add(java.getPath());
        command.add("-Djava.awt.headless=true");
        if (memory > 0) command.add("-Xmx" + memory + "m");
        command.add("-cp");
        command.add(path.toString());
        command.add(JobRunner.class.getName());
        return command;
    }

    /** The folder or jar a class was loaded from, or null. */
    static File placeOf(Class<?> loaded) {
        try {
            return file(loaded.getProtectionDomain().getCodeSource().getLocation());
        } catch (Throwable unknown) {
            return null;
        }
    }

    private static File file(URL url) {
        try {
            return new File(url.toURI()).getAbsoluteFile();
        } catch (Throwable notAFile) {
            return null;
        }
    }
}
