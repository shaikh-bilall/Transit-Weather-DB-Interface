package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;

import transitWeatherProject.persistence.Catalogue;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.QueryStore;
import transitWeatherProject.persistence.RowStore;
import transitWeatherProject.persistence.SchemaStore;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * A SQLite database file.
 */
public final class SqliteDatabase implements Database {

    private final Connection connection;
    private final QueryStore queries;
    private final Catalogue catalogue;
    private final SchemaStore schema;
    private final RowStore rows;

    // Builds the database's parts over one connection.
    private SqliteDatabase(
        final Connection connection
    ) {
        this.connection = connection;
        this.queries = new SqliteQueryStore(connection);
        this.catalogue = new SqliteCatalogue(connection);
        this.schema = new SqliteSchemaStore(connection);
        this.rows = new SqliteRowStore(connection);
    }

    /**
     * Opens a SQLite database file.
     *
     * @param databaseFile the database file
     * @return the database
     */
    public static SqliteDatabase open(
        final Path databaseFile
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            databaseFile,
            "SqliteDatabase.open: databaseFile must not be null"
        );

        return new SqliteDatabase(SqliteConnections.openWithForeignKeys(databaseFile));
    }

    /**
     * @return the session's connection
     */
    @Override
    public Connection connection() {
        return connection;
    }

    /**
     * @return the database's queries
     */
    @Override
    public QueryStore queries() {
        return queries;
    }

    /**
     * @return the database's description of its tables
     */
    @Override
    public Catalogue catalogue() {
        return catalogue;
    }

    /**
     * @return the database's tables and indexes
     */
    @Override
    public SchemaStore schema() {
        return schema;
    }

    /**
     * @return the database's rows
     */
    @Override
    public RowStore rows() {
        return rows;
    }

    /**
     * Closes the session.
     */
    @Override
    public void close()
        throws SQLException
    {
        connection.close();
    }
}
