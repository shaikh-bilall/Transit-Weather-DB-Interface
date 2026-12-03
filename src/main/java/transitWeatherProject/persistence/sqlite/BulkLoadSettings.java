package transitWeatherProject.persistence.sqlite;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * The settings that speed up a bulk load, and the ones used otherwise.
 */
final class BulkLoadSettings {

    // Prevents instantiation.
    private BulkLoadSettings() {
    }

    /**
     * Switches to the settings for a bulk load.
     *
     * @param connection the session's connection
     */
    static void enable(
        final Connection connection
    )
        throws SQLException
    {
        SqlStatements.executeOutsideTransaction(
            connection,
            "PRAGMA synchronous = OFF",
            "PRAGMA cache_size = -262144",
            "PRAGMA temp_store = MEMORY"
        );
    }

    /**
     * Switches back to the settings for normal use.
     *
     * @param connection the session's connection
     */
    static void disable(
        final Connection connection
    )
        throws SQLException
    {
        SqlStatements.executeOutsideTransaction(
            connection,
            "PRAGMA synchronous = FULL",
            "PRAGMA cache_size = -2000",
            "PRAGMA temp_store = DEFAULT"
        );
    }
}
