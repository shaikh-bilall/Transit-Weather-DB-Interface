package transitWeatherProject.ui;

import com.google.common.base.Preconditions;
import java.io.PrintStream;

/**
 * Error messages: on a line of their own, indented, in red in a terminal, so an
 * error stands out from menus, prompts, results and status lines, which are printed
 * plainly. An error is one line; text from elsewhere, such as a database's error, is
 * joined into one line and cut short if it's too long.
 */
final class Messages {

    static final String INDENT = "    ";
    static final int MAX_LENGTH = 100;

    private static final String RED = "\u001B[31m";
    private static final String RESET = "\u001B[0m";
    private static final String CUT = "...";

    private final PrintStream out;
    private final boolean colour;

    Messages(PrintStream out, boolean colour) {
        Preconditions.checkNotNull(out, "Messages: out must not be null");
        this.out = out;
        this.colour = colour;
    }

    /** Colour only when writing to a terminal; a file or a test gets plain text. */
    static Messages forOutput(PrintStream out) {
        Preconditions.checkNotNull(out, "Messages.forOutput: out must not be null");
        boolean terminal = out == System.out && System.console() != null && System.console().isTerminal();
        return new Messages(out, terminal);
    }

    void error(String message) {
        Preconditions.checkNotNull(message, "Messages.error: message must not be null");
        String line = INDENT + oneLine(message);
        out.println(colour ? RED + line + RESET : line);
        out.flush();
    }

    static String oneLine(String message) {
        String joined = message.strip().replaceAll("\\s*\\R\\s*", " ");
        int room = MAX_LENGTH - INDENT.length();
        return joined.length() <= room ? joined : joined.substring(0, room - CUT.length()) + CUT;
    }
}
