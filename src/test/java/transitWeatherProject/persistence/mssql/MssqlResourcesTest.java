package transitWeatherProject.persistence.mssql;

import org.junit.jupiter.api.Test;

import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.persistence.common.NamedParameters;
import transitWeatherProject.persistence.common.QueryDefinition;
import transitWeatherProject.persistence.common.QueryDefinitions;
import transitWeatherProject.utils.ClasspathResources;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the T-SQL resources without a server: their shape, not how SQL Server runs them.
 */
class MssqlResourcesTest {

    // Returns every predefined and browse query's identifier.
    private static List<String> everyQueryId()
        throws Exception
    {
        final List<String> ids = new ArrayList<>(QueryDefinitions.ids(QueryDefinitions.PREDEFINED));
        ids.addAll(QueryDefinitions.ids(QueryDefinitions.BROWSE));
        return ids;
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
    void scriptsSplitAtGoLinesAndSkipEmptyBatches()
        throws Exception
    {
        assertEquals(
            List.of("SELECT 1;\n", "\nSELECT 'GO here';\n"),
            TsqlScripts.batches("SELECT 1;\nGO\nSELECT 'GO here';\n  go  \n-- only a comment\nGO\n")
        );

        final List<String> schema = TsqlScripts.batches(ClasspathResources.readUtf8(TsqlScripts.SCHEMA));
        assertEquals(4, schema.size());
        assertTrue(
            schema.get(2).strip().startsWith("-- Classifies") && schema.get(2).contains("CREATE TRIGGER"),
            schema.get(2)
        );
        assertEquals(1, TsqlScripts.batches(ClasspathResources.readUtf8(TsqlScripts.INDEXES)).size());
    }

    // ---------- queries ----------

    @Test
    void everyQueryHasATsqlVersionWithTheSameParameters()
        throws Exception
    {
        for (String id : everyQueryId()) {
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
    }

    // ---------- schema names ----------

    @Test
    void everyTableIsNamedWithTheSchemaPlaceholder()
        throws Exception
    {
        final Pattern bareTable = Pattern.compile(
            "(?i)\\b(FROM|JOIN|INTO|REFERENCES|TABLE|ON)\\s+("
            + String.join("|", TsqlScripts.schemaTables()) + ")\\b"
        );
        final List<String> resources = new ArrayList<>(List.of(TsqlScripts.SCHEMA, TsqlScripts.INDEXES));
        for (String id : everyQueryId()) {
            resources.add("/mssql/queries/" + id + ".sql");
        }

        for (String resource : resources) {
            final String sql = ClasspathResources.readUtf8(resource).replaceAll("--[^\\n]*", "");
            assertTrue(sql.contains(MssqlSchemaNames.PLACEHOLDER + "."), resource);
            final Matcher bare = bareTable.matcher(sql);
            assertFalse(bare.find(), () -> resource + ": " + bare.group());
        }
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
