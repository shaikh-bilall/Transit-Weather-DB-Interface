package transitWeatherProject.ui;

import org.junit.jupiter.api.Test;

import transitWeatherProject.logic.domain.QueryResult;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ResultTableTest {

    // Shows a result on a plain output that can draw boxes, and returns what was printed.
    private static String shown(
        final QueryResult result
    ) {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        new ResultTable(out, new Terminal(false, false, true)).print(result);
        return bytes.toString(StandardCharsets.UTF_8);
    }

    // ---------- results ----------

    @Test
    void showsEveryColumnAndValueOfAResult() {
        final String output = shown(new QueryResult(
            List.of("RouteNumber", "RouteDestination", "LatePercentage"),
            List.of(
                List.of("11", "Downtown", "50.0"),
                List.of("24", "Polo Park", "75.5"),
                List.of("BLUE", "University", QueryResult.NULL)
            ),
            false
        ));

        for (String text : List.of(
            "RouteNumber", "RouteDestination", "LatePercentage",
            "11", "Downtown", "50.0", "24", "Polo Park", "75.5", "BLUE", "University", QueryResult.NULL
        )) {
            assertTrue(output.contains(text), text + " in:\n" + output);
        }
    }

    @Test
    void showsSeveralRowsAsATableUnderARule() {
        final String output = shown(new QueryResult(
            List.of("Route"),
            List.of(List.of("x"), List.of("y"), List.of("z")),
            false
        ));

        assertTrue(output.contains("  Route" + System.lineSeparator() + "  ─────"), output);
    }

    @Test
    void showsASingleRowsColumnsAndValues() {
        final String output = shown(new QueryResult(
            List.of("StopNumber", "StopName"),
            List.of(List.of("10001", "Southbound Osborne at Mulvey")),
            false
        ));

        for (String text : List.of("StopNumber", "StopName", "10001", "Southbound Osborne at Mulvey")) {
            assertTrue(output.contains(text), text + " in:\n" + output);
        }
    }

    @Test
    void showsNothingForAResultWithoutRows() {
        final String output = shown(new QueryResult(List.of("A"), List.of(), false));

        assertTrue(output.isEmpty(), output);
    }
}
