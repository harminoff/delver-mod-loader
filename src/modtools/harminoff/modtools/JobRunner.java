package harminoff.modtools;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;

/**
 * Where a job's process starts (Job makes its command). It reads what to run from its input, runs it, and says
 * "@failed" for work that throws. If the input closes, the game has gone, and so does the work.
 */
public final class JobRunner {
    private JobRunner() {
    }

    public static void main(String[] none) throws Exception {
        final InputStream input = System.in;
        DataInputStream in = new DataInputStream(input);
        String[] given = new String[in.readInt()];
        for (int i = 0; i < given.length; i++) {
            byte[] bytes = new byte[in.readInt()];
            in.readFully(bytes);
            given[i] = new String(bytes, "UTF-8");
        }
        System.setIn(new ByteArrayInputStream(new byte[0]));
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8");
        System.setOut(out);
        System.setErr(out);
        Thread watch = new Thread("game") {
            @Override
            public void run() {
                try {
                    while (input.read() >= 0) {
                        // Nothing more is sent.
                    }
                } catch (Throwable gone) {
                    // The same as its end.
                }
                Runtime.getRuntime().halt(3);
            }
        };
        watch.setDaemon(true);
        watch.start();

        int code = 1;
        try {
            Class.forName(given[0]).getMethod("main", String[].class)
                    .invoke(null, (Object) Arrays.copyOfRange(given, 1, given.length));
            code = 0;
        } catch (InvocationTargetException failed) {
            failed(failed.getCause());
        } catch (Throwable problem) {
            failed(problem);
        }
        System.out.flush();
        System.exit(code);   // whatever threads the game's classes have started
    }

    private static void failed(Throwable problem) {
        problem.printStackTrace();
        if (problem instanceof OutOfMemoryError) Report.failed("It ran out of memory.");
        else Report.failed("It stopped with an error (" + problem.getClass().getSimpleName()
                + (problem.getMessage() == null ? "" : ": " + problem.getMessage()) + "). modtools-log.txt, in Delver's folder, says more.");
    }
}
