package transitWeatherProject.persistence.mssql;

import com.google.common.base.Preconditions;

import transitWeatherProject.persistence.SchemaStore;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;

/**
 * The {@link SchemaStore} of a SQL Server database.
 */
final class MssqlSchemaStore implements SchemaStore {

    private final Connection connection;
    private final MssqlSchemaNames names;
    private final Set<String> tables;

    /**
     * Starts a schema store over one connection.
     *
     * @param connection the session's connection
     * @param names      the schema that holds the application's tables
     * @param tables     the names of the application's tables
     */
    MssqlSchemaStore(
        final Connection connection,
        final MssqlSchemaNames names,
        final Set<String> tables
    ) {
        checkMssqlSchemaStore(
            connection,
            names,
            tables
        );

        this.connection = connection;
        this.names = names;
        this.tables = Set.copyOf(tables);
    }

    /**
     * Drops every table and creates them again, empty.
     */
    @Override
    public void recreateTables()
        throws SQLException,
        IOException
    {
        TsqlScripts.run(connection, names, TsqlScripts.SCHEMA);
    }

    /**
     * Creates the indexes.
     */
    @Override
    public void createIndexes()
        throws SQLException,
        IOException
    {
        TsqlScripts.run(connection, names, TsqlScripts.INDEXES);
    }

    /**
     * Updates the statistics the database plans queries with.
     */
    @Override
    public void updateStatistics()
        throws SQLException
    {
        try (Statement st = connection.createStatement()) {
            for (String table : tables) {
                st.execute("UPDATE STATISTICS " + names.table(table));
            }
        }
    }

    // Checks that the connection, schema and tables are given.
    private static void checkMssqlSchemaStore(
        final Connection connection,
        final MssqlSchemaNames names,
        final Set<String> tables
    ) {
        Preconditions.checkNotNull(
            connection,
            "MssqlSchemaStore: connection must not be null"
        );
        Preconditions.checkNotNull(
            names,
            "MssqlSchemaStore: names must not be null"
        );
        Preconditions.checkNotNull(
            tables,
            "MssqlSchemaStore: tables must not be null"
        );
    }
}
