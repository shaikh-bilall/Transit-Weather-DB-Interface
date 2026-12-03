package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import transitWeatherProject.persistence.Persistence;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Rows for one table that are saved together, each with where it came from.
 */
public final class InsertBatch {

    private final TableSchema table;
    private final List<String> columns;
    private final List<Object[]> rows;
    private final List<String> origins;

    // Holds the rows of one built batch.
    private InsertBatch(
        final TableSchema table,
        final List<String> columns,
        final List<Object[]> rows,
        final List<String> origins
    ) {
        this.table = table;
        this.columns = columns;
        this.rows = Collections.unmodifiableList(rows);
        this.origins = Collections.unmodifiableList(origins);
    }

    /**
     * Starts building batches for one table.
     *
     * @param table   the table the rows go into
     * @param columns the columns each row has a value for
     * @return an empty {@link Builder}
     */
    public static Builder builder(
        final TableSchema table,
        final List<String> columns
    ) {
        return new Builder(table, columns);
    }

    /**
     * @return the table the rows go into
     */
    public TableSchema table() {
        return table;
    }

    /**
     * @return the columns each row has a value for
     */
    public List<String> columns() {
        return columns;
    }

    /**
     * @return the rows, in the order they were added
     */
    public List<Object[]> rows() {
        return rows;
    }

    /**
     * @return where each row came from, in the same order as the rows
     */
    public List<String> origins() {
        return origins;
    }

    /**
     * @return the number of rows
     */
    public int size() {
        return rows.size();
    }

    /**
     * Saves this batch to the database.
     *
     * @return what happened to its rows
     */
    public BatchOutcome save()
        throws SQLException
    {
        return Persistence.get().rows().save(this);
    }

    /**
     * Collects rows for one table and builds them into batches.
     */
    public static final class Builder {

        private final TableSchema table;
        private final List<String> columns;
        private List<Object[]> rows = new ArrayList<>();
        private List<String> origins = new ArrayList<>();

        // Starts an empty builder for one table.
        private Builder(
            final TableSchema table,
            final List<String> columns
        ) {
            checkBuilder(table, columns);

            this.table = table;
            this.columns = List.copyOf(columns);
        }

        /**
         * Adds one row.
         *
         * @param values the row's values, one per column
         * @param origin where the row came from
         * @return this builder
         */
        public Builder add(
            final Object[] values,
            final String origin
        ) {
            Preconditions.checkNotNull(
                values,
                "InsertBatch.Builder.add: values must not be null"
            );
            Preconditions.checkNotNull(
                origin,
                "InsertBatch.Builder.add: origin must not be null"
            );
            Preconditions.checkArgument(
                values.length == columns.size(),
                "InsertBatch.Builder.add: values must have one entry per column"
            );

            rows.add(values);
            origins.add(origin);
            return this;
        }

        /**
         * @return the number of rows added since the last build
         */
        public int size() {
            return rows.size();
        }

        /**
         * Builds a batch from the rows added since the last build.
         *
         * @return the batch
         */
        public InsertBatch build() {
            final InsertBatch batch = new InsertBatch(table, columns, rows, origins);
            rows = new ArrayList<>();
            origins = new ArrayList<>();
            return batch;
        }

        // Checks that the table has a primary key and contains every column.
        private static void checkBuilder(
            final TableSchema table,
            final List<String> columns
        ) {
            Preconditions.checkNotNull(
                table,
                "InsertBatch.Builder: table must not be null"
            );
            Preconditions.checkNotNull(
                columns,
                "InsertBatch.Builder: columns must not be null"
            );
            Preconditions.checkArgument(
                !table.primaryKey.isEmpty(),
                "InsertBatch.Builder: table must have a primary key"
            );
            Preconditions.checkArgument(
                table.columns.containsAll(columns),
                "InsertBatch.Builder: columns must all be in the table"
            );
        }
    }
}
