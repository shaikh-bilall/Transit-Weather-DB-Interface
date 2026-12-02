package transitWeatherProject.persistence.mssql;

import com.google.common.base.Preconditions;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.TableColumns;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.persistence.Catalogue;

/**
 * Reads the application's tables from the database's own catalogue views, in the
 * application's schema ({@link MssqlSchemaNames}). A column must be supplied when it's part of the
 * primary key, or can't be null and has no default.
 */
final class MssqlCatalogue implements Catalogue {

    private static final String EXISTING_TABLES = """
            SELECT TABLE_NAME
            FROM INFORMATION_SCHEMA.TABLES
            WHERE TABLE_TYPE = 'BASE TABLE' AND TABLE_SCHEMA = ?""";

    private static final String COLUMNS = """
            SELECT COLUMN_NAME, IS_NULLABLE, COLUMN_DEFAULT
            FROM INFORMATION_SCHEMA.COLUMNS
            WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ?
            ORDER BY ORDINAL_POSITION""";

    private static final String PRIMARY_KEY = """
            SELECT kcu.COLUMN_NAME
            FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS tc
            JOIN INFORMATION_SCHEMA.KEY_COLUMN_USAGE kcu
                ON tc.CONSTRAINT_NAME = kcu.CONSTRAINT_NAME
                AND tc.TABLE_SCHEMA = kcu.TABLE_SCHEMA
            WHERE tc.CONSTRAINT_TYPE = 'PRIMARY KEY'
              AND tc.TABLE_SCHEMA = ?
              AND tc.TABLE_NAME = ?
            ORDER BY kcu.ORDINAL_POSITION""";

    private static final String FOREIGN_KEYS = """
            SELECT fk.name, OBJECT_NAME(fk.referenced_object_id), child.name, parent.name
            FROM sys.foreign_keys fk
            JOIN sys.foreign_key_columns fkc
                ON fkc.constraint_object_id = fk.object_id
            JOIN sys.columns child
                ON child.object_id = fkc.parent_object_id AND child.column_id = fkc.parent_column_id
            JOIN sys.columns parent
                ON parent.object_id = fkc.referenced_object_id AND parent.column_id = fkc.referenced_column_id
            WHERE fk.parent_object_id = OBJECT_ID(QUOTENAME(?) + '.' + QUOTENAME(?))
            ORDER BY fk.name, fkc.constraint_column_id""";

    private final Connection connection;
    private final MssqlSchemaNames schemaNames;
    private final Set<String> applicationTables;

    MssqlCatalogue(Connection connection, MssqlSchemaNames schemaNames, Set<String> applicationTables) {
        Preconditions.checkNotNull(connection, "MssqlCatalogue: connection must not be null");
        Preconditions.checkNotNull(schemaNames, "MssqlCatalogue: schemaNames must not be null");
        Preconditions.checkNotNull(applicationTables, "MssqlCatalogue: applicationTables must not be null");
        this.connection = connection;
        this.schemaNames = schemaNames;
        this.applicationTables = Set.copyOf(applicationTables);
    }

    @Override
    public List<TableSchema> tables() throws SQLException {
        List<TableSchema> tables = new ArrayList<>();
        for (String name : existingTables()) {
            tables.add(new TableSchema(name, columns(name), foreignKeys(name)));
        }
        return tables;
    }

    private List<String> existingTables() throws SQLException {
        List<String> names = new ArrayList<>();
        try (PreparedStatement st = connection.prepareStatement(EXISTING_TABLES)) {
            st.setString(1, schemaNames.schema());
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    if (applicationTables.contains(rs.getString(1))) {
                        names.add(rs.getString(1));
                    }
                }
            }
        }
        return names;
    }

    private TableColumns columns(String table) throws SQLException {
        List<String> primaryKey = primaryKey(table);
        List<String> names = new ArrayList<>();
        Set<String> required = new LinkedHashSet<>();
        try (PreparedStatement st = connection.prepareStatement(COLUMNS)) {
            st.setString(1, schemaNames.schema());
            st.setString(2, table);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    String name = rs.getString(1);
                    names.add(name);
                    boolean notNull = rs.getString(2).equals("NO");
                    boolean hasDefault = rs.getString(3) != null;
                    if ((notNull && !hasDefault) || primaryKey.contains(name)) {
                        required.add(name);
                    }
                }
            }
        }
        return new TableColumns(names, required, primaryKey);
    }

    private List<String> primaryKey(String table) throws SQLException {
        List<String> columns = new ArrayList<>();
        try (PreparedStatement st = connection.prepareStatement(PRIMARY_KEY)) {
            st.setString(1, schemaNames.schema());
            st.setString(2, table);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    columns.add(rs.getString(1));
                }
            }
        }
        return columns;
    }

    private List<ForeignKey> foreignKeys(String table) throws SQLException {
        Map<String, ForeignKeyColumns> byName = new LinkedHashMap<>();
        try (PreparedStatement st = connection.prepareStatement(FOREIGN_KEYS)) {
            st.setString(1, schemaNames.schema());
            st.setString(2, table);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    ForeignKeyColumns fk = byName.computeIfAbsent(rs.getString(1), name -> new ForeignKeyColumns());
                    fk.parent = rs.getString(2);
                    fk.columns.add(rs.getString(3));
                    fk.parentColumns.add(rs.getString(4));
                }
            }
        }
        return byName.values().stream()
                .map(fk -> new ForeignKey(fk.parent, List.copyOf(fk.columns), List.copyOf(fk.parentColumns)))
                .toList();
    }

    private static final class ForeignKeyColumns {
        private String parent;
        private final List<String> columns = new ArrayList<>();
        private final List<String> parentColumns = new ArrayList<>();
    }
}
