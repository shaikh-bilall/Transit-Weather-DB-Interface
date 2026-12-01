package transitWeatherProject.ui;

import com.google.common.base.Preconditions;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import transitWeatherProject.logic.domain.QueryResult;

/**
 * Shows a result as a table with a heading per column. Numbers line up on the right.
 * Long values are cut short so the table stays readable; a result with a single row
 * is shown as a list of column and value instead, in full, so every value can be
 * read.
 */
final class ResultTable {

    private static final int MAX_WIDTH = 40;
    private static final String CUT = "...";
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?([eE][-+]?\\d+)?");

    private final PrintStream out;

    ResultTable(PrintStream out) {
        Preconditions.checkNotNull(out, "ResultTable: out must not be null");
        this.out = out;
    }

    void print(QueryResult result) {
        Preconditions.checkNotNull(result, "ResultTable.print: result must not be null");
        if (result.rows().isEmpty()) {
            out.println("No rows match.");
        } else if (result.rows().size() == 1 && !result.moreRows()) {
            printRecord(result.columns(), result.rows().getFirst());
        } else {
            printTable(result);
        }
        if (result.moreRows()) {
            out.printf("Showing the first %d rows; more rows match. Change the parameters to narrow the result.%n",
                    result.rows().size());
        } else {
            out.printf("%d row%s.%n", result.rows().size(), result.rows().size() == 1 ? "" : "s");
        }
    }

    private void printRecord(List<String> columns, List<String> row) {
        int width = columns.stream().mapToInt(String::length).max().orElse(0);
        for (int c = 0; c < columns.size(); c++) {
            out.printf("  %-" + width + "s  %s%n", columns.get(c), row.get(c));
        }
    }

    private void printTable(QueryResult result) {
        List<String> columns = result.columns();
        List<List<String>> rows = result.rows().stream().map(r -> r.stream().map(ResultTable::shorten).toList())
                .toList();
        int[] widths = new int[columns.size()];
        boolean[] numeric = new boolean[columns.size()];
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

    private static String shorten(String cell) {
        return cell.length() <= MAX_WIDTH ? cell : cell.substring(0, MAX_WIDTH - CUT.length()) + CUT;
    }

    private static String line(List<String> cells, int[] widths, boolean[] numeric) {
        List<String> padded = new ArrayList<>(cells.size());
        for (int c = 0; c < cells.size(); c++) {
            padded.add(String.format("%" + (numeric[c] ? "" : "-") + widths[c] + "s", cells.get(c)));
        }
        return ("  " + String.join("  ", padded)).stripTrailing();
    }

    private static String rule(int[] widths) {
        List<String> dashes = new ArrayList<>(widths.length);
        for (int width : widths) {
            dashes.add("-".repeat(width));
        }
        return "  " + String.join("  ", dashes);
    }
}
