package transitWeatherProject.persistence.mssql;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;
import transitWeatherProject.persistence.SchemaStore;

final class MssqlSchemaStore implements SchemaStore {

    private final Connection connection;
    private final MssqlSchemaNames names;
    private final Set<String> tables;

    MssqlSchemaStore(Connection connection, MssqlSchemaNames names, Set<String> tables) {
        Preconditions.checkNotNull(connection, "MssqlSchemaStore: connection must not be null");
        Preconditions.checkNotNull(names, "MssqlSchemaStore: names must not be null");
        Preconditions.checkNotNull(tables, "MssqlSchemaStore: tables must not be null");
        this.connection = connection;
        this.names = names;
        this.tables = Set.copyOf(tables);
    }

    @Override
    public void recreateTables() throws SQLException, IOException {
        TsqlScripts.run(connection, names, TsqlScripts.SCHEMA);
    }

    @Override
    public void createIndexes() throws SQLException, IOException {
        TsqlScripts.run(connection, names, TsqlScripts.INDEXES);
    }

    @Override
    public void updateStatistics() throws SQLException {
        try (Statement st = connection.createStatement()) {
            for (String table : tables) {
                st.execute("UPDATE STATISTICS " + names.table(table));
            }
        }
    }
}
