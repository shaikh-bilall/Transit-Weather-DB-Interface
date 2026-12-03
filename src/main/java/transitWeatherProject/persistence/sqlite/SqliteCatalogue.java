package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.persistence.Catalogue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * The {@link Catalogue} of a SQLite database.
 */
final class SqliteCatalogue implements Catalogue {

    private static final String USER_TABLES_QUERY =
        "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY rowid";

    private final Connection connection;

    /**
     * Starts reading the catalogue of one database.
     *
     * @param connection the session's connection
     */
    SqliteCatalogue(
        final Connection connection
    ) {
        checkSqliteCatalogue(connection);

        this.connection = connection;
    }

    /**
     * @return the shape of every table
     */
    @Override
    public List<TableSchema> tables()
        throws SQLException
    {
        final List<TableSchema> tables = new ArrayList<>();
        try (Statement st = connection.createStatement()) {
            for (String name : listTableNames(st)) {
                tables.add(readTable(st, name));
            }
        }
        return tables;
    }

    // Checks that the connection is given.
    private static void checkSqliteCatalogue(
        final Connection connection
    ) {
        Preconditions.checkNotNull(
            connection,
            "SqliteCatalogue: connection must not be null"
        );
    }

    // Lists the names of the tables the database's user created, in the order they were created.
    private static List<String> listTableNames(
        final Statement st
    )
        throws SQLException
    {
        final List<String> names = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(USER_TABLES_QUERY)) {
            while (rs.next()) {
                names.add(rs.getString(1));
            }
        }
        return names;
    }

    // Reads one table's shape.
    private static TableSchema readTable(
        final Statement st,
        final String name
    )
        throws SQLException
    {
        return new TableSchema(name, ColumnReader.read(st, name), ForeignKeyReader.read(st, name));
    }
}
