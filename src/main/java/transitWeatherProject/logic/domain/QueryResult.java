package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;
import java.util.List;

/**
 * The first rows of a query's result, ready to show. {@code moreRows} says the
 * query had rows beyond the limit. A missing value is shown the same way in every
 * query.
 */
public record QueryResult(List<String> columns, List<List<String>> rows, boolean moreRows) {

    public static final String NULL = "NULL";

    public QueryResult {
        checkQueryResult(columns, rows);
        columns = List.copyOf(columns);
        rows = rows.stream().map(List::copyOf).toList();
    }

    private static void checkQueryResult(List<String> columns, List<List<String>> rows) {
        Preconditions.checkNotNull(columns, "QueryResult: columns must not be null");
        Preconditions.checkNotNull(rows, "QueryResult: rows must not be null");
        for (List<String> row : rows) {
            Preconditions.checkNotNull(row, "QueryResult: rows must not contain null");
            Preconditions.checkArgument(row.size() == columns.size(), "QueryResult: one cell per column");
        }
    }
}
