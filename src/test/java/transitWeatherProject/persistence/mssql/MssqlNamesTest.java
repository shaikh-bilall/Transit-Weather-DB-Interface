package transitWeatherProject.persistence.mssql;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks how names are written for SQL Server, without a server.
 */
class MssqlNamesTest {

    private static final MssqlSchemaNames SCHEMA = new MssqlSchemaNames("student1");

    // A connection that is never used: naming doesn't reach the database.
    private static Connection unusedConnection() {
        return (Connection) Proxy.newProxyInstance(
            Connection.class.getClassLoader(),
            new Class<?>[]{Connection.class},
            (proxy, method, args) -> {
                throw new UnsupportedOperationException(method.getName());
            }
        );
    }

    // ---------- quoting ----------

    @ParameterizedTest(name = "quotes {0}")
    @CsvSource(delimiter = '|', value = {
        "PassUp|[PassUp]",
        "Pass Up|[Pass Up]",
        "odd]name|[odd]]name]"
    })
    void quotesAName(
        final String name,
        final String quoted
    ) {
        assertEquals(quoted, MssqlIdentifiers.quote(name));
    }

    @Test
    void quotesSeveralNamesAndListsThem() {
        assertEquals(
            "[RouteNumber], [RouteDestination]",
            MssqlIdentifiers.quoteAll(List.of("RouteNumber", "RouteDestination"))
        );
    }

    // ---------- the schema ----------

    @Test
    void keepsTheSchemasName() {
        assertEquals("student1", SCHEMA.schema());
    }

    @Test
    void namesATableWithTheSchema() {
        assertEquals("[student1].[PassUp]", SCHEMA.table("PassUp"));
    }

    @Test
    void fillsInTheSchemaWhereverTheResourceMarksIt() {
        assertEquals(
            "SELECT 1 FROM [student1].Performance p JOIN [student1].BusStop s ON 1 = 1",
            SCHEMA.resolve("SELECT 1 FROM {schema}.Performance p JOIN {schema}.BusStop s ON 1 = 1")
        );
    }

    @Test
    void leavesSqlWithoutTheMarkAsItIs() {
        assertEquals("SELECT 1", SCHEMA.resolve("SELECT 1"));
    }

    // ---------- the query store ----------

    @Test
    void theQueryStoreNamesTablesWithTheSchema() {
        final MssqlQueryStore store = new MssqlQueryStore(unusedConnection(), SCHEMA);

        assertEquals("[PassUp]", store.quote("PassUp"));
        assertEquals("[student1].[PassUp]", store.table("PassUp"));
        assertEquals("SELECT 1 FROM [student1].PassUp", store.resolve("SELECT 1 FROM {schema}.PassUp"));
    }
}
