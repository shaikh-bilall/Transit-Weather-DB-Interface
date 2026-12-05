package transitWeatherProject.persistence.mssql;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import transitWeatherProject.TestUtils;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.persistence.common.NamedParameters;
import transitWeatherProject.persistence.common.QueryDefinition;
import transitWeatherProject.persistence.common.QueryDefinitions;
import transitWeatherProject.utils.ClasspathResources;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the T-SQL resources without a server: their shape, not how SQL Server runs them.
 */
class MssqlResourcesTest {

    private static final int SCHEMA_BATCHES = 4;
    private static final int TRIGGER_BATCH = 2;
    private static final int INDEX_BATCHES = 1;

    // Every predefined and browse query's identifier.
    static Stream<String> queryIds()
        throws Exception
    {
        return TestUtils.everyQueryId().stream();
    }

    // Every T-SQL resource: the schema, the indexes and each query.
    static Stream<String> resources()
        throws Exception
    {
        return Stream.concat(
            Stream.of(TsqlScripts.SCHEMA, TsqlScripts.INDEXES),
            queryIds().map(id -> "/mssql/queries/" + id + ".sql")
        );
    }

    // ---------- scripts ----------

    @Test
    void theSchemaCreatesTheSameEightTables()
        throws Exception
    {
        assertEquals(
            Set.of(
                "CategoryLookUp", "TimeAndWeather", "Neighborhood", "BusStop", "BusRoute", "StoppedAt",
                "Performance", "PassUp"
            ),
            TsqlScripts.schemaTables()
        );
    }

    @Test
    void scriptsSplitAtGoLinesAndSkipEmptyBatches() {
        assertEquals(
            List.of("SELECT 1;\n", "\nSELECT 'GO here';\n"),
            TsqlScripts.batches("SELECT 1;\nGO\nSELECT 'GO here';\n  go  \n-- only a comment\nGO\n")
        );
    }

    @Test
    void theTriggerRunsInABatchOfItsOwn()
        throws Exception
    {
        final List<String> schema = TsqlScripts.batches(ClasspathResources.readUtf8(TsqlScripts.SCHEMA));

        assertEquals(SCHEMA_BATCHES, schema.size());
        assertTrue(
            schema.get(TRIGGER_BATCH).strip().startsWith("-- Classifies") &&
            schema.get(TRIGGER_BATCH).contains("CREATE TRIGGER"),
            schema.get(TRIGGER_BATCH)
        );
    }

    @Test
    void theIndexesRunInOneBatch()
        throws Exception
    {
        assertEquals(
            INDEX_BATCHES,
            TsqlScripts.batches(ClasspathResources.readUtf8(TsqlScripts.INDEXES)).size()
        );
    }

    // ---------- queries ----------

    @ParameterizedTest(name = "T-SQL version: {0}")
    @MethodSource("queryIds")
    void aQueryHasATsqlVersionWithTheSameParameters(
        final String id
    )
        throws Exception
    {
        final QueryDefinition definition = QueryDefinitions.read(id);
        final String tsql = ClasspathResources.readUtf8("/mssql/queries/" + id + ".sql");
        final String sqlite = ClasspathResources.readUtf8("/sqlite/queries/" + id + ".sql");
        final NamedParameters.PositionalSql mssql = NamedParameters.toPositional(
            tsql,
            definition.parameterNames()
        );
        final NamedParameters.PositionalSql lite = NamedParameters.toPositional(
            sqlite,
            definition.parameterNames()
        );

        assertEquals(1, Collections.frequency(mssql.bindingOrder(), PreparedQuery.ROW_LIMIT), id);
        assertEquals(new HashSet<>(lite.bindingOrder()), new HashSet<>(mssql.bindingOrder()), id);
        assertTrue(tsql.contains("SELECT TOP (:RowLimit)"), id);
        assertFalse(
            tsql.contains("LIMIT") || tsql.contains("strftime") || tsql.contains("ROUND("),
            id
        );
    }

    // ---------- schema names ----------

    @ParameterizedTest(name = "schema placeholder: {0}")
    @MethodSource("resources")
    void everyTableIsNamedWithTheSchemaPlaceholder(
        final String resource
    )
        throws Exception
    {
        final Pattern bareTable = Pattern.compile(
            "(?i)\\b(FROM|JOIN|INTO|REFERENCES|TABLE|ON)\\s+("
            + String.join("|", TsqlScripts.schemaTables()) + ")\\b"
        );
        final String sql = ClasspathResources.readUtf8(resource).replaceAll("--[^\\n]*", "");

        assertTrue(sql.contains(MssqlSchemaNames.PLACEHOLDER + "."), resource);
        final Matcher bare = bareTable.matcher(sql);
        assertFalse(bare.find(), () -> resource + ": " + bare.group());
    }

    @Test
    void theSchemaIsFilledInQuoted() {
        final MssqlSchemaNames names = new MssqlSchemaNames("student1");

        assertEquals(
            "SELECT 1 FROM [student1].Performance p",
            names.resolve("SELECT 1 FROM {schema}.Performance p")
        );
        assertEquals("[student1].[PassUp]", names.table("PassUp"));
    }
}
