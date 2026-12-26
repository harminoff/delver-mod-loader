package harminoff.modtools;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;

/** How far a job is: its words, a bar, and Stop while it runs. Once it has ended, what came of it. */
public final class JobRow extends Row<JobRow> {
    private final Job job;
    private final Table table = new Table();
    private final BarRow bar;
    private final ButtonsRow stop;
    private boolean ran;

    JobRow(ToolWindow window, final Job job, float width, int line) {
        super(window);
        this.job = job;
        bar = new BarRow(window, "", width);
        stop = new ButtonsRow(window, false, line).add("Stop", new Runnable() {
            @Override
            public void run() {
                job.stop();
            }
        }).about("Stops " + job.name() + ".");
        table.add(bar.actor()).width(width).align(Align.left);
        table.row();
        table.add(stop.actor()).align(Align.right).padTop(3f);
        everyFrame(0f);
    }

    public Job job() {
        return job;
    }

    @Override
    void everyFrame(float delta) {
        Job.State state = job.state();
        String message = job.message();
        bar.set(state == Job.State.DONE ? 1f : state == Job.State.RUNNING ? job.progress() : Math.max(0f, job.progress()),
                message.isEmpty() ? job.name() : message);
        bar.tone(state == Job.State.DONE ? Look.GOOD : state == Job.State.FAILED || state == Job.State.STOPPED ? Look.BAD : Color.WHITE);
        boolean running = state == Job.State.RUNNING;
        stop.shown(running);
        if (ran && !running) window.rebuild();   // what build() says of a job that runs is out of date
        ran = running;
    }

    @Override
    Actor actor() {
        return table;
    }
}
