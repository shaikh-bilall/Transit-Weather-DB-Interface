package transitWeatherProject.persistence;

import java.sql.SQLException;
import transitWeatherProject.logic.domain.BatchOutcome;
import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.InsertBatch;
import transitWeatherProject.logic.domain.RemovedRows;
import transitWeatherProject.logic.domain.TableSchema;

/**
 * Writing loaded rows and removing rows that break a foreign key.
 *
 * <p>A batch is saved and committed on its own. A row whose primary key already
 * exists is skipped and the existing row kept; a row the database rejects for any
 * other reason is reported, not loaded, and doesn't stop the rest of the batch.
 *
 * <p>The foreign-key cleanup runs in one transaction in which foreign keys aren't
 * checked until it commits, so removing a parent's orphaned rows can orphan its
 * children, which are removed later in the same transaction.
 */
public interface RowStore {

    void startBulkLoad() throws SQLException;

    void finishBulkLoad() throws SQLException;

    BatchOutcome save(InsertBatch batch) throws SQLException;

    void beginForeignKeyCleanup() throws SQLException;

    boolean hasForeignKeyViolations(TableSchema table) throws SQLException;

    RemovedRows removeOrphans(TableSchema child, ForeignKey foreignKey, TableSchema parent) throws SQLException;

    void commitForeignKeyCleanup() throws SQLException;

    void rollbackForeignKeyCleanup() throws SQLException;
}
