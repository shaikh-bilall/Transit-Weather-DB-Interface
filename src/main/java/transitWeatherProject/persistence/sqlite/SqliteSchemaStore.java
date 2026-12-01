package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import transitWeatherProject.persistence.SchemaStore;
import transitWeatherProject.utils.ClasspathResources;

final class SqliteSchemaStore implements SchemaStore {

    private static final String SCHEMA_SCRIPT = "/schema.sql";
    private static final String INDEX_SCRIPT = "/indexes.sql";

    private final Connection connection;

    SqliteSchemaStore(Connection connection) {
        Preconditions.checkNotNull(connection, "SqliteSchemaStore: connection must not be null");
        this.connection = connection;
    }

    @Override
    public void recreateTables() throws SQLException, IOException {
        runScript(SCHEMA_SCRIPT);
    }

    @Override
    public void createIndexes() throws SQLException, IOException {
        runScript(INDEX_SCRIPT);
    }

    @Override
    public void updateStatistics() throws SQLException {
        SqlStatements.execute(connection, "ANALYZE");
    }

    private void runScript(String resource) throws SQLException, IOException {
        String script = ClasspathResources.readUtf8(resource);
        Transactions.inTransaction(connection, () -> SqlStatements.executeScript(connection, script));
    }
}
