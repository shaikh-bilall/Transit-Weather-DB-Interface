package transitWeatherProject.persistence.common;

import com.google.common.base.Preconditions;

/**
 * Where a range parameter's default comes from: the smallest or largest value of one
 * column, looked up each time the query is prepared so it follows the data.
 */
public record DefaultSource(boolean maximum, String table, String column) {

    public DefaultSource {
        checkDefaultSource(table, column);
    }

    private static void checkDefaultSource(String table, String column) {
        Preconditions.checkNotNull(table, "DefaultSource: table must not be null");
        Preconditions.checkNotNull(column, "DefaultSource: column must not be null");
    }
}
