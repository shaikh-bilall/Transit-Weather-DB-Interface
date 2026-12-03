package transitWeatherProject.persistence.sqlite;

import transitWeatherProject.logic.domain.ForeignKey;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.quote;

/**
 * Reads a table's foreign keys from the SQLite catalogue.
 */
final class ForeignKeyReader {

    // The columns of one foreign key, collected as the catalogue lists them.
    private static final class Constraint {
        private String parent;
        private final List<String> columns = new ArrayList<>();
        private final List<String> parentColumns = new ArrayList<>();

        // Returns the collected columns as a foreign key.
        ForeignKey toForeignKey() {
            return new ForeignKey(parent, List.copyOf(columns), List.copyOf(parentColumns));
        }
    }

    // Prevents instantiation.
    private ForeignKeyReader() {
    }

    /**
     * Reads a table's foreign keys.
     *
     * @param st    a statement to read the catalogue with
     * @param table the table's name
     * @return the table's foreign keys
     */
    static List<ForeignKey> read(
        final Statement st,
        final String table
    )
        throws SQLException
    {
        final List<ForeignKey> foreignKeys = new ArrayList<>();
        for (Constraint constraint : readConstraintsById(st, table).values()) {
            foreignKeys.add(constraint.toForeignKey());
        }
        return foreignKeys;
    }

    // Reads every foreign key of a table, by the catalogue's id for it.
    private static Map<Integer, Constraint> readConstraintsById(
        final Statement st,
        final String table
    )
        throws SQLException
    {
        final Map<Integer, Constraint> constraints = new TreeMap<>();
        try (ResultSet rs = st.executeQuery("PRAGMA foreign_key_list(" + quote(table) + ")")) {
            while (rs.next()) {
                addColumn(constraints.computeIfAbsent(rs.getInt("id"), id -> new Constraint()), rs);
            }
        }
        return constraints;
    }

    // Adds one column of the catalogue's listing to its foreign key.
    private static void addColumn(
        final Constraint constraint,
        final ResultSet rs
    )
        throws SQLException
    {
        constraint.parent = rs.getString("table");
        constraint.columns.add(rs.getString("from"));
        final String parentColumn = rs.getString("to");
        if (parentColumn != null) {
            constraint.parentColumns.add(parentColumn);
        }
    }
}
