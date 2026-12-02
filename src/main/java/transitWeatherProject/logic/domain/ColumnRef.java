package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

/**
 * A column of one of the application's tables, written Table.Column in a query spec.
 */
public record ColumnRef(String table, String column) {

    public ColumnRef {
        Preconditions.checkNotNull(table, "ColumnRef: table must not be null");
        Preconditions.checkNotNull(column, "ColumnRef: column must not be null");
    }

    @Override
    public String toString() {
        return table + "." + column;
    }
}
