package modtoolsexample;

import harminoff.modtools.FilePicker;
import harminoff.modtools.Job;
import harminoff.modtools.ToolWindow;

import java.io.File;

/** The worked example of API.md: a file chosen in the game, and a job that reads it. */
public final class CountWindow extends ToolWindow {
    private static final String JOB = "Count lines";
    private File file;
    private boolean slowly = true;
    /** The job this window shows: one that was left running is found again when the window is opened again. */
    private Job job = Job.find(JOB);

    public CountWindow() {
        super("Count the lines of a file");
    }

    @Override
    protected void build() {
        about("The job goes on if you close this window, and stops if Delver does.");
        text(file == null ? "No file is chosen." : file.getPath()).dim();
        button("Choose a file", this::pick).hint("Any text file will do.");
        tickBox("Take your time over it", slowly, on -> slowly = on).hint("Reads slowly, so the bar can be seen to move.");
        boolean running = job != null && job.isRunning();
        button("Count its lines", this::count).enabled(file != null && !running)
                .hint(file == null ? "Choose a file first." : running ? "It is counting already." : "Counts them in a job.");
        if (job != null) {
            gap();
            job(job);
        }
    }

    private void pick() {
        FilePicker.file("Choose a text file", "txt", "md", "json").then(chosen -> {
            file = chosen;
            rebuild();
        }).open();
    }

    private void count() {
        job = new Job(JOB, CountWork.class).args(file.getPath(), String.valueOf(slowly)).memory(256).start();
        rebuild();
    }
}
