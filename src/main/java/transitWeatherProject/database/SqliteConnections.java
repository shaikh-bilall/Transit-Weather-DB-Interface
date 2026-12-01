package transitWeatherProject.database;

import com.google.common.base.Preconditions;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import transitWeatherProject.utils.SqlStatements;

public final class SqliteConnections {

    private SqliteConnections() {
    }

    public static Connection openWithForeignKeys(Path databaseFile) throws SQLException {
        Preconditions.checkNotNull(databaseFile, "SqliteConnections.openWithForeignKeys: databaseFile must not be null");
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.toAbsolutePath());
        SqlStatements.execute(connection, "PRAGMA foreign_keys = ON");
        return connection;
    }
}
