package transitWeatherProject.persistence.mssql;

import com.google.common.base.Preconditions;

import transitWeatherProject.persistence.Catalogue;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.QueryStore;
import transitWeatherProject.persistence.RowStore;
import transitWeatherProject.persistence.SchemaStore;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.Set;

/**
 * A SQL Server database.
 */
public final class MssqlDatabase implements Database {

    private static final int LOGIN_TIMEOUT_SECONDS = 30;

    private final Connection connection;
    private final QueryStore queries;
    private final Catalogue catalogue;
    private final SchemaStore schema;
    private final RowStore rows;

    // Builds the database's parts over one connection.
    private MssqlDatabase(
        final Connection connection,
        final MssqlSchemaNames names,
        final Set<String> tables
    ) {
        this.connection = connection;
        this.queries = new MssqlQueryStore(connection, names);
        this.catalogue = new MssqlCatalogue(connection, names, tables);
        this.schema = new MssqlSchemaStore(connection, names, tables);
        this.rows = new MssqlRowStore(connection, names, tables);
    }

    /**
     * Signs in to a SQL Server database.
     *
     * @param server       the server's host name
     * @param databaseName the database's name
     * @param user         the user who signs in
     * @param password     the user's password
     * @return the database
     */
    public static MssqlDatabase open(
        final String server,
        final String databaseName,
        final String user,
        final String password
    )
        throws SQLException,
        IOException
    {
        checkOpen(
            server,
            databaseName,
            user,
            password
        );

        final Set<String> tables = TsqlScripts.schemaTables();
        final Properties properties = new Properties();
        properties.setProperty("databaseName", databaseName);
        properties.setProperty("user", user);
        properties.setProperty("password", password);
        properties.setProperty("encrypt", "false");
        properties.setProperty("loginTimeout", String.valueOf(LOGIN_TIMEOUT_SECONDS));

        final Connection connection = DriverManager.getConnection("jdbc:sqlserver://" + server, properties);
        final MssqlDatabase database;
        try {
            database = new MssqlDatabase(connection, MssqlSchemaNames.ofSignedInUser(connection), tables);
        } catch (
            SQLException |
            RuntimeException e
        ) {
            connection.close();
            throw e;
        }
        return database;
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

    // Checks that every sign-in setting is given.
    private static void checkOpen(
        final String server,
        final String databaseName,
        final String user,
        final String password
    ) {
        Preconditions.checkNotNull(
            server,
            "MssqlDatabase.open: server must not be null"
        );
        Preconditions.checkNotNull(
            databaseName,
            "MssqlDatabase.open: databaseName must not be null"
        );
        Preconditions.checkNotNull(
            user,
            "MssqlDatabase.open: user must not be null"
        );
        Preconditions.checkNotNull(
            password,
            "MssqlDatabase.open: password must not be null"
        );
    }
}
