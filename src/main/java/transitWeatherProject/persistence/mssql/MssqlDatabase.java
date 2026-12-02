package transitWeatherProject.persistence.mssql;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.Set;
import transitWeatherProject.persistence.Catalogue;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.QueryStore;
import transitWeatherProject.persistence.RowStore;
import transitWeatherProject.persistence.SchemaStore;

/**
 * A SQL Server database reached over the network with SQL Server authentication.
 * Microsoft's JDBC driver must be on the class path. The tables live in the schema
 * the signed-in user owns ({@link MssqlSchemaNames}).
 */
public final class MssqlDatabase implements Database {

    private static final int LOGIN_TIMEOUT_SECONDS = 30;

    private final Connection connection;
    private final QueryStore queries;
    private final Catalogue catalogue;
    private final SchemaStore schema;
    private final RowStore rows;

    private MssqlDatabase(Connection connection, MssqlSchemaNames names, Set<String> tables) {
        this.connection = connection;
        this.queries = new MssqlQueryStore(connection, names);
        this.catalogue = new MssqlCatalogue(connection, names, tables);
        this.schema = new MssqlSchemaStore(connection, names, tables);
        this.rows = new MssqlRowStore(connection, names, tables);
    }

    public static MssqlDatabase open(String server, String databaseName, String user, String password)
            throws SQLException, IOException {
        checkOpen(server, databaseName, user, password);
        Set<String> tables = TsqlScripts.schemaTables();
        Properties properties = new Properties();
        properties.setProperty("databaseName", databaseName);
        properties.setProperty("user", user);
        properties.setProperty("password", password);
        properties.setProperty("encrypt", "false");
        properties.setProperty("loginTimeout", String.valueOf(LOGIN_TIMEOUT_SECONDS));
        Connection connection = DriverManager.getConnection("jdbc:sqlserver://" + server, properties);
        try {
            return new MssqlDatabase(connection, MssqlSchemaNames.ofSignedInUser(connection), tables);
        } catch (SQLException | RuntimeException e) {
            connection.close();
            throw e;
        }
    }

    @Override
    public Connection connection() {
        return connection;
    }

    @Override
    public QueryStore queries() {
        return queries;
    }

    @Override
    public Catalogue catalogue() {
        return catalogue;
    }

    @Override
    public SchemaStore schema() {
        return schema;
    }

    @Override
    public RowStore rows() {
        return rows;
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }

    private static void checkOpen(String server, String databaseName, String user, String password) {
        Preconditions.checkNotNull(server, "MssqlDatabase.open: server must not be null");
        Preconditions.checkNotNull(databaseName, "MssqlDatabase.open: databaseName must not be null");
        Preconditions.checkNotNull(user, "MssqlDatabase.open: user must not be null");
        Preconditions.checkNotNull(password, "MssqlDatabase.open: password must not be null");
    }
}
