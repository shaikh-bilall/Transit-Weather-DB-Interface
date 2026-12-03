package transitWeatherProject.persistence.sqlite;

import transitWeatherProject.logic.domain.TableColumns;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Predicate;

import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.quote;

/**
 * Reads a table's columns from the SQLite catalogue.
 */
final class ColumnReader {

    // One column as the catalogue describes it.
    private record CatalogColumn(
        String name,
        boolean declaredNotNull,
        boolean hasDefault,
        int keyPosition
    ) {

        // Tells whether the column is part of the primary key.
        boolean inPrimaryKey() {
            return keyPosition > 0;
        }

        // Tells whether a loaded row must have a value for the column.
        boolean mustBeSupplied() {
            return (declaredNotNull && !hasDefault) || inPrimaryKey();
        }
    }

    // Prevents instantiation.
    private ColumnReader() {
    }

    /**
     * Reads a table's columns.
     *
     * @param st    a statement to read the catalogue with
     * @param table the table's name
     * @return the table's columns
     */
    static TableColumns read(
        final Statement st,
        final String table
    )
        throws SQLException
    {
        final List<CatalogColumn> catalog = readCatalog(st, table);
        final List<String> primaryKey = catalog.stream()
            .filter(CatalogColumn::inPrimaryKey)
            .sorted(Comparator.comparingInt(CatalogColumn::keyPosition))
            .map(CatalogColumn::name)
            .toList();

        return new TableColumns(
            namesWhere(catalog, column -> true),
            new LinkedHashSet<>(namesWhere(catalog, CatalogColumn::mustBeSupplied)),
            primaryKey
        );
    }

    // Reads every column of a table, in order.
    private static List<CatalogColumn> readCatalog(
        final Statement st,
        final String table
    )
        throws SQLException
    {
        final List<CatalogColumn> catalog = new ArrayList<>();
        try (ResultSet rs = st.executeQuery("PRAGMA table_info(" + quote(table) + ")")) {
            while (rs.next()) {
                catalog.add(new CatalogColumn(
                    rs.getString("name"),
                    rs.getInt("notnull") == 1,
                    rs.getString("dflt_value") != null,
                    rs.getInt("pk")
                ));
            }
        }
        return catalog;
    }

    // Returns the names of the columns that pass a filter, in order.
    private static List<String> namesWhere(
        final List<CatalogColumn> catalog,
        final Predicate<CatalogColumn> filter
    ) {
        return catalog.stream().filter(filter).map(CatalogColumn::name).toList();
    }
}
