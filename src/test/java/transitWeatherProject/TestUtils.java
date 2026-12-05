package transitWeatherProject;

import transitWeatherProject.persistence.Persistence;
import transitWeatherProject.persistence.common.QueryDefinitions;
import transitWeatherProject.persistence.sqlite.SqliteDatabase;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Stateless helpers shared by more than one test class.
 */
public final class TestUtils {

    /**
     * The start of a statement that inserts hours of weather, without the category the database fills in.
     */
    public static final String INSERT_WEATHER =
        "INSERT INTO TimeAndWeather (Date, Time, Temperature, SnowOnGround, WindChill, Precipitation)"
        + " VALUES ";

    // Prevents instantiation.
    private TestUtils() {
    }

    // ---------- databases ----------

    // Opens a new SQLite database in a folder and makes it the one the application uses.
    public static SqliteDatabase openDatabase(
        final Path dir
    )
        throws SQLException
    {
        final SqliteDatabase database = SqliteDatabase.open(dir.resolve("test.db"));
        Persistence.use(database);
        return database;
    }

    // Opens a new SQLite database with empty tables and makes it the one the application uses.
    public static SqliteDatabase openDatabaseWithTables(
        final Path dir
    )
        throws Exception
    {
        final SqliteDatabase database = openDatabase(dir);
        database.schema().recreateTables();
        return database;
    }

    // Returns the number a query counts.
    public static long count(
        final Connection connection,
        final String sql
    )
        throws SQLException
    {
        final long count;
        try (
            Statement st = connection.createStatement();
            ResultSet rs = st.executeQuery(sql)
        ) {
            rs.next();
            count = rs.getLong(1);
        }
        return count;
    }

    // Returns the first value a query returns, if it returns any.
    public static String text(
        final Connection connection,
        final String sql
    )
        throws SQLException
    {
        final String text;
        try (
            Statement st = connection.createStatement();
            ResultSet rs = st.executeQuery(sql)
        ) {
            text = (rs.next()) ? rs.getString(1) : null;
        }
        return text;
    }

    // ---------- queries ----------

    // Returns every predefined and browse query's identifier, in menu order.
    public static List<String> everyQueryId()
        throws Exception
    {
        final List<String> ids = new ArrayList<>(QueryDefinitions.ids(QueryDefinitions.PREDEFINED));
        ids.addAll(QueryDefinitions.ids(QueryDefinitions.BROWSE));
        return ids;
    }
}
