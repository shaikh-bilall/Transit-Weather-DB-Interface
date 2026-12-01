package transitWeatherProject.loader;

import com.google.common.base.Preconditions;
import transitWeatherProject.logic.domain.BatchOutcome;
import transitWeatherProject.logic.domain.RejectedRow;

/**
 * Counts for one table during a load: rows read, inserted, skipped and rejected,
 * plus rows the post-load integrity check removed.
 */
public final class TableStats {

    public final String table;
    public long filesRead;
    public long rowsRead;
    public long inserted;
    /** Rows whose primary key was already in the database (or earlier in the files); not written. */
    public long skippedExisting;
    private final ReasonTally rejected = new ReasonTally();
    private final ReasonTally removed = new ReasonTally();

    public TableStats(String table) {
        Preconditions.checkNotNull(table, "TableStats: table must not be null");
        this.table = table;
    }

    public ReasonTally rejected() {
        return rejected;
    }

    public ReasonTally removed() {
        return removed;
    }

    void record(BatchOutcome outcome) {
        inserted += outcome.inserted();
        skippedExisting += outcome.alreadyPresent();
        for (RejectedRow row : outcome.rejected()) {
            rejected.add(row.reason(), row.origin());
        }
    }
}
