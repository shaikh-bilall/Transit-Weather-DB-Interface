package transitWeatherProject.loader;

import static transitWeatherProject.utils.SqlIdentifiers.quote;
import static transitWeatherProject.utils.SqlIdentifiers.quoteAll;

import com.google.common.base.Preconditions;
import java.util.Collections;
import java.util.List;
import transitWeatherProject.loader.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.logic.domain.TableSchema;

final class InsertSql {

    private InsertSql() {
    }

    static String skippingExistingKeys(TableSchema table, List<String> columns)
            throws TableWithoutPrimaryKeyException {
        Preconditions.checkNotNull(table, "InsertSql.skippingExistingKeys: table must not be null");
        Preconditions.checkNotNull(columns, "InsertSql.skippingExistingKeys: columns must not be null");
        if (table.primaryKey.isEmpty()) {
            throw new TableWithoutPrimaryKeyException();
        }
        return "INSERT INTO " + quote(table.name) + " (" + quoteAll(columns) + ") VALUES ("
                + placeholders(columns.size()) + ") ON CONFLICT (" + quoteAll(table.primaryKey) + ") DO NOTHING";
    }

    private static String placeholders(int count) {
        return String.join(", ", Collections.nCopies(count, "?"));
    }
}
