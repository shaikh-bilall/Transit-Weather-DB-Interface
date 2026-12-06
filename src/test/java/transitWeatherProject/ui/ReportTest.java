package transitWeatherProject.ui;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportTest {

    private static final String NEWLINE = System.lineSeparator();

    // Reports on an output described by the given terminal, and returns what was printed.
    private static String reported(
        final Terminal terminal,
        final Consumer<Report> messages
    ) {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        messages.accept(new Report(new PrintStream(bytes, true, StandardCharsets.UTF_8), terminal));
        return bytes.toString(StandardCharsets.UTF_8);
    }

    // Reports in colour, as on a terminal, and returns what was printed.
    private static String inColour(
        final Consumer<Report> messages
    ) {
        return reported(new Terminal(false, true, true), messages);
    }

    // Reports without colour, as into a file, and returns what was printed.
    private static String plain(
        final Consumer<Report> messages
    ) {
        return reported(new Terminal(false, false, true), messages);
    }

    // ---------- the happy path is green ----------

    @Test
    void aCompletedActionIsGreen() {
        assertEquals(
            "Delete " + Terminal.GREEN + "Success" + Terminal.RESET + ": all data was deleted." + NEWLINE,
            inColour(report -> report.success("Delete", "all data was deleted."))
        );
    }

    @Test
    void aCompletedOperationIsGreen() {
        final String output = inColour(report -> report.finished("Repopulate", true, 1.5));

        assertTrue(
            output.contains("Repopulate " + Terminal.GREEN + "completed successfully" + Terminal.RESET),
            output
        );
    }

    // ---------- anything else is red ----------

    @Test
    void aFailureIsBoldRed() {
        assertEquals(
            "Load " + Terminal.BOLD + Terminal.RED + "Failure" + Terminal.RESET
            + ": BusStop: broken." + NEWLINE,
            inColour(report -> report.failure("Load", "BusStop: broken."))
        );
    }

    @Test
    void whatAFailureLeftBehindIsRed() {
        assertEquals(
            "  " + Terminal.RED + "The rows were kept." + Terminal.RESET + NEWLINE,
            inColour(report -> report.consequence("The rows were kept."))
        );
    }

    @Test
    void aMistakeHasARedLabelAndAPlainExplanation() {
        assertEquals(
            "  " + Terminal.RED + "Invalid first date" + Terminal.RESET + ": That isn't a date." + NEWLINE,
            inColour(report -> report.mistake("Invalid first date", "That isn't a date."))
        );
    }

    @Test
    void aDeclinedActionIsRed() {
        assertEquals(
            Terminal.RED + "Nothing was changed." + Terminal.RESET + NEWLINE,
            inColour(Report::cancelled)
        );
    }

    @Test
    void anOperationWithFailuresIsBoldRed() {
        final String output = inColour(report -> report.finished("Add data", false, 1.5));

        assertTrue(
            output.contains(
                "Add data " + Terminal.BOLD + Terminal.RED + "completed with failures" + Terminal.RESET
            ),
            output
        );
    }

    // ---------- plain output ----------

    @Test
    void messagesArePlainWithoutColour() {
        assertEquals(
            "Load Failure: broken." + NEWLINE + "  Unknown option: 'x'." + NEWLINE,
            plain(report -> {
                report.failure("Load", "broken.");
                report.mistake("Unknown option", "'x'.");
            })
        );
    }

    @Test
    void aMessageIsJoinedIntoOneLine() {
        assertEquals(
            "The database said: something went wrong",
            Report.oneLine("The database said:\n  something went wrong\n")
        );
    }

    // ---------- progress ----------

    @Test
    void progressStaysAsItsOwnLineWhenNobodyWatches() {
        assertEquals(
            "Running query..." + NEWLINE + "Query Success: 1 row." + NEWLINE,
            plain(report -> {
                report.progress("Running query...");
                report.success("Query", "1 row.");
            })
        );
    }

    @Test
    void progressIsReplacedByTheNextMessageWhenSomeoneWatches() {
        final String output = reported(
            new Terminal(true, false, true),
            report -> {
                report.progress("Running query...");
                report.success("Query", "1 row.");
            }
        );

        assertEquals("Running query...\r\u001B[2KQuery Success: 1 row." + NEWLINE, output);
    }
}
