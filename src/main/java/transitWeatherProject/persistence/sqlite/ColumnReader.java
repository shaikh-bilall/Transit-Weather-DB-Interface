package transitWeatherProject.persistence.sqlite;

import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.quote;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Predicate;
import transitWeatherProject.logic.domain.TableColumns;

final class ColumnReader {

    private record CatalogColumn(String name, boolean declaredNotNull, boolean hasDefault, int keyPosition) {

        boolean inPrimaryKey() {
            return keyPosition > 0;
        }

        boolean mustBeSupplied() {
            return (declaredNotNull && !hasDefault) || inPrimaryKey();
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
                primaryKey);
    }

    private static List<CatalogColumn> readCatalog(Statement st, String table) throws SQLException {
        List<CatalogColumn> catalog = new ArrayList<>();
        try (ResultSet rs = st.executeQuery("PRAGMA table_info(" + quote(table) + ")")) {
            while (rs.next()) {
                catalog.add(new CatalogColumn(rs.getString("name"), rs.getInt("notnull") == 1,
                        rs.getString("dflt_value") != null, rs.getInt("pk")));
            }
        }
        return catalog;
    }

    private static List<String> namesWhere(List<CatalogColumn> catalog, Predicate<CatalogColumn> filter) {
        return catalog.stream().filter(filter).map(CatalogColumn::name).toList();
    }
}
