package transitWeatherProject.loader;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Populates the database from the pipeline's {@code data/db/} files with
 * parameterized, batched inserts.
 *
 * <p>Nothing here is specific to a table. The tables, their columns and their
 * foreign keys are read from the database (so from {@code schema.sql}), tables
 * are loaded parents-first, and each file's INSERT is built from its header after
 * the header is checked against the table. The pipeline's validators are
 * responsible for the data matching the schema. The database's own constraints
 * are the safety net, and any row they reject is reported, not loaded.
 */
public final class DatabaseLoader {

    private static final Pattern CREATE_TRIGGER =
            Pattern.compile("(?is)^\\s*CREATE\\s+(TEMP\\s+|TEMPORARY\\s+)?TRIGGER\\b.*");
    private static final Pattern ENDS_WITH_END = Pattern.compile("(?is).*\\bEND\\s*$");

    private final Connection connection;
    private final int batchSize;
    private final PrintStream out;
    private final Map<String, TableStats> stats = new LinkedHashMap<>();

    public DatabaseLoader(Connection connection, int batchSize, PrintStream out) {
        this.connection = connection;
        this.batchSize = batchSize;
        this.out = out;
    }

    /** Opens (creating if needed) a SQLite database file with foreign keys enforced. */
    public static Connection open(Path databaseFile) throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.toAbsolutePath());
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    /** Drops and re-creates every table, deleting all data. */
    public static void resetSchema(Connection connection) throws SQLException, IOException {
        runScript(connection, "/schema.sql");
    }

    /** Whether the database already has the schema's tables. */
    public static boolean hasSchema(Connection connection) throws SQLException {
        return !TableSchema.readAll(connection).isEmpty();
    }

    public Map<String, TableStats> stats() {
        return stats;
    }

    /** Loads every table that has files under {@code data/db/}, then builds secondary indexes. */
    public void load(TableFiles files) throws SQLException, IOException {
        List<TableSchema> tables = TableSchema.readAll(connection);
        if (tables.isEmpty()) {
            throw new LoadException("The database has no tables. Create the schema first (--reset).");
        }
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(true);
        setBulkPragmas(true);   // SQLite can't change these inside a transaction
        try {
            connection.setAutoCommit(false);
            for (TableSchema table : tables) {
                loadTable(table, files.forTable(table.name));
            }
            out.println("Checking primary and foreign keys...");
            removeViolations(tables);
            connection.setAutoCommit(true);
            out.println("Building indexes...");
            runScript(connection, "/indexes.sql");
            try (Statement st = connection.createStatement()) {
                st.execute("ANALYZE");
            }
        } catch (SQLException | IOException | RuntimeException e) {
            if (!connection.getAutoCommit()) {
                connection.rollback();
            }
            throw e;
        } finally {
            connection.setAutoCommit(true);
            setBulkPragmas(false);
            connection.setAutoCommit(autoCommit);
        }
    }

    private void loadTable(TableSchema table, List<Path> paths) throws SQLException, IOException {
        TableStats ts = new TableStats(table.name);
        stats.put(table.name, ts);
        if (paths.isEmpty()) {
            out.printf("%-15s no files in %s/ (skipped)%n", table.name, TableFiles.DB_DIR);
            return;
        }
        for (Path path : paths) {
            long started = System.nanoTime();
            long before = ts.rowsRead;
            try (CsvReader csv = new CsvReader(path);
                 InsertBatcher insert = new InsertBatcher(connection, table, checkHeader(table, csv), ts)) {
                List<String> header = csv.header();
                int[] keyIndexes = new int[table.primaryKey.size()];
                for (int k = 0; k < keyIndexes.length; k++) {
                    keyIndexes[k] = header.indexOf(table.primaryKey.get(k));   // present: checkHeader
                }
                String file = path.getFileName().toString();
                String[] row;
                rows:
                while ((row = csv.next()) != null) {
                    ts.rowsRead++;
                    String origin = file + ":" + csv.lineNumber();
                    // SQLite lets a non-INTEGER key column hold NULL, and turns a NULL INTEGER
                    // PRIMARY KEY into a new rowid; neither is a real key, so reject both here.
                    for (int k = 0; k < keyIndexes.length; k++) {
                        if (row[keyIndexes[k]].isEmpty()) {
                            ts.reject("NULL primary key: " + table.name + "." + table.primaryKey.get(k), origin);
                            continue rows;
                        }
                    }
                    Object[] values = new Object[row.length];
                    for (int i = 0; i < row.length; i++) {
                        values[i] = row[i].isEmpty() ? null : row[i];   // empty field = NULL
                    }
                    insert.add(values, origin);
                    if (insert.pending() >= batchSize) {
                        insert.flush();
                        connection.commit();
                    }
                }
                insert.flush();
                connection.commit();
            }
            ts.filesRead++;
            out.printf("%-15s %-40s %,12d rows %7.1f s%n", table.name, path.getFileName(),
                    ts.rowsRead - before, (System.nanoTime() - started) / 1e9);
        }
    }

    /**
     * Deletes every row that breaks a primary or foreign key, wherever it came from
     * (this load or an earlier one), and records it in the table's stats.
     *
     * <ul>
     *   <li>A NULL in a primary-key column that SQLite doesn't force NOT NULL.</li>
     *   <li>A foreign key whose columns are all non-NULL with no matching parent row
     *       (SQLite's own rule: a foreign key with a NULL column isn't checked).</li>
     * </ul>
     *
     * Tables are processed parents first, so a child is checked against parents that
     * are already clean, and a deleted parent's children are deleted in turn. Foreign
     * keys are switched off meanwhile so a referenced parent can be deleted; each
     * table is confirmed clean with {@code PRAGMA foreign_key_check} before moving on.
     * Primary-key duplicates can't exist: the PRIMARY KEY constraint rejects them.
     */
    private void removeViolations(List<TableSchema> tables) throws SQLException {
        Map<String, TableSchema> byName = new LinkedHashMap<>();
        for (TableSchema table : tables) {
            byName.put(table.name, table);
        }
        connection.setAutoCommit(true);
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = OFF");   // can't change inside a transaction
        }
        try {
            connection.setAutoCommit(false);
            for (TableSchema table : tables) {
                TableStats ts = stats.computeIfAbsent(table.name, TableStats::new);
                for (String column : table.nullableKey) {
                    deleteWhere(table, ts, "NULL primary key: " + table.name + "." + column,
                            TableSchema.quote(column) + " IS NULL");
                }
                if (!table.foreignKeys.isEmpty() && hasForeignKeyViolations(table)) {
                    for (TableSchema.ForeignKey fk : table.foreignKeys) {
                        deleteWhere(table, ts, "FOREIGN KEY " + table.name + fk.columns() + " -> " + fk.parent(),
                                orphaned(table, fk, byName.get(fk.parent())));
                    }
                    if (hasForeignKeyViolations(table)) {
                        throw new LoadException("Table " + table.name
                                + " still breaks a foreign key after its orphaned rows were removed.");
                    }
                }
                connection.commit();
            }
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
            }
        }
    }

    private boolean hasForeignKeyViolations(TableSchema table) throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT 1 FROM pragma_foreign_key_check("
                     + TableSchema.literal(table.name) + ") LIMIT 1")) {
            return rs.next();
        }
    }

    /** The condition, on {@code child}'s rows, of a foreign key with no matching parent row. */
    private static String orphaned(TableSchema child, TableSchema.ForeignKey fk, TableSchema parent) {
        if (parent == null) {
            throw new LoadException("Table " + child.name + " references missing table " + fk.parent());
        }
        List<String> parentColumns = fk.parentColumns().isEmpty() ? parent.primaryKey : fk.parentColumns();
        String c = TableSchema.quote(child.name);
        String p = TableSchema.quote(parent.name);
        List<String> notNull = new ArrayList<>();
        List<String> matches = new ArrayList<>();
        for (int i = 0; i < fk.columns().size(); i++) {
            String column = c + "." + TableSchema.quote(fk.columns().get(i));
            notNull.add(column + " IS NOT NULL");
            matches.add(p + "." + TableSchema.quote(parentColumns.get(i)) + " = " + column);
        }
        return String.join(" AND ", notNull) + " AND NOT EXISTS (SELECT 1 FROM " + p + " WHERE "
                + String.join(" AND ", matches) + ")";
    }

    /** Deletes {@code table}'s rows matching {@code condition}, recording the count and sample keys. */
    private void deleteWhere(TableSchema table, TableStats ts, String reason, String condition)
            throws SQLException {
        String from = " FROM " + TableSchema.quote(table.name) + " WHERE " + condition;
        List<String> keys = new ArrayList<>();
        for (String column : table.primaryKey) {
            keys.add(TableSchema.quote(column));
        }
        List<String> samples = new ArrayList<>();
        try (Statement st = connection.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT " + String.join(", ", keys) + from + " LIMIT 3")) {
                while (rs.next()) {
                    List<String> values = new ArrayList<>();
                    for (int i = 1; i <= keys.size(); i++) {
                        values.add(String.valueOf(rs.getString(i)));
                    }
                    samples.add(values.size() == 1 ? values.get(0) : "(" + String.join(", ", values) + ")");
                }
            }
            if (samples.isEmpty()) {
                return;
            }
            int deleted = st.executeUpdate("DELETE" + from);
            ts.remove(reason, deleted, samples);
        }
    }

    /** The file's columns, if they're all in the table and include every required column. */
    private static List<String> checkHeader(TableSchema table, CsvReader csv) {
        List<String> header = csv.header();
        List<String> unknown = new ArrayList<>();
        for (String column : header) {
            if (!table.columns.contains(column)) {
                unknown.add(column);
            }
        }
        List<String> missing = new ArrayList<>();
        for (String column : table.required) {
            if (!header.contains(column)) {
                missing.add(column);
            }
        }
        if (!unknown.isEmpty() || !missing.isEmpty()) {
            throw new LoadException(csv.path().getFileName() + " doesn't match table " + table.name
                    + (unknown.isEmpty() ? "" : "; unknown columns " + unknown)
                    + (missing.isEmpty() ? "" : "; missing required columns " + missing)
                    + ". Table columns: " + table.columns);
        }
        return header;
    }

    private void setBulkPragmas(boolean bulk) throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute(bulk ? "PRAGMA synchronous = OFF" : "PRAGMA synchronous = FULL");
            st.execute(bulk ? "PRAGMA cache_size = -262144" : "PRAGMA cache_size = -2000");
            st.execute("PRAGMA temp_store = " + (bulk ? "MEMORY" : "DEFAULT"));
        }
    }

    /**
     * Runs a classpath SQL script in one transaction. Statements end with ";", a
     * CREATE TRIGGER statement ends with "END;", and "--" starts a comment (the
     * scripts don't use "--" inside string literals).
     */
    static void runScript(Connection connection, String resource) throws SQLException, IOException {
        String script;
        try (InputStream in = DatabaseLoader.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new LoadException("Missing classpath resource " + resource);
            }
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        StringBuilder withoutComments = new StringBuilder(script.length());
        for (String line : script.split("\\R")) {
            int comment = line.indexOf("--");
            withoutComments.append(comment >= 0 ? line.substring(0, comment) : line).append('\n');
        }
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String part : withoutComments.toString().split(";")) {
            current.append(part);
            String sql = current.toString().strip();
            if (CREATE_TRIGGER.matcher(sql).matches() && !ENDS_WITH_END.matcher(sql).matches()) {
                current.append(';');   // inside a trigger body
                continue;
            }
            if (!sql.isEmpty()) {
                statements.add(sql);
            }
            current.setLength(0);
        }
        if (!current.toString().isBlank()) {
            throw new LoadException(resource + " ends inside an unterminated statement.");
        }
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try (Statement st = connection.createStatement()) {
            for (String sql : statements) {
                st.execute(sql);
            }
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }
}
