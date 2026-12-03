package transitWeatherProject.persistence.mssql;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.TableColumns;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.persistence.Catalogue;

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

/**
 * The {@link Catalogue} of a SQL Server database.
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

    /**
     * Starts reading the catalogue of the application's schema.
     *
     * @param connection        the session's connection
     * @param schemaNames       the schema that holds the application's tables
     * @param applicationTables the names of the application's tables
     */
    MssqlCatalogue(
        final Connection connection,
        final MssqlSchemaNames schemaNames,
        final Set<String> applicationTables
    ) {
        checkMssqlCatalogue(
            connection,
            schemaNames,
            applicationTables
        );

        this.connection = connection;
        this.schemaNames = schemaNames;
        this.applicationTables = Set.copyOf(applicationTables);
    }

    /**
     * @return the shape of every application table the database has
     */
    @Override
    public List<TableSchema> tables()
        throws SQLException
    {
        final List<TableSchema> tables = new ArrayList<>();
        for (String name : existingTables()) {
            tables.add(new TableSchema(name, columns(name), foreignKeys(name)));
        }
        return tables;
    }

    // Checks that the connection, schema and tables are given.
    private static void checkMssqlCatalogue(
        final Connection connection,
        final MssqlSchemaNames schemaNames,
        final Set<String> applicationTables
    ) {
        Preconditions.checkNotNull(
            connection,
            "MssqlCatalogue: connection must not be null"
        );
        Preconditions.checkNotNull(
            schemaNames,
            "MssqlCatalogue: schemaNames must not be null"
        );
        Preconditions.checkNotNull(
            applicationTables,
            "MssqlCatalogue: applicationTables must not be null"
        );
    }

    // Lists the application's tables that exist in the schema.
    private List<String> existingTables()
        throws SQLException
    {
        final List<String> names = new ArrayList<>();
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

    // Reads a table's columns, which must be supplied and which form the primary key.
    private TableColumns columns(
        final String table
    )
        throws SQLException
    {
        final List<String> primaryKey = primaryKey(table);
        final List<String> names = new ArrayList<>();
        final Set<String> required = new LinkedHashSet<>();
        try (PreparedStatement st = connection.prepareStatement(COLUMNS)) {
            st.setString(1, schemaNames.schema());
            st.setString(2, table);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    final String name = rs.getString(1);
                    names.add(name);
                    final boolean notNull = rs.getString(2).equals("NO");
                    final boolean hasDefault = rs.getString(3) != null;
                    if (
                        (notNull && !hasDefault) ||
                        primaryKey.contains(name)
                    ) {
                        required.add(name);
                    }
                }
            }
        }
        return new TableColumns(names, required, primaryKey);
    }

    // Reads a table's primary-key columns, in order.
    private List<String> primaryKey(
        final String table
    )
        throws SQLException
    {
        final List<String> columns = new ArrayList<>();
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

    // Reads a table's foreign keys.
    private List<ForeignKey> foreignKeys(
        final String table
    )
        throws SQLException
    {
        final Map<String, ForeignKeyColumns> byName = new LinkedHashMap<>();
        try (PreparedStatement st = connection.prepareStatement(FOREIGN_KEYS)) {
            st.setString(1, schemaNames.schema());
            st.setString(2, table);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    final ForeignKeyColumns foreignKey = byName.computeIfAbsent(
                        rs.getString(1),
                        name -> new ForeignKeyColumns()
                    );
                    foreignKey.parent = rs.getString(2);
                    foreignKey.columns.add(rs.getString(3));
                    foreignKey.parentColumns.add(rs.getString(4));
                }
            }
        }
        return byName.values().stream()
            .map(foreignKey -> new ForeignKey(
                foreignKey.parent,
                List.copyOf(foreignKey.columns),
                List.copyOf(foreignKey.parentColumns)
            ))
            .toList();
    }

    // The columns of one foreign key, collected as the catalogue lists them.
    private static final class ForeignKeyColumns {
        private String parent;
        private final List<String> columns = new ArrayList<>();
        private final List<String> parentColumns = new ArrayList<>();
    }
}
