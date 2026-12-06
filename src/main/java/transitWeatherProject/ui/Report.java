package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import java.io.PrintStream;

/**
 * The one-line messages that say how an action went: green when it completed, red for anything else.
 */
final class Report {

    // A finished step replaces its progress line.
    private static final String ERASE_LINE = "\r\u001B[2K";
    private static final String INDENT = "  ";

    private final PrintStream out;
    private final Terminal terminal;
    private boolean progressShown;

    /**
     * Starts writing messages to an output.
     *
     * @param out      the output
     * @param terminal how the output is shown
     */
    Report(
        final PrintStream out,
        final Terminal terminal
    ) {
        checkReport(
            out,
            terminal
        );

        this.out = out;
        this.terminal = terminal;
    }

    /**
     * @return how the output is shown
     */
    Terminal terminal() {
        return terminal;
    }

    /**
     * Shows what is running now, until the next message replaces it.
     *
     * @param text what is running
     */
    void progress(
        final String text
    ) {
        Preconditions.checkNotNull(
            text,
            "Report.progress: text must not be null"
        );

        clearProgress();
        if (terminal.interactive()) {
            out.print(text);
            progressShown = true;
        } else {
            out.println(text);
        }
        out.flush();
    }

    /**
     * Removes the progress line, if one is showing.
     */
    void clearProgress() {
        if (progressShown) {
            out.print(ERASE_LINE);
            progressShown = false;
        }
    }

    /**
     * Says that an action completed.
     *
     * @param operation the action, such as {@code Load}
     * @param message   what it did
     */
    void success(
        final String operation,
        final String message
    ) {
        write(operation + " " + terminal.paint("Success", Terminal.GREEN) + ": " + oneLine(message));
    }

    /**
     * Says that an action failed.
     *
     * @param operation the action, such as {@code Load}
     * @param message   why it failed
     */
    void failure(
        final String operation,
        final String message
    ) {
        final String label = terminal.paint("Failure", Terminal.BOLD, Terminal.RED);
        write(operation + " " + label + ": " + oneLine(message));
    }

    /**
     * Says what a failure left behind, under the failure.
     *
     * @param message what it left behind
     */
    void consequence(
        final String message
    ) {
        write(INDENT + terminal.paint(oneLine(message), Terminal.RED));
    }

    /**
     * Says why something the user typed can't be used, under the prompt that asks for it again.
     *
     * @param label   what was typed, such as {@code Invalid first date}
     * @param message why it can't be used, and what to type instead
     */
    void mistake(
        final String label,
        final String message
    ) {
        write(INDENT + terminal.paint(label, Terminal.RED) + ": " + oneLine(message));
    }

    /**
     * Says that the user declined an action.
     */
    void cancelled() {
        write(terminal.paint("Nothing was changed.", Terminal.RED));
    }

    /**
     * Says how a whole operation went, after the lines of its steps.
     *
     * @param operation the operation, such as {@code Repopulate}
     * @param succeeded {@code true} if every step completed
     * @param seconds   how long it took
     */
    void finished(
        final String operation,
        final boolean succeeded,
        final double seconds
    ) {
        Preconditions.checkNotNull(
            operation,
            "Report.finished: operation must not be null"
        );

        clearProgress();
        out.println();
        if (succeeded) {
            out.printf(
                "%s %s in %.1f s.%n",
                operation,
                terminal.paint("completed successfully", Terminal.GREEN),
                seconds
            );
        } else {
            out.printf(
                "%s %s; see the Failure lines above.%n",
                operation,
                terminal.paint("completed with failures", Terminal.BOLD, Terminal.RED)
            );
        }
        out.flush();
    }

    /**
     * Highlights the part of a message that isn't on the happy path, such as rejected rows.
     *
     * @param text the part
     * @return the part, highlighted
     */
    String highlight(
        final String text
    ) {
        return terminal.paint(text, Terminal.RED);
    }

    /**
     * Joins a message into one line.
     *
     * @param message the message
     * @return the line
     */
    static String oneLine(
        final String message
    ) {
        Preconditions.checkNotNull(
            message,
            "Report.oneLine: message must not be null"
        );

        return message.strip().replaceAll("\\s*\\R\\s*", " ");
    }

    // Checks that the output and the terminal are given.
    private static void checkReport(
        final PrintStream out,
        final Terminal terminal
    ) {
        Preconditions.checkNotNull(
            out,
            "Report: out must not be null"
        );
        Preconditions.checkNotNull(
            terminal,
            "Report: terminal must not be null"
        );
    }

    // Writes one finished line in place of any progress line.
    private void write(
        final String line
    ) {
        clearProgress();
        out.println(line);
        out.flush();
    }
}
