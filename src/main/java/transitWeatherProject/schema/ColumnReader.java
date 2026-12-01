package transitWeatherProject.schema;

import static transitWeatherProject.utils.SqlIdentifiers.literal;
import static transitWeatherProject.utils.SqlIdentifiers.quote;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Predicate;

final class ColumnReader {

    private record CatalogColumn(String name, String type, boolean declaredNotNull, boolean hasDefault,
                                 int keyPosition) {

        boolean inPrimaryKey() {
            return keyPosition > 0;
        }

        boolean mustBeSupplied() {
            return (declaredNotNull && !hasDefault) || inPrimaryKey();
        }

        boolean isNullableKey() {
            return inPrimaryKey() && !declaredNotNull;
        }
    }

    private ColumnReader() {
    }

    static TableColumns read(Statement st, String table) throws SQLException {
        List<CatalogColumn> catalog = readCatalog(st, table);
        List<String> primaryKey = catalog.stream().filter(CatalogColumn::inPrimaryKey)
                .sorted(Comparator.comparingInt(CatalogColumn::keyPosition)).map(CatalogColumn::name).toList();
        return new TableColumns(namesWhere(catalog, column -> true),
                new LinkedHashSet<>(namesWhere(catalog, CatalogColumn::mustBeSupplied)),
                primaryKey, nullableKey(st, table, catalog));
    }

    private static List<CatalogColumn> readCatalog(Statement st, String table) throws SQLException {
        List<CatalogColumn> catalog = new ArrayList<>();
        try (ResultSet rs = st.executeQuery("PRAGMA table_info(" + quote(table) + ")")) {
            while (rs.next()) {
                catalog.add(new CatalogColumn(rs.getString("name"), rs.getString("type"),
                        rs.getInt("notnull") == 1, rs.getString("dflt_value") != null, rs.getInt("pk")));
            }
        }
        return catalog;
    }

    private static List<String> namesWhere(List<CatalogColumn> catalog, Predicate<CatalogColumn> filter) {
        return catalog.stream().filter(filter).map(CatalogColumn::name).toList();
    }

    // fixme: SQLite lets a non-INTEGER primary-key column hold NULL unless it's declared NOT NULL,
    //  but an INTEGER PRIMARY KEY aliases the rowid and is never NULL, so it's special-cased here.
    private static List<String> nullableKey(Statement st, String table, List<CatalogColumn> catalog)
            throws SQLException {
        List<CatalogColumn> keyColumns = catalog.stream().filter(CatalogColumn::inPrimaryKey).toList();
        List<String> nullable = namesWhere(catalog, CatalogColumn::isNullableKey);
        if (keyColumns.size() == 1 && nullable.size() == 1 && isRowidAlias(st, table, keyColumns.get(0))) {
            return List.of();
        }
        return nullable;
    }

    private static boolean isRowidAlias(Statement st, String table, CatalogColumn keyColumn) throws SQLException {
        return "INTEGER".equalsIgnoreCase(keyColumn.type()) && hasRowid(st, table);
    }

    private static boolean hasRowid(Statement st, String table) throws SQLException {
        try (ResultSet rs = st.executeQuery("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = "
                + literal(table))) {
            return rs.next() && !rs.getString(1).toUpperCase().contains("WITHOUT ROWID");
        }
    }
}
