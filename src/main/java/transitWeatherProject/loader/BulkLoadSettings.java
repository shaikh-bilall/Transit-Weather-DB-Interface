package transitWeatherProject.loader;

import java.sql.Connection;
import java.sql.SQLException;
import transitWeatherProject.utils.SqlStatements;

final class BulkLoadSettings {

    private BulkLoadSettings() {
    }

    static void enable(Connection connection) throws SQLException {
        SqlStatements.executeOutsideTransaction(connection,
                "PRAGMA synchronous = OFF",
                "PRAGMA cache_size = -262144",
                "PRAGMA temp_store = MEMORY");
    }

    static void disable(Connection connection) throws SQLException {
        SqlStatements.executeOutsideTransaction(connection,
                "PRAGMA synchronous = FULL",
                "PRAGMA cache_size = -2000",
                "PRAGMA temp_store = DEFAULT");
    }
}
