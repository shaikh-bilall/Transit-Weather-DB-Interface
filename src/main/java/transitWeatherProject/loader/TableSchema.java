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
import java.util.TreeMap;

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
    /** Primary-key columns in key order. */
    public final List<String> primaryKey;
    /** Primary-key columns not declared NOT NULL (SQLite lets a non-INTEGER key hold NULL). */
    public final List<String> nullableKey;
    /** Tables this one references through foreign keys. */
    public final Set<String> references;
    /** This table's foreign keys, one per constraint. */
    public final List<ForeignKey> foreignKeys;

    /**
     * One foreign-key constraint: {@code columns} reference {@code parentColumns} of
     * {@code parent}. {@code parentColumns} is empty when the constraint names no
     * columns, meaning the parent's primary key.
     */
    public record ForeignKey(String parent, List<String> columns, List<String> parentColumns) {
    }

    private TableSchema(String name, List<String> columns, Set<String> required, List<String> primaryKey,
                        List<String> nullableKey, List<ForeignKey> foreignKeys) {
        this.name = name;
        this.columns = Collections.unmodifiableList(columns);
        this.required = Collections.unmodifiableSet(required);
        this.primaryKey = Collections.unmodifiableList(primaryKey);
        this.nullableKey = Collections.unmodifiableList(nullableKey);
        this.foreignKeys = Collections.unmodifiableList(foreignKeys);
        Set<String> parents = new LinkedHashSet<>();
        for (ForeignKey fk : foreignKeys) {
            parents.add(fk.parent());
        }
        this.references = Collections.unmodifiableSet(parents);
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
        Map<Integer, String> keyByPosition = new TreeMap<>();
        List<String> nullableKey = new ArrayList<>();
        try (ResultSet rs = st.executeQuery("PRAGMA table_info(" + quote(table) + ")")) {
            while (rs.next()) {
                String column = rs.getString("name");
                columns.add(column);
                boolean declaredNotNull = rs.getInt("notnull") == 1;
                int pk = rs.getInt("pk");
                if ((declaredNotNull && rs.getString("dflt_value") == null) || pk > 0) {
                    required.add(column);
                }
                if (pk > 0) {
                    keyByPosition.put(pk, column);
                    if (!declaredNotNull) {
                        nullableKey.add(column);
                    }
                }
            }
        }
        List<String> primaryKey = new ArrayList<>(keyByPosition.values());
        if (primaryKey.size() == 1 && nullableKey.size() == 1 && isRowidAlias(st, table)) {
            nullableKey.clear();   // an INTEGER PRIMARY KEY is the rowid and is never NULL
        }
        // PRAGMA foreign_key_list: one row per column, grouped by constraint id, ordered by seq.
        Map<Integer, String> parentById = new TreeMap<>();
        Map<Integer, List<String>> fromById = new TreeMap<>();
        Map<Integer, List<String>> toById = new TreeMap<>();
        try (ResultSet rs = st.executeQuery("PRAGMA foreign_key_list(" + quote(table) + ")")) {
            while (rs.next()) {
                int id = rs.getInt("id");
                parentById.put(id, rs.getString("table"));
                fromById.computeIfAbsent(id, k -> new ArrayList<>()).add(rs.getString("from"));
                String to = rs.getString("to");
                if (to != null) {
                    toById.computeIfAbsent(id, k -> new ArrayList<>()).add(to);
                }
            }
        }
        List<ForeignKey> foreignKeys = new ArrayList<>();
        for (Map.Entry<Integer, String> e : parentById.entrySet()) {
            foreignKeys.add(new ForeignKey(e.getValue(), List.copyOf(fromById.get(e.getKey())),
                    List.copyOf(toById.getOrDefault(e.getKey(), List.of()))));
        }
        // foreign_key_list lists constraints in reverse declaration order; restore it.
        Collections.reverse(foreignKeys);
        return new TableSchema(table, columns, required, primaryKey, nullableKey, foreignKeys);
    }

    /** Whether the table's single-column primary key is declared INTEGER, which makes it the rowid. */
    private static boolean isRowidAlias(Statement st, String table) throws SQLException {
        try (ResultSet rs = st.executeQuery("SELECT type FROM pragma_table_info(" + literal(table)
                + ") WHERE pk = 1")) {
            boolean integer = rs.next() && "INTEGER".equalsIgnoreCase(rs.getString(1));
            if (!integer) {
                return false;
            }
        }
        try (ResultSet rs = st.executeQuery("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = "
                + literal(table))) {
            return rs.next() && !rs.getString(1).toUpperCase().contains("WITHOUT ROWID");
        }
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

    /** SQL string-literal quoting for catalog names passed to table-valued pragmas. */
    static String literal(String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    /** SQL identifier quoting; names come from the database catalog. */
    static String quote(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }
}
