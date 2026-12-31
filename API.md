# Mod Tools: how a mod uses it

The Mod Loader's Workshop item holds an ordinary code mod, package `harminoff.modtools`. It puts a **Mod Tools** button on
Delver's main menu, and behind it a list of the tools of the mods that are switched on. This page is what another mod needs
to put a tool there. It describes version **1** (`ModTools.api()`). Later versions add to it; nothing here is changed or
taken away.

A tool is three things:

1. a line in your mod's `tools/modtools.json`;
2. a class in your mod's `java` folder that extends `ToolWindow`;
3. for anything slow, a class with a `main` of its own, run as a `Job`.

`example/ModToolsExample` is a whole mod that does this. Everything below was tried with it in the game.

## tools/modtools.json

In your mod's own folder, UTF-8:

```json
{
  "tools": [
    {
      "name": "Import Doom maps",
      "about": "Makes levels for Delver from a map pack.",
      "window": "doomdelver.tools.ImportWindow",
      "order": 10
    }
  ]
}
```

| | |
|---|---|
| `name` | What the button says. Needed. |
| `about` | One line for the window's foot. May be left out. |
| `window` | The class to open: it extends `ToolWindow`, is `public`, and has a `public` constructor with no arguments. Needed. |
| `order` | Lower comes first: among your own tools, and your lowest places your mod among the others. 100 if left out. |

Your mod's title (from its `modInfo.json`) is the heading over its tools. The class is looked up only when the player opens
the tool, so the order mods are loaded in does not matter, and a new window is made each time. Tools need nothing in
`java/main.txt`.

## Compiling against it

You need the game's jar and Mod Tools' classes. The second comes from this repository:

```powershell
.\tools\build.ps1                                                  # makes build\modtools.jar
.\tools\build.ps1 -ApiTo "C:\...\your mod\lib\modtools.jar"        # and copies it there
```

```powershell
javac --release 8 -encoding UTF-8 -cp "delver.jar;lib\modtools.jar" -d java (your sources)
```

- Java 8 classes (`--release 8`): that is what the game runs on. Lambdas are fine.
- **Never ship `modtools.jar` or the package `harminoff.modtools` in your item.** The loader item brings it.
- `modtools.jar` is this repository's own code, with nothing of the game in it, so it may be kept in your repository or made
  when you build. The game's jar may not.

### When the loader item is not there

Someone who subscribed long ago may have your mod and not this one. Then `harminoff.modtools` does not exist, there is no Mod
Tools button, and `modtools.json` is not read. Your mod must go on working:

- Name `harminoff.modtools` only in the classes of your tools (windows, and the work of jobs). Nothing loads those but
  the list, so nothing goes wrong. Never name it in the class `java/main.txt` starts, not even in a field or a lambda there.
- Say so once in your log. Look on the first frame, not when you are started: mods are loaded in no order you can rely on.

```java
Gdx.app.postRunnable(() -> {
    try {
        Class.forName("harminoff.modtools.ModTools");
    } catch (ClassNotFoundException none) {
        log("Harminoff's Mod Loader is not switched on, so the tools are left out.");
    }
});
```

A setup program outside the game, which must leave `delver.jar` alone when the loader is in, looks in Delver's folder: `docs/DESIGN.md`,
under "How the loader gets in", has what to look for.

To open a tool from a button of your own menu, put the call in a class of its own, and call it only when that look has
succeeded: `new ImportWindow().open()`.

## A worked example

A file chosen inside the game, and a job that reads it. This is `CountWindow` and `CountWork` of the example mod, shortened.

`tools/modtools.json`:

```json
{"tools": [{"name": "Count the lines of a file", "about": "Reads a file.", "window": "modtoolsexample.CountWindow"}]}
```

The window. `build()` says what is in it, from your fields; when they change, call `rebuild()`:

```java
package modtoolsexample;

import harminoff.modtools.*;
import java.io.File;

public final class CountWindow extends ToolWindow {
    private static final String JOB = "Count lines";
    private File file;
    private Job job = Job.find(JOB);        // one left running when the window was closed, or null

    public CountWindow() {
        super("Count the lines of a file");
    }

    @Override
    protected void build() {
        about("The job goes on if you close this window, and stops if Delver does.");
        text(file == null ? "No file is chosen." : file.getPath()).dim();
        button("Choose a file", this::pick).hint("Any text file will do.");
        boolean running = job != null && job.isRunning();
        button("Count its lines", this::count).enabled(file != null && !running)
                .hint(file == null ? "Choose a file first." : "Counts them in a job.");
        if (job != null) job(job);          // its words, a bar and Stop; the window is built again when it ends
    }

    private void pick() {
        FilePicker.file("Choose a text file", "txt", "md").then(chosen -> {
            file = chosen;
            rebuild();
        }).open();
    }

    private void count() {
        job = new Job(JOB, CountWork.class).args(file.getPath()).start();
        rebuild();
    }
}
```

The work, in a process of its own:

```java
package modtoolsexample;

import harminoff.modtools.Report;
import java.io.File;
import java.nio.file.Files;
import java.util.List;

public final class CountWork {
    public static void main(String[] args) throws Exception {
        File file = new File(args[0]);
        List<String> lines = Files.readAllLines(file.toPath());
        if (lines.isEmpty()) {
            Report.failed(file.getName() + " is empty: choose one with something in it.");
            return;
        }
        for (int i = 0; i < lines.size(); i++) {
            Report.progress((i + 1) / (double) lines.size(), "Line " + (i + 1) + " of " + lines.size());
        }
        Report.done(file.getName() + " has " + lines.size() + " lines.");
    }
}
```

## ToolWindow

```java
public abstract class ToolWindow extends WindowOverlay      // the game's own window class

protected ToolWindow(String title)
```

**Yours to write**

```java
protected abstract void build();              // puts the rows in, from the top down; at opening and at each rebuild
protected void everyFrame(float delta);       // once a frame while it is the window in front
protected boolean onBack();                   // Escape, B or Back: return true if you did something else, such as a page back
protected void onClosed();                    // it has closed, however it was closed
```

**Yours to call**

```java
void open();                                  // over the main menu, another window, or the game being played
void close();                                 // what was under it is in front again
boolean isOpen();
void rebuild();                               // build() again before the next frame; keeps the scrolling and the place
void rebuildFromTop();                        // the same, from the top: for another page
void title(String text);                      // in build(), or before a rebuild
void about(String text);                      // in build(): what the foot says while nothing is pointed at
void say(String text);                        // at the foot, for five seconds
void ask(String question, String yes, Runnable action);    // a small window: the question, Cancel, and a button that does it
```

**The rows**, only inside `build()` (anywhere else they throw `IllegalStateException`):

```java
LineRow    heading(String text)
LineRow    text(String text)                                          // goes on to more lines when it is long
ButtonsRow button(String text, Runnable action)                       // as wide as the window
ButtonsRow buttons()                                                  // buttons().add("Up", ...).add("Down", ...)
TickRow    tickBox(String text, boolean on, Consumer<Boolean> changed)
ChoiceRow  choice(String text, List<String> choices, int chosen, IntConsumer changed)     // counted from 0
ChoiceRow  choice(String text, String[] choices, int chosen, IntConsumer changed)
SliderRow  slider(String text, float low, float high, float step, float value, Consumer<Float> changed)  // told when let go
FieldRow   field(String text, String value, Consumer<String> changed)                     // told at every letter
ListRow    list(int lines)                                            // scrolls; 0 lines: all the room there is
BarRow     bar(String text)
JobRow     job(Job job)
void       gap()
ButtonsRow footButton(String text, Runnable action)                   // at the foot beside Back, always in view
```

A row can be kept in a field and changed while the window shows, until the next `rebuild()`. Each method below gives back the
row, so calls can follow each other. All rows have:

```java
hint(String text)          // the foot says this while the pointer, the keys or the controller are on the row
enabled(boolean on)        // false: dimmed, and can't be used; let the hint say why
boolean enabled()
```

| Row | Its own methods |
|---|---|
| `LineRow` | `set(String)`, `colour(Color)`, `good()` (green), `bad()` (red), `dim()` (grey) |
| `ButtonsRow` | `add(String, Runnable)`; of the button added last: `about(String)` (a hint of its own), `set(String)` (its words); `even()`, after the last `add`: all as wide as each other |
| `TickRow` | `boolean on()`, `set(boolean)` |
| `ChoiceRow` | `int index()`, `String value()`, `set(int)` |
| `SliderRow` | `reading(Function<Float, String>)` (how the number is written), `float value()`, `set(float)` |
| `FieldRow` | `entered(Runnable)` (Enter, or a controller's Done), `most(int letters)`, `example(String)` (grey, while empty), `String text()`, `set(String)` |
| `ListRow` | `item(String, Runnable)`, `item(String text, String detail, Runnable)`, `item(String text, String detail, boolean chosen, Runnable)`; `about(String)` for the item added last; `empty(String)`; `int size()`. Add the items before the next row |
| `BarRow` | `set(float part, String text)`: 0 to 1, or less than 0 for "not known" |
| `JobRow` | `Job job()` |

`set` never calls your listener.

Good to know:

- Every row works with the mouse, the keys (arrows, Tab, Enter, Escape, Page Up and Down) and a controller (stick or D-pad,
  A, B, shoulder buttons). A field gives a controller a window of letters. You write nothing for it.
- What doesn't fit scrolls. The window is 340 units wide inside, or less on a small screen: about 40 letters a line.
- Everything runs on the game's own thread, and must: no reading of big files in a listener. Use a `Job`.
- If something of yours throws, the log has it, the window says so, and the game goes on.
- The game's font has Latin letters only: others are drawn as `?`. It has no `;`, `<`, `>` or `=` either, and they are drawn as
  `,`, `(`, `)` and `:`. What your code is given is always the true text.
- The window is the game's `WindowOverlay`, and the methods the game calls on it are final. Leave its fields alone.

## FilePicker

```java
FilePicker.file("Choose a map pack", "wad", "zip").then(this::take).open();
```

```java
static FilePicker file(String title, String... endings)               // no endings: any file
static FilePicker folder(String title)
static FilePicker fileOrFolder(String title, String... endings)

FilePicker then(Consumer<File> listener)       // on the game's thread, once the picker has closed
FilePicker cancelled(Runnable listener)        // closed with nothing chosen
FilePicker remember(String key)                // pickers with the same key share the folder last used; else the title is the key
FilePicker start(File folder)                  // starts there, whatever was used last
FilePicker place(String name, File folder)     // adds it to Places, if it is there
void open()
```

It starts in the folder last used (kept in `modtools-settings.txt`, in Delver's folder), else in Downloads. Its Places page has
Downloads, the desktop, documents, Delver's folder, the drives and a line to type a folder in. Under Proton the player's own
files are on drive `Z:` (`Z:\home\deck` on a Steam Deck), and it starts there; the file you are given has that path, and
opens like any other.

## Job

```java
Job job = new Job("Import maps", ImportWork.class)
        .args(pack.getPath(), out.getPath())
        .memory(1024)
        .then(ended -> { if (ended.state() == Job.State.DONE) ... })
        .start();
```

```java
new Job(String name, Class<?> main)            // the class whose main(String[]) does the work
new Job(String name, String main)              // by its name

// before start()
Job args(String... more)                       // any letters, any length
Job classPath(File... more)                    // looked in first
Job memory(int megabytes)                      // the most it may take
Job folder(File where)                         // the folder it works in; Delver's own if not said
Job environment(String key, String value)
Job then(Consumer<Job> listener)               // on the game's thread, once it has ended, however it ended
Job start()

void stop()
String name()
Job.State state()                              // WAITING, RUNNING, DONE, FAILED, STOPPED
boolean isRunning()
float progress()                               // 0 to 1; less than 0 while it hasn't said
String message()                               // what it said last: what it is doing, then what was done or why it failed
static Job find(String name)                   // the newest of that name since Delver started, running or not; or null
static List<Job> running()
```

A job is a process of its own on the Java the game runs on, with no window (`java.awt.headless=true`). On its class path are the
place its class came from, Mod Tools, the game's jar, and the `java` folder of every mod that is on. So it can use the
game's classes without touching what the running game holds in them. It has no graphics, no sound and no `Gdx` unless it makes
one, and it does not see what your mod keeps in memory in the game: give it what it needs in `args`.

It goes on when its window is closed; while it runs the Mod Tools list shows it too. It ends when Delver does. `stop()`
ends it at once, wherever it is: write to another name and rename last, so half a file is never taken for a whole one.
A `Job` is started once; make another to do it again. Two jobs of one name can run at once if you let them: ask
`isRunning()` first.

### What the work says

One line at a time on its output, UTF-8:

| Line | |
|---|---|
| `@progress 0.42 what it is doing` | 0 to 1 and words for the player. `-1` for "not known". |
| `@done what was done` | It worked. |
| `@failed why, in words for the player` | It didn't. |
| anything else | Goes in `modtools-log.txt`, with the job's name in front. |

`harminoff.modtools.Report` writes them: `Report.progress(double part, String doing)`, `Report.done(String what)`,
`Report.failed(String why)`. A program that is also run by hand can print the lines itself.

After `@done` or `@failed` return from `main`: the job has ended once its process has. A `main` that throws has failed; the
log has the stack trace, and the player is told the error and where the log is. One that ends without a word is `DONE` if its
exit code is 0, else `FAILED`.

## ModTools

```java
static int api()                               // 1
static void open(Overlay window)               // for a window of the game's own kind; ToolWindow.open() uses it
static void log(String line)                   // modtools-log.txt, in Delver's folder, new each time Delver starts
static void log(String line, Throwable problem)
```

Every other class or method in the package that is public is there for the game or for Java, and may change.

## Trying it

`tools\make-test-copy.ps1` makes a throwaway copy of the game in `test\game` with the loader, Mod Tools and the example mod;
put your own mod's folder in `test\game\mods`. `tools\run-test.ps1 <name>` plays a script from `tests` in it: the pointer, the
keys and a controller, and pictures in `test\shots`. The steps are listed at the top of
`tests\driver\src\modtoolsdriver\Driver.java`.
