package transitWeatherProject.persistence.sqlite;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import transitWeatherProject.TestUtils;
import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.RemovedRows;
import transitWeatherProject.logic.domain.TableColumns;
import transitWeatherProject.logic.domain.TableSchema;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the SQLite helpers on an in-memory database with a parent and a child table.
 */
class SqliteHelpersTest {

    private static final TableSchema PARENT = new TableSchema(
        "Parent",
        new TableColumns(List.of("Id"), Set.of("Id"), List.of("Id")),
        List.of()
    );
    private static final ForeignKey CHILD_TO_PARENT =
        new ForeignKey("Parent", List.of("ParentId"), List.of("Id"));
    private static final TableSchema CHILD = new TableSchema(
        "Child",
        new TableColumns(List.of("Id", "ParentId"), Set.of("Id"), List.of("Id")),
        List.of(CHILD_TO_PARENT)
    );

    Connection connection;

    @BeforeEach
    void setUp()
        throws Exception
    {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        SqlStatements.execute(
            connection,
            "CREATE TABLE Parent (Id TEXT NOT NULL PRIMARY KEY)",
            "CREATE TABLE Child (Id TEXT NOT NULL PRIMARY KEY, ParentId TEXT REFERENCES Parent (Id))",
            "INSERT INTO Parent VALUES ('p1')",
            "INSERT INTO Child VALUES ('c1', 'p1'), ('c2', 'gone'), ('c3', 'gone'),"
            + " ('c4', 'gone'), ('c5', 'gone')"
        );
    }

    @AfterEach
    void tearDown()
        throws Exception
    {
        connection.close();
    }

    // Returns the number a query counts.
    private long count(
        final String sql
    )
        throws Exception
    {
        return TestUtils.count(connection, sql);
    }

    // ---------- names and text ----------

    @ParameterizedTest(name = "quotes {0}")
    @CsvSource(delimiter = '|', value = {
        "PassUp|\"PassUp\"",
        "Pass Up|\"Pass Up\"",
        "say \"hi\"|\"say \"\"hi\"\"\""
    })
    void quotesAName(
        final String name,
        final String quoted
    ) {
        assertEquals(quoted, SqlIdentifiers.quote(name));
    }

    @Test
    void quotesSeveralNamesAndListsThem() {
        assertEquals("\"A\", \"B\"", SqlIdentifiers.quoteAll(List.of("A", "B")));
    }

    @Test
    void writesTextAsAStringLiteralTheDatabaseReadsBack()
        throws Exception
    {
        final String text = "it's \"quoted\"";

        assertEquals(text, TestUtils.text(connection, "SELECT " + SqlIdentifiers.literal(text)));
    }

    @Test
    void anErrorsMessageIsSqlitesOwn() {
        final SQLException error = assertThrows(
            SQLException.class,
            () -> SqlStatements.execute(connection, "INSERT INTO Parent VALUES (NULL)")
        );

        assertEquals("NOT NULL constraint failed: Parent.Id", SqliteMessages.withoutDriverPrefix(error));
    }

    // ---------- running SQL ----------

    @Test
    void runsStatementsInOrder()
        throws Exception
    {
        SqlStatements.execute(
            connection,
            "INSERT INTO Parent VALUES ('p2')",
            "UPDATE Parent SET Id = 'p3' WHERE Id = 'p2'"
        );

        assertEquals(1, count("SELECT COUNT(*) FROM Parent WHERE Id = 'p3'"));
    }

    @Test
    void runsAScriptOfSeveralStatements()
        throws Exception
    {
        SqlStatements.executeScript(
            connection,
            "INSERT INTO Parent VALUES ('p2'); INSERT INTO Parent VALUES ('p3');"
        );

        assertEquals(3, count("SELECT COUNT(*) FROM Parent"));
    }

    @Test
    void tellsWhetherAQueryReturnsAnyRow()
        throws Exception
    {
        assertTrue(SqlStatements.returnsAnyRow(connection, "SELECT 1 FROM Parent WHERE Id = 'p1'"));
        assertFalse(SqlStatements.returnsAnyRow(connection, "SELECT 1 FROM Parent WHERE Id = 'none'"));
    }

    // ---------- transactions ----------

    @Test
    void keepsAllOfTheWorkWhenItSucceeds()
        throws Exception
    {
        Transactions.inTransaction(
            connection,
            () -> SqlStatements.execute(
                connection,
                "INSERT INTO Parent VALUES ('p2')",
                "INSERT INTO Parent VALUES ('p3')"
            )
        );

        assertEquals(3, count("SELECT COUNT(*) FROM Parent"));
    }

    @Test
    void keepsNoneOfTheWorkWhenItFails()
        throws Exception
    {
        assertThrows(
            SQLException.class,
            () -> Transactions.inTransaction(
                connection,
                () -> SqlStatements.execute(
                    connection,
                    "INSERT INTO Parent VALUES ('p2')",
                    "INSERT INTO Parent VALUES ('p1')"
                )
            )
        );

        assertEquals(0, count("SELECT COUNT(*) FROM Parent WHERE Id = 'p2'"));
    }

    // ---------- orphaned rows ----------

    @Test
    void theOrphanConditionMatchesOnlyRowsWithoutAParent()
        throws Exception
    {
        assertEquals(
            4,
            count("SELECT COUNT(*) FROM Child WHERE " + OrphanCondition.of(CHILD, CHILD_TO_PARENT, PARENT))
        );
        assertEquals(
            0,
            count(
                "SELECT COUNT(*) FROM Child WHERE Id = 'c1' AND "
                + OrphanCondition.of(CHILD, CHILD_TO_PARENT, PARENT)
            )
        );
    }

    @Test
    void removesTheMatchedRowsAndKeepsAFewOfTheirKeys()
        throws Exception
    {
        final RemovedRows removed = new ViolationRemover(connection).deleteWhere(
            CHILD,
            OrphanCondition.of(CHILD, CHILD_TO_PARENT, PARENT)
        );

        assertEquals(4, removed.count());
        assertTrue(removed.sampleKeys().size() <= RemovedRows.SAMPLE_KEYS);
        assertTrue(Set.of("c2", "c3", "c4", "c5").containsAll(removed.sampleKeys()));
        assertEquals(1, count("SELECT COUNT(*) FROM Child"));
    }

    @Test
    void removesNothingWhenNoRowMatches()
        throws Exception
    {
        final RemovedRows removed = new ViolationRemover(connection).deleteWhere(CHILD, "Id = 'none'");

        assertEquals(0, removed.count());
        assertTrue(removed.sampleKeys().isEmpty());
        assertEquals(5, count("SELECT COUNT(*) FROM Child"));
    }

    // ---------- reading the catalogue ----------

    @Test
    void readsATablesForeignKeys()
        throws Exception
    {
        try (Statement st = connection.createStatement()) {
            assertEquals(List.of(CHILD_TO_PARENT), ForeignKeyReader.read(st, "Child"));
            assertTrue(ForeignKeyReader.read(st, "Parent").isEmpty());
        }
    }

    @Test
    void readsATablesColumnsRequiredColumnsAndKey()
        throws Exception
    {
        try (Statement st = connection.createStatement()) {
            assertEquals(
                new TableColumns(List.of("Id", "ParentId"), Set.of("Id"), List.of("Id")),
                ColumnReader.read(st, "Child")
            );
        }
    }
}
