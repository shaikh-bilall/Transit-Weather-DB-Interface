package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import transitWeatherProject.persistence.Persistence;

/**
 * Rows for one table, saved and committed together. Each row keeps where it came
 * from, so a row the database refuses can be traced to its file and line.
 */
public final class InsertBatch {

    private final TableSchema table;
    private final List<String> columns;
    private final List<Object[]> rows;
    private final List<String> origins;

    private InsertBatch(TableSchema table, List<String> columns, List<Object[]> rows, List<String> origins) {
        this.table = table;
        this.columns = columns;
        this.rows = Collections.unmodifiableList(rows);
        this.origins = Collections.unmodifiableList(origins);
    }

    public static Builder builder(TableSchema table, List<String> columns) {
        return new Builder(table, columns);
    }

    public TableSchema table() {
        return table;
    }

    public List<String> columns() {
        return columns;
    }

    public List<Object[]> rows() {
        return rows;
    }

    public List<String> origins() {
        return origins;
    }

    public int size() {
        return rows.size();
    }

    public BatchOutcome save() throws SQLException {
        return Persistence.get().rows().save(this);
    }

    public static final class Builder {

        private final TableSchema table;
        private final List<String> columns;
        private List<Object[]> rows = new ArrayList<>();
        private List<String> origins = new ArrayList<>();

        private Builder(TableSchema table, List<String> columns) {
            checkBuilder(table, columns);
            this.table = table;
            this.columns = List.copyOf(columns);
        }

        public Builder add(Object[] values, String origin) {
            Preconditions.checkNotNull(values, "InsertBatch.Builder.add: values must not be null");
            Preconditions.checkNotNull(origin, "InsertBatch.Builder.add: origin must not be null");
            Preconditions.checkArgument(values.length == columns.size(),
                    "InsertBatch.Builder.add: values must have one entry per column");
            rows.add(values);
            origins.add(origin);
            return this;
        }

        public int size() {
            return rows.size();
        }

        /**
         * The builder starts empty again afterwards, ready for the next batch of the
         * same table.
         */
        public InsertBatch build() {
            InsertBatch batch = new InsertBatch(table, columns, rows, origins);
            rows = new ArrayList<>();
            origins = new ArrayList<>();
            return batch;
        }

        private static void checkBuilder(TableSchema table, List<String> columns) {
            Preconditions.checkNotNull(table, "InsertBatch.Builder: table must not be null");
            Preconditions.checkNotNull(columns, "InsertBatch.Builder: columns must not be null");
            Preconditions.checkArgument(!table.primaryKey.isEmpty(),
                    "InsertBatch.Builder: table must have a primary key");
            Preconditions.checkArgument(table.columns.containsAll(columns),
                    "InsertBatch.Builder: columns must all be in the table");
        }
    }
}
