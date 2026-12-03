package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.util.List;

/**
 * The first rows of a query's result, ready to show.
 * This class stores an immutable copy of the data and does not allow any modifications.
 *
 * @param columns  the names of the result's columns
 * @param rows     the rows, one cell per column
 * @param moreRows {@code true} if the result has more rows than these
 */
public record QueryResult(
    List<String> columns,
    List<List<String>> rows,
    boolean moreRows
) {

    /**
     * How a missing value is shown.
     */
    public static final String NULL = "NULL";

    /**
     * Stores the first rows of a result.
     *
     * @param columns  the names of the result's columns
     * @param rows     the rows, one cell per column
     * @param moreRows {@code true} if the result has more rows than these
     */
    public QueryResult {
        checkQueryResult(columns, rows);

        columns = List.copyOf(columns);
        rows = rows.stream().map(List::copyOf).toList();
    }

    // Checks that every row has one cell per column.
    private static void checkQueryResult(
        final List<String> columns,
        final List<List<String>> rows
    ) {
        Preconditions.checkNotNull(
            columns,
            "QueryResult: columns must not be null"
        );
        Preconditions.checkNotNull(
            rows,
            "QueryResult: rows must not be null"
        );

        for (List<String> row : rows) {
            Preconditions.checkNotNull(
                row,
                "QueryResult: rows must not contain null"
            );
            Preconditions.checkArgument(
                row.size() == columns.size(),
                "QueryResult: one cell per column"
            );
        }
    }
}
