package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import java.io.PrintStream;

/**
 * Error messages, set apart from everything else the interface prints.
 */
final class Messages {

    /**
     * The indent before every error message.
     */
    static final String INDENT = "    ";
    /**
     * The longest an error message's line may be.
     */
    static final int MAX_LENGTH = 100;

    private static final String RED = "\u001B[31m";
    private static final String RESET = "\u001B[0m";
    private static final String CUT = "...";

    private final PrintStream out;
    private final boolean colour;

    /**
     * Starts writing error messages to an output.
     *
     * @param out    the output
     * @param colour {@code true} to write them in red
     */
    Messages(
        final PrintStream out,
        final boolean colour
    ) {
        checkMessages(out);

        this.out = out;
        this.colour = colour;
    }

    /**
     * Starts writing error messages to an output, in colour if it's a terminal.
     *
     * @param out the output
     * @return the messages
     */
    static Messages forOutput(
        final PrintStream out
    ) {
        Preconditions.checkNotNull(
            out,
            "Messages.forOutput: out must not be null"
        );

        final boolean terminal = out == System.out &&
            System.console() != null &&
            System.console().isTerminal();
        return new Messages(out, terminal);
    }

    /**
     * Writes one error message.
     *
     * @param message the message
     */
    void error(
        final String message
    ) {
        Preconditions.checkNotNull(
            message,
            "Messages.error: message must not be null"
        );

        final String line = INDENT + oneLine(message);
        out.println((colour) ? RED + line + RESET : line);
        out.flush();
    }

    /**
     * Joins a message into one line that fits after the indent.
     *
     * @param message the message
     * @return the line, cut short if it's too long
     */
    static String oneLine(
        final String message
    ) {
        final String joined = message.strip().replaceAll("\\s*\\R\\s*", " ");
        final int room = MAX_LENGTH - INDENT.length();
        return (joined.length() <= room) ? joined : joined.substring(0, room - CUT.length()) + CUT;
    }

    // Checks that the output is given.
    private static void checkMessages(
        final PrintStream out
    ) {
        Preconditions.checkNotNull(
            out,
            "Messages: out must not be null"
        );
    }
}
