package transitWeatherProject.database;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import transitWeatherProject.schema.SchemaReader;
import transitWeatherProject.schema.exceptions.ForeignKeyCycleException;
import transitWeatherProject.schema.exceptions.ForeignKeyToMissingTableException;

public final class SchemaManager {

    private static final String SCHEMA_SCRIPT = "/schema.sql";
    private static final String INDEX_SCRIPT = "/indexes.sql";

    private SchemaManager() {
    }

    /** Deletes all data. */
    public static void recreateTables(Connection connection) throws SQLException, IOException {
        SqlScriptRunner.runResource(connection, SCHEMA_SCRIPT);
    }

    /**
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     */
    public static boolean hasTables(Connection connection)
            throws SQLException, ForeignKeyToMissingTableException, ForeignKeyCycleException {
        Preconditions.checkNotNull(connection, "SchemaManager.hasTables: connection must not be null");
        return !SchemaReader.readParentsFirst(connection).isEmpty();
    }

    public static void createIndexes(Connection connection) throws SQLException, IOException {
        SqlScriptRunner.runResource(connection, INDEX_SCRIPT);
    }
}
