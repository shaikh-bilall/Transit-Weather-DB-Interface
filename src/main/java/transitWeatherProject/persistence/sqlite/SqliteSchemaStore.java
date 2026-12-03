package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;

import transitWeatherProject.persistence.SchemaStore;
import transitWeatherProject.utils.ClasspathResources;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * The {@link SchemaStore} of a SQLite database.
 */
final class SqliteSchemaStore implements SchemaStore {

    private static final String SCHEMA_SCRIPT = "/schema.sql";
    private static final String INDEX_SCRIPT = "/indexes.sql";

    private final Connection connection;

    /**
     * Starts a schema store over one connection.
     *
     * @param connection the session's connection
     */
    SqliteSchemaStore(
        final Connection connection
    ) {
        checkSqliteSchemaStore(connection);

        this.connection = connection;
    }

    /**
     * Drops every table and creates them again, empty.
     */
    @Override
    public void recreateTables()
        throws SQLException,
        IOException
    {
        runScript(SCHEMA_SCRIPT);
    }

    /**
     * Creates the indexes.
     */
    @Override
    public void createIndexes()
        throws SQLException,
        IOException
    {
        runScript(INDEX_SCRIPT);
    }

    /**
     * Updates the statistics the database plans queries with.
     */
    @Override
    public void updateStatistics()
        throws SQLException
    {
        SqlStatements.execute(connection, "ANALYZE");
    }

    // Checks that the connection is given.
    private static void checkSqliteSchemaStore(
        final Connection connection
    ) {
        Preconditions.checkNotNull(
            connection,
            "SqliteSchemaStore: connection must not be null"
        );
    }

    // Runs a script in one transaction.
    private void runScript(
        final String resource
    )
        throws SQLException,
        IOException
    {
        final String script = ClasspathResources.readUtf8(resource);
        Transactions.inTransaction(
            connection,
            () -> SqlStatements.executeScript(connection, script)
        );
    }
}
