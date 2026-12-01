package transitWeatherProject.loader;

import java.util.List;
import java.util.Optional;
import transitWeatherProject.schema.TableSchema;

final class RowConverter {

    private final List<String> keyColumns;
    private final int[] keyIndexes;

    RowConverter(TableSchema table, List<String> header) {
        this.keyColumns = table.primaryKey;
        this.keyIndexes = keyColumns.stream().mapToInt(header::indexOf).toArray();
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
