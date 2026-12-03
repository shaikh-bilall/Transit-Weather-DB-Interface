package transitWeatherProject.logic.load;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.TableSchema;

import java.util.List;
import java.util.Optional;

/**
 * Turns the fields of a CSV row into the values saved for one table.
 */
final class RowConverter {

    private final List<String> keyColumns;
    private final int[] keyIndexes;

    /**
     * Starts converting rows of one file for one table.
     *
     * @param table  the table the rows go into
     * @param header the file's columns, in order
     */
    RowConverter(
        final TableSchema table,
        final List<String> header
    ) {
        checkRowConverter(table, header);

        this.keyColumns = table.primaryKey;
        this.keyIndexes = keyColumns.stream().mapToInt(header::indexOf).toArray();
    }

    /**
     * Finds the first primary-key column a row has no value for.
     *
     * @param row the row's fields
     * @return the column, or none if the primary key is complete
     */
    Optional<String> firstEmptyKeyColumn(
        final String[] row
    ) {
        Optional<String> emptyKeyColumn = Optional.empty();
        int k = 0;
        while (
            emptyKeyColumn.isEmpty() &&
            k < keyIndexes.length
        ) {
            if (row[keyIndexes[k]].isEmpty()) {
                emptyKeyColumn = Optional.of(keyColumns.get(k));
            }
            k++;
        }
        return emptyKeyColumn;
    }

    /**
     * Turns a row's fields into the values to save.
     *
     * @param row the row's fields
     * @return the values, one per field, with no value for an empty field
     */
    Object[] toParameters(
        final String[] row
    ) {
        final Object[] values = new Object[row.length];
        for (int i = 0; i < row.length; i++) {
            values[i] = nullIfEmpty(row[i]);
        }
        return values;
    }

    // Checks that the file has every primary-key column of the table.
    private static void checkRowConverter(
        final TableSchema table,
        final List<String> header
    ) {
        Preconditions.checkNotNull(
            table,
            "RowConverter: table must not be null"
        );
        Preconditions.checkNotNull(
            header,
            "RowConverter: header must not be null"
        );
        Preconditions.checkArgument(
            header.containsAll(table.primaryKey),
            "RowConverter: header must contain every primary-key column"
        );
    }

    // Treats an empty field as a missing value.
    private static String nullIfEmpty(
        final String field
    ) {
        return (field.isEmpty()) ? null : field;
    }
}
