package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.QueryResult;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Shows a query's result.
 */
final class ResultTable {

    private static final int MAX_WIDTH = 40;
    private static final String CUT = "...";
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?([eE][-+]?\\d+)?");

    private final PrintStream out;
    private final String ruleGlyph;

    /**
     * Starts showing results on an output.
     *
     * @param out      the output
     * @param terminal how the output is shown
     */
    ResultTable(
        final PrintStream out,
        final Terminal terminal
    ) {
        checkResultTable(
            out,
            terminal
        );

        this.out = out;
        this.ruleGlyph = terminal.glyphs().rule();
    }

    /**
     * Shows a result's rows: a single row in full, several as a table, and nothing if none match.
     *
     * @param result the result
     */
    void print(
        final QueryResult result
    ) {
        Preconditions.checkNotNull(
            result,
            "ResultTable.print: result must not be null"
        );

        if (
            result.rows().size() == 1 &&
            !result.moreRows()
        ) {
            out.println();
            printRecord(result.columns(), result.rows().getFirst());
        } else if (!result.rows().isEmpty()) {
            out.println();
            printTable(result);
        }
    }

    // Checks that the output and the terminal are given.
    private static void checkResultTable(
        final PrintStream out,
        final Terminal terminal
    ) {
        Preconditions.checkNotNull(
            out,
            "ResultTable: out must not be null"
        );
        Preconditions.checkNotNull(
            terminal,
            "ResultTable: terminal must not be null"
        );
    }

    // Shows a single row in full, one column and value per line.
    private void printRecord(
        final List<String> columns,
        final List<String> row
    ) {
        final int width = columns.stream().mapToInt(String::length).max().orElse(0);
        for (int c = 0; c < columns.size(); c++) {
            out.printf("  %-" + width + "s  %s%n", columns.get(c), row.get(c));
        }
    }

    // Shows the rows as a table, with numbers lined up on the right and long values cut short.
    private void printTable(
        final QueryResult result
    ) {
        final List<String> columns = result.columns();
        final List<List<String>> rows = result.rows().stream()
            .map(row -> row.stream().map(ResultTable::shorten).toList())
            .toList();

        final int[] widths = new int[columns.size()];
        final boolean[] numeric = new boolean[columns.size()];
        for (int c = 0; c < columns.size(); c++) {
            widths[c] = columns.get(c).length();
            numeric[c] = true;
            for (List<String> row : rows) {
                widths[c] = Math.max(widths[c], row.get(c).length());
                numeric[c] &= row.get(c).equals(QueryResult.NULL) || NUMBER.matcher(row.get(c)).matches();
            }
        }

        out.println(line(columns, widths, numeric));
        out.println(rule(widths));
        for (List<String> row : rows) {
            out.println(line(row, widths, numeric));
        }
    }

    // Cuts a long value short.
    private static String shorten(
        final String cell
    ) {
        return (cell.length() <= MAX_WIDTH) ? cell : cell.substring(0, MAX_WIDTH - CUT.length()) + CUT;
    }

    // Writes one line of the table.
    private static String line(
        final List<String> cells,
        final int[] widths,
        final boolean[] numeric
    ) {
        final List<String> padded = new ArrayList<>(cells.size());
        for (int c = 0; c < cells.size(); c++) {
            padded.add(String.format("%" + ((numeric[c]) ? "" : "-") + widths[c] + "s", cells.get(c)));
        }
        return ("  " + String.join("  ", padded)).stripTrailing();
    }

    // Writes the line under the table's headings.
    private String rule(
        final int[] widths
    ) {
        final List<String> dashes = new ArrayList<>(widths.length);
        for (int width : widths) {
            dashes.add(ruleGlyph.repeat(width));
        }
        return "  " + String.join("  ", dashes);
    }
}
