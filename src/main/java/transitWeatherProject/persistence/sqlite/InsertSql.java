package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.TableSchema;

import java.util.Collections;
import java.util.List;

import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.quote;
import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.quoteAll;

/**
 * The statement that inserts one loaded row.
 */
final class InsertSql {

    // Prevents instantiation.
    private InsertSql() {
    }

    /**
     * Returns the statement that inserts one row and skips it if its primary key already exists.
     *
     * @param table   the table the row goes into
     * @param columns the columns the row has a value for
     * @return the statement
     */
    static String skippingExistingKeys(
        final TableSchema table,
        final List<String> columns
    ) {
        Preconditions.checkNotNull(
            table,
            "InsertSql.skippingExistingKeys: table must not be null"
        );
        Preconditions.checkNotNull(
            columns,
            "InsertSql.skippingExistingKeys: columns must not be null"
        );
        Preconditions.checkArgument(
            !table.primaryKey.isEmpty(),
            "InsertSql.skippingExistingKeys: table must have a primary key"
        );

        return "INSERT INTO " + quote(table.name) + " (" + quoteAll(columns) + ") VALUES ("
            + placeholders(columns.size()) + ") ON CONFLICT (" + quoteAll(table.primaryKey) + ") DO NOTHING";
    }

    // Returns the given number of placeholders, separated by commas.
    private static String placeholders(
        final int count
    ) {
        return String.join(", ", Collections.nCopies(count, "?"));
    }
}
