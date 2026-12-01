package transitWeatherProject.schema;

import com.google.common.base.Preconditions;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.schema.exceptions.ForeignKeyCycleException;
import transitWeatherProject.schema.exceptions.ForeignKeyToMissingTableException;

/**
 * Reads every user table from SQLite's catalog.
 */
public final class SchemaReader {

    private static final String USER_TABLES_QUERY =
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY rowid";

    private SchemaReader() {
    }

    /**
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     */
    public static List<TableSchema> readParentsFirst(Connection connection)
            throws SQLException, ForeignKeyToMissingTableException, ForeignKeyCycleException {
        Preconditions.checkNotNull(connection, "SchemaReader.readParentsFirst: connection must not be null");
        Map<String, TableSchema> tables = new LinkedHashMap<>();
        try (Statement st = connection.createStatement()) {
            for (String name : listTableNames(st)) {
                tables.put(name, readTable(st, name));
            }
        }
        return DependencyOrder.parentsFirst(tables);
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
