package transitWeatherProject.logic.load;

import com.google.common.base.Preconditions;
import java.util.List;
import java.util.Optional;
import transitWeatherProject.logic.domain.TableSchema;

final class RowConverter {

    private final List<String> keyColumns;
    private final int[] keyIndexes;

    RowConverter(TableSchema table, List<String> header) {
        checkRowConverter(table, header);
        this.keyColumns = table.primaryKey;
        this.keyIndexes = keyColumns.stream().mapToInt(header::indexOf).toArray();
    }

    private static void checkRowConverter(TableSchema table, List<String> header) {
        Preconditions.checkNotNull(table, "RowConverter: table must not be null");
        Preconditions.checkNotNull(header, "RowConverter: header must not be null");
        Preconditions.checkArgument(header.containsAll(table.primaryKey),
                "RowConverter: header must contain every primary-key column");
    }

    Optional<String> firstEmptyKeyColumn(String[] row) {
        for (int k = 0; k < keyIndexes.length; k++) {
            if (row[keyIndexes[k]].isEmpty()) {
                return Optional.of(keyColumns.get(k));
            }
        }
        return Optional.empty();
    }

    Object[] toParameters(String[] row) {
        Object[] values = new Object[row.length];
        for (int i = 0; i < row.length; i++) {
            values[i] = nullIfEmpty(row[i]);
        }
        return values;
    }

    private static String nullIfEmpty(String field) {
        return field.isEmpty() ? null : field;
    }
}
