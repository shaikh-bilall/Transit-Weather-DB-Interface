package transitWeatherProject.ui;

import org.junit.jupiter.api.Test;

import transitWeatherProject.logic.domain.BatchOutcome;
import transitWeatherProject.logic.domain.LoadReport;
import transitWeatherProject.logic.domain.RejectedRow;
import transitWeatherProject.logic.domain.TableStats;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class LoadSummaryPrinterTest {

    // Shows a load's summary, in colour or not, and returns what was printed.
    private static String shown(
        final LoadReport report,
        final boolean colour
    ) {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        new LoadSummaryPrinter(out, new Terminal(false, colour, true)).print(report);
        return bytes.toString(StandardCharsets.UTF_8);
    }

    // Shows a load's summary without colour and returns what was printed.
    private static String shown(
        final LoadReport report
    ) {
        return shown(report, false);
    }

    // Counts for a table that rejected one row and had one removed.
    private static TableStats stopsWithProblems() {
        final TableStats stops = new TableStats("BusStop");
        stops.rowsRead = 7;
        stops.record(new BatchOutcome(5, 1, List.of(new RejectedRow("bad stop name", "BusStop.csv:4"))));
        stops.removed().add("orphaned stop", 1, List.of("20000"));
        return stops;
    }

    // ---------- counts ----------

    @Test
    void showsEachTablesNameAndCounts() {
        final TableStats routes = new TableStats("BusRoute");
        routes.rowsRead = 3;
        routes.record(new BatchOutcome(3, 0, List.of()));

        final String output = shown(new LoadReport(List.of(routes, stopsWithProblems())));

        assertTrue(output.contains("BusRoute"), output);
        assertTrue(output.contains("BusStop"), output);
        assertTrue(output.contains("7"), output);
        assertTrue(output.contains("5"), output);
    }

    // ---------- reasons ----------

    @Test
    void showsWhyRowsWereRejectedOrRemovedWithSamples() {
        final String output = shown(new LoadReport(List.of(stopsWithProblems())));

        for (String text : List.of("bad stop name", "BusStop.csv:4", "orphaned stop", "20000")) {
            assertTrue(output.contains(text), text + " in:\n" + output);
        }
    }

    @Test
    void highlightsWhyRowsWereRejectedOrRemovedAsProblems() {
        final String output = shown(new LoadReport(List.of(stopsWithProblems())), true);

        assertTrue(output.contains(Terminal.RED + "Rejected BusStop rows:" + Terminal.RESET), output);
        assertTrue(output.contains(Terminal.RED + "Removed BusStop rows"), output);
    }

    @Test
    void showsTheCountsBeforeTheReasons() {
        final String output = shown(new LoadReport(List.of(stopsWithProblems())));

        assertTrue(output.indexOf("BusStop") < output.indexOf("bad stop name"), output);
        assertTrue(output.indexOf("BusStop") < output.indexOf("orphaned stop"), output);
    }
}
