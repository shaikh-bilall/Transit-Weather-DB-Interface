package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

/**
 * Counts for one table during a load: rows read, inserted, skipped, rejected and removed.
 */
public final class TableStats {

    /**
     * The table's name.
     */
    public final String table;
    /**
     * The number of files read.
     */
    public long filesRead;
    /**
     * The number of rows read.
     */
    public long rowsRead;
    /**
     * The number of rows written.
     */
    public long inserted;
    /**
     * The number of rows that were already present and were not written.
     */
    public long skippedExisting;
    private final ReasonTally rejected = new ReasonTally();
    private final ReasonTally removed = new ReasonTally();

    /**
     * Starts the counts for one table at zero.
     *
     * @param table the table's name
     */
    public TableStats(
        final String table
    ) {
        checkTableStats(table);

        this.table = table;
    }

    /**
     * @return the rows the database refused, by reason
     */
    public ReasonTally rejected() {
        return rejected;
    }

    /**
     * @return the rows removed after the load, by reason
     */
    public ReasonTally removed() {
        return removed;
    }

    /**
     * Adds the outcome of one saved batch to the counts.
     *
     * @param outcome the batch's outcome
     */
    public void record(
        final BatchOutcome outcome
    ) {
        inserted += outcome.inserted();
        skippedExisting += outcome.alreadyPresent();
        for (RejectedRow row : outcome.rejected()) {
            rejected.add(row.reason(), row.origin());
        }
    }

    // Checks that the table's name is given.
    private static void checkTableStats(
        final String table
    ) {
        Preconditions.checkNotNull(
            table,
            "TableStats: table must not be null"
        );
    }
}
