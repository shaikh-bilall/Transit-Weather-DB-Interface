package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

/**
 * A column of one of the application's tables.
 *
 * @param table  the name of the table
 * @param column the name of the column
 */
public record ColumnRef(
    String table,
    String column
) {

    /**
     * Stores a reference to one column.
     *
     * @param table  the name of the table
     * @param column the name of the column
     */
    public ColumnRef {
        checkColumnRef(table, column);
    }

    /**
     * @return the column as {@code Table.Column}
     */
    @Override
    public String toString() {
        return table + "." + column;
    }

    // Checks that the table and column are given.
    private static void checkColumnRef(
        final String table,
        final String column
    ) {
        Preconditions.checkNotNull(
            table,
            "ColumnRef: table must not be null"
        );
        Preconditions.checkNotNull(
            column,
            "ColumnRef: column must not be null"
        );
    }
}
