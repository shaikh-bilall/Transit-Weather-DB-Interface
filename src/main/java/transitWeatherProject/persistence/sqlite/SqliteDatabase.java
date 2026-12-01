package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import transitWeatherProject.persistence.Catalogue;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.QueryStore;
import transitWeatherProject.persistence.RowStore;
import transitWeatherProject.persistence.SchemaStore;

public final class SqliteDatabase implements Database {

    private final Connection connection;
    private final QueryStore queries;
    private final Catalogue catalogue;
    private final SchemaStore schema;
    private final RowStore rows;

    private SqliteDatabase(Connection connection) {
        this.connection = connection;
        this.queries = new SqliteQueryStore(connection);
        this.catalogue = new SqliteCatalogue(connection);
        this.schema = new SqliteSchemaStore(connection);
        this.rows = new SqliteRowStore(connection);
    }

    public static SqliteDatabase open(Path databaseFile) throws SQLException {
        Preconditions.checkNotNull(databaseFile, "SqliteDatabase.open: databaseFile must not be null");
        return new SqliteDatabase(SqliteConnections.openWithForeignKeys(databaseFile));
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
}
