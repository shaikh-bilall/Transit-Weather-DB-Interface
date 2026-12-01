package transitWeatherProject.loader;

import static transitWeatherProject.utils.SqlIdentifiers.quote;
import static transitWeatherProject.utils.SqlIdentifiers.quoteAll;

import java.util.Collections;
import java.util.List;
import transitWeatherProject.exceptions.LoadException;
import transitWeatherProject.schema.TableSchema;

final class InsertSql {

    private InsertSql() {
    }

    static String skippingExistingKeys(TableSchema table, List<String> columns) {
        requirePrimaryKey(table);
        return "INSERT INTO " + quote(table.name) + " (" + quoteAll(columns) + ") VALUES ("
                + placeholders(columns.size()) + ") ON CONFLICT (" + quoteAll(table.primaryKey) + ") DO NOTHING";
    }

    private static void requirePrimaryKey(TableSchema table) {
        if (table.primaryKey.isEmpty()) {
            throw new LoadException("Table " + table.name + " has no primary key to match duplicates on.");
        }
    }

    private static String placeholders(int count) {
        return String.join(", ", Collections.nCopies(count, "?"));
    }
}
