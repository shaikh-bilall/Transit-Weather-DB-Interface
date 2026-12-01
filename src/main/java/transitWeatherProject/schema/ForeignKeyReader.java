package transitWeatherProject.schema;

import static transitWeatherProject.utils.SqlIdentifiers.quote;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class ForeignKeyReader {

    private static final class Constraint {
        private String parent;
        private final List<String> columns = new ArrayList<>();
        private final List<String> parentColumns = new ArrayList<>();

        ForeignKey toForeignKey() {
            return new ForeignKey(parent, List.copyOf(columns), List.copyOf(parentColumns));
        }
    }

    private ForeignKeyReader() {
    }

    static List<ForeignKey> read(Statement st, String table) throws SQLException {
        List<ForeignKey> foreignKeys = new ArrayList<>();
        for (Constraint constraint : readConstraintsById(st, table).values()) {
            foreignKeys.add(constraint.toForeignKey());
        }
        // fixme: PRAGMA foreign_key_list reports constraints in reverse declaration order,
        //  so the list is reversed to restore the order schema.sql declares them in.
        Collections.reverse(foreignKeys);
        return foreignKeys;
    }

    private static Map<Integer, Constraint> readConstraintsById(Statement st, String table) throws SQLException {
        Map<Integer, Constraint> constraints = new TreeMap<>();
        try (ResultSet rs = st.executeQuery("PRAGMA foreign_key_list(" + quote(table) + ")")) {
            while (rs.next()) {
                addColumn(constraints.computeIfAbsent(rs.getInt("id"), id -> new Constraint()), rs);
            }
        }
        return constraints;
    }

    private static void addColumn(Constraint constraint, ResultSet rs) throws SQLException {
        constraint.parent = rs.getString("table");
        constraint.columns.add(rs.getString("from"));
        String parentColumn = rs.getString("to");
        if (parentColumn != null) {
            constraint.parentColumns.add(parentColumn);
        }
    }
}
