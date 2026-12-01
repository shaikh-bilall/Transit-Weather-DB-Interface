package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.persistence.Catalogue;

final class SqliteCatalogue implements Catalogue {

    private static final String USER_TABLES_QUERY =
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY rowid";

    private final Connection connection;

    SqliteCatalogue(Connection connection) {
        Preconditions.checkNotNull(connection, "SqliteCatalogue: connection must not be null");
        this.connection = connection;
    }

    @Override
    public List<TableSchema> tables() throws SQLException {
        List<TableSchema> tables = new ArrayList<>();
        try (Statement st = connection.createStatement()) {
            for (String name : listTableNames(st)) {
                tables.add(readTable(st, name));
            }
        }
        return tables;
    }

    private static List<String> listTableNames(Statement st) throws SQLException {
        List<String> names = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(USER_TABLES_QUERY)) {
            while (rs.next()) {
                names.add(rs.getString(1));
            }
        }
        return names;
    }

    private static TableSchema readTable(Statement st, String name) throws SQLException {
        return new TableSchema(name, ColumnReader.read(st, name), ForeignKeyReader.read(st, name));
    }
}
