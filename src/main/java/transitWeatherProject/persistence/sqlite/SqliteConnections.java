package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Opens connections to SQLite database files.
 */
final class SqliteConnections {

    // Prevents instantiation.
    private SqliteConnections() {
    }

    /**
     * Opens a database file with its foreign keys enforced.
     *
     * @param databaseFile the database file
     * @return the connection
     */
    public static Connection openWithForeignKeys(
        final Path databaseFile
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            databaseFile,
            "SqliteConnections.openWithForeignKeys: databaseFile must not be null"
        );

        final String url = "jdbc:sqlite:" + databaseFile.toAbsolutePath();
        final Connection connection = DriverManager.getConnection(url);
        SqlStatements.execute(connection, "PRAGMA foreign_keys = ON");
        return connection;
    }
}
