package transitWeatherProject.database;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import transitWeatherProject.schema.SchemaReader;

public final class SchemaManager {

    private static final String SCHEMA_SCRIPT = "/schema.sql";
    private static final String INDEX_SCRIPT = "/indexes.sql";

    private SchemaManager() {
    }

    /** Deletes all data. */
    public static void recreateTables(Connection connection) throws SQLException, IOException {
        SqlScriptRunner.runResource(connection, SCHEMA_SCRIPT);
    }

    public static boolean hasTables(Connection connection) throws SQLException {
        return !SchemaReader.readParentsFirst(connection).isEmpty();
    }

    public static void createIndexes(Connection connection) throws SQLException, IOException {
        SqlScriptRunner.runResource(connection, INDEX_SCRIPT);
    }
}
