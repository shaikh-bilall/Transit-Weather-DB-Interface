package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import java.io.PrintStream;

/**
 * How the interface's output is shown: colour and box-drawing characters where the output has them.
 */
final class Terminal {

    /**
     * Ends every style.
     */
    static final String RESET = "\u001B[0m";
    /**
     * Bold text.
     */
    static final String BOLD = "\u001B[1m";
    /**
     * Dimmed text.
     */
    static final String DIM = "\u001B[2m";
    /**
     * Red text.
     */
    static final String RED = "\u001B[31m";
    /**
     * Green text.
     */
    static final String GREEN = "\u001B[32m";
    /**
     * Cyan text.
     */
    static final String CYAN = "\u001B[36m";

    // Anyone can ask for plain output this way, whatever program they run.
    private static final String NO_COLOR = "NO_COLOR";

    private final boolean interactive;
    private final boolean colour;
    private final boolean boxDrawing;

    /**
     * Describes an output.
     *
     * @param interactive {@code true} if a person watches the output as it's written
     * @param colour      {@code true} to show styles
     * @param boxDrawing  {@code true} if the output can show box-drawing characters
     */
    Terminal(
        final boolean interactive,
        final boolean colour,
        final boolean boxDrawing
    ) {
        this.interactive = interactive;
        this.colour = colour;
        this.boxDrawing = boxDrawing;
    }

    /**
     * Describes an output: in colour only if it's a terminal and colour isn't turned off.
     *
     * @param out the output
     * @return its description
     */
    static Terminal forOutput(
        final PrintStream out
    ) {
        Preconditions.checkNotNull(
            out,
            "Terminal.forOutput: out must not be null"
        );

        final boolean interactive = (out == System.out || out == System.err) &&
            System.console() != null &&
            System.console().isTerminal();
        final String noColor = System.getenv(NO_COLOR);
        final boolean colour = interactive && (noColor == null || noColor.isEmpty());
        final boolean boxDrawing = out.charset().newEncoder().canEncode(Glyphs.BOX.all());
        return new Terminal(interactive, colour, boxDrawing);
    }

    /**
     * @return {@code true} if a person watches the output as it's written
     */
    boolean interactive() {
        return interactive;
    }

    /**
     * @return the characters the output draws boxes with
     */
    Glyphs glyphs() {
        return (boxDrawing) ? Glyphs.BOX : Glyphs.ASCII;
    }

    /**
     * Styles a text, if the output shows styles.
     *
     * @param text   the text
     * @param styles the styles, such as {@link #BOLD} and {@link #RED}
     * @return the styled text
     */
    String paint(
        final String text,
        final String... styles
    ) {
        Preconditions.checkNotNull(
            text,
            "Terminal.paint: text must not be null"
        );

        return (colour && styles.length > 0) ? String.join("", styles) + text + RESET : text;
    }

    /**
     * The characters lines and boxes are drawn with.
     *
     * @param line   a horizontal line
     * @param wall   a vertical line
     * @param top    a joint opening downwards
     * @param bottom a joint opening upwards
     * @param rule   the line under a table's headings
     * @param dot    the separator between parts of a line
     */
    record Glyphs(
        String line,
        String wall,
        String top,
        String bottom,
        String rule,
        String dot
    ) {

        /**
         * Box-drawing characters.
         */
        static final Glyphs BOX = new Glyphs("═", "║", "╦", "╩", "─", "·");
        /**
         * Plain ASCII, for outputs that can't show box-drawing characters.
         */
        static final Glyphs ASCII = new Glyphs("=", "|", "+", "+", "-", "|");

        /**
         * @return every character, as one text
         */
        String all() {
            return line + wall + top + bottom + rule + dot;
        }
    }
}
