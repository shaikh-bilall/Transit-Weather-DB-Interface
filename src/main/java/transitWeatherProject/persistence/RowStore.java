package transitWeatherProject.persistence;

import transitWeatherProject.logic.domain.BatchOutcome;
import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.InsertBatch;
import transitWeatherProject.logic.domain.RemovedRows;
import transitWeatherProject.logic.domain.TableSchema;

import java.sql.SQLException;

/**
 * Writing loaded rows and removing rows that break a foreign key.
 */
public interface RowStore {

    /**
     * Prepares the database for a bulk load.
     */
    void startBulkLoad()
        throws SQLException;

    /**
     * Returns the database to normal use after a bulk load.
     */
    void finishBulkLoad()
        throws SQLException;

    /**
     * Saves one batch of rows.
     *
     * @param batch the rows
     * @return what happened to them
     */
    BatchOutcome save(
        final InsertBatch batch
    )
        throws SQLException;

    /**
     * Starts removing the rows that break a foreign key.
     */
    void beginForeignKeyCleanup()
        throws SQLException;

    /**
     * Tells whether a table has rows that break a foreign key.
     *
     * @param table the table
     * @return {@code true} if it has such rows
     */
    boolean hasForeignKeyViolations(
        final TableSchema table
    )
        throws SQLException;

    /**
     * Removes the rows of a table that break one of its foreign keys.
     *
     * @param child      the table whose rows are removed
     * @param foreignKey the foreign key they break
     * @param parent     the table the foreign key references
     * @return how many rows were removed, with a few of their keys
     */
    RemovedRows removeOrphans(
        final TableSchema child,
        final ForeignKey foreignKey,
        final TableSchema parent
    )
        throws SQLException;

    /**
     * Keeps every removal since the cleanup started.
     */
    void commitForeignKeyCleanup()
        throws SQLException;

    /**
     * Undoes every removal since the cleanup started.
     */
    void rollbackForeignKeyCleanup()
        throws SQLException;
}
