package transitWeatherProject.persistence;

import java.io.IOException;
import java.sql.SQLException;

/**
 * The database's tables, indexes and statistics.
 */
public interface SchemaStore {

    /**
     * Drops every table and creates them again, empty.
     */
    void recreateTables()
        throws SQLException,
        IOException;

    /**
     * Creates the indexes.
     */
    void createIndexes()
        throws SQLException,
        IOException;

    /**
     * Updates the statistics the database plans queries with.
     */
    void updateStatistics()
        throws SQLException;
}
