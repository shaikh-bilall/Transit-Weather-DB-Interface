package transitWeatherProject.loader;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One table's shape as the database reports it: its columns, which of them a CSV
 * must supply, and the tables it references. Read from SQLite's catalog, so the
 * loader follows {@code schema.sql} without repeating it.
 */
public final class TableSchema {

    public final String name;
    /** Column names in declaration order. */
    public final List<String> columns;
    /** Columns a CSV must supply: NOT NULL without a default, or part of the primary key. */
    public final Set<String> required;
    /** Tables this one references through foreign keys. */
    public final Set<String> references;

    private TableSchema(String name, List<String> columns, Set<String> required, Set<String> references) {
        this.name = name;
        this.columns = Collections.unmodifiableList(columns);
        this.required = Collections.unmodifiableSet(required);
        this.references = Collections.unmodifiableSet(references);
    }

    /** Every user table, ordered so each table comes after the tables it references. */
    public static List<TableSchema> readAll(Connection connection) throws SQLException {
        Map<String, TableSchema> tables = new LinkedHashMap<>();
        try (Statement st = connection.createStatement()) {
            List<String> names = new ArrayList<>();
            try (ResultSet rs = st.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'"
                    + " AND name NOT LIKE 'sqlite_%' ORDER BY rowid")) {
                while (rs.next()) {
                    names.add(rs.getString(1));
                }
            }
            for (String name : names) {
                tables.put(name, read(st, name));
            }
        }
        return dependencyOrder(tables);
    }

    private static TableSchema read(Statement st, String table) throws SQLException {
        List<String> columns = new ArrayList<>();
        Set<String> required = new LinkedHashSet<>();
        try (ResultSet rs = st.executeQuery("PRAGMA table_info(" + quote(table) + ")")) {
            while (rs.next()) {
                String column = rs.getString("name");
                columns.add(column);
                boolean notNull = rs.getInt("notnull") == 1 && rs.getString("dflt_value") == null;
                if (notNull || rs.getInt("pk") > 0) {
                    required.add(column);
                }
            }
        }
        Set<String> references = new LinkedHashSet<>();
        try (ResultSet rs = st.executeQuery("PRAGMA foreign_key_list(" + quote(table) + ")")) {
            while (rs.next()) {
                references.add(rs.getString("table"));
            }
        }
        return new TableSchema(table, columns, required, references);
    }

    private static List<TableSchema> dependencyOrder(Map<String, TableSchema> tables) {
        List<TableSchema> ordered = new ArrayList<>();
        Set<String> placed = new LinkedHashSet<>();
        while (placed.size() < tables.size()) {
            boolean progress = false;
            for (TableSchema table : tables.values()) {
                if (placed.contains(table.name)) {
                    continue;
                }
                boolean ready = true;
                for (String parent : table.references) {
                    if (!parent.equalsIgnoreCase(table.name) && !placed.contains(parent)) {
                        ready = false;
                        break;
                    }
                }
                if (ready) {
                    ordered.add(table);
                    placed.add(table.name);
                    progress = true;
                }
            }
            if (!progress) {
                throw new LoadException("Foreign keys form a cycle among tables " + tables.keySet()
                        + "; cannot choose a load order.");
            }
        }
        return ordered;
    }

    /** SQL identifier quoting; names come from the database catalog. */
    static String quote(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }
}
