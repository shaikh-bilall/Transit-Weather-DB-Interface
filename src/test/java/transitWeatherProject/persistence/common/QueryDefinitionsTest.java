package transitWeatherProject.persistence.common;

import org.junit.jupiter.api.Test;

import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.ParameterType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Reads the test-only query specs under the test resources, and one menu query.
 */
class QueryDefinitionsTest {

    private static final int STAGE_5_QUERIES = 25;
    private static final int TABLES = 8;

    // ---------- menus ----------

    @Test
    void thePredefinedMenuListsEveryStage5Query()
        throws Exception
    {
        assertEquals(STAGE_5_QUERIES, QueryDefinitions.ids(QueryDefinitions.PREDEFINED).size());
    }

    @Test
    void theBrowseMenuListsOneQueryPerTable()
        throws Exception
    {
        assertEquals(TABLES, QueryDefinitions.ids(QueryDefinitions.BROWSE).size());
    }

    @Test
    void everyQueryOnAMenuHasASpec()
        throws Exception
    {
        final List<String> ids = new ArrayList<>(QueryDefinitions.ids(QueryDefinitions.PREDEFINED));
        ids.addAll(QueryDefinitions.ids(QueryDefinitions.BROWSE));

        for (String id : ids) {
            assertEquals(id, QueryDefinitions.read(id).id());
        }
    }

    // ---------- specs ----------

    @Test
    void readsTheTitleDescriptionAndParameters()
        throws Exception
    {
        final QueryDefinition stops = QueryDefinitions.read("TestStops");

        assertEquals("TestStops", stops.id());
        assertEquals("Stops in a neighbourhood", stops.title());
        assertEquals(
            "Bus stops at or north of a latitude, optionally in one neighbourhood.",
            stops.description()
        );
        assertEquals(
            List.of(
                new ParameterSpec("Neighborhood", "Neighbourhood", ParameterType.TEXT),
                new ParameterSpec(
                    "MinLatitude",
                    "Lowest latitude",
                    ParameterType.DECIMAL,
                    Optional.of(new BigDecimal("-90")),
                    Optional.of(new BigDecimal("90"))
                )
            ),
            stops.parameters()
        );
    }

    @Test
    void namesTheParametersInOrder()
        throws Exception
    {
        assertEquals(
            List.of("FirstDate", "LastDate", "From", "MaxHours"),
            QueryDefinitions.read("TestWeather").parameterNames()
        );
    }

    @Test
    void readsWhereEachDefaultComesFrom()
        throws Exception
    {
        assertEquals(
            List.of(
                Optional.of(new DefaultSource.ColumnEnd(false, "TimeAndWeather", "Date")),
                Optional.of(new DefaultSource.ColumnEnd(true, "TimeAndWeather", "Date")),
                Optional.of(new DefaultSource.ColumnEnd(false, "TimeAndWeather", "Time")),
                Optional.empty()
            ),
            QueryDefinitions.read("TestWeather").defaults()
        );
    }

    @Test
    void readsAFixedDefault()
        throws Exception
    {
        assertEquals(
            Optional.of(new DefaultSource.Fixed("3.0")),
            QueryDefinitions.read("Q10").defaults().getFirst()
        );
    }

    // ---------- definitions ----------

    @Test
    void aDefinitionKeepsItsOwnCopyOfTheParametersAndDefaults() {
        final List<ParameterSpec> parameters = new ArrayList<>(
            List.of(new ParameterSpec("Route", "Route", ParameterType.TEXT))
        );
        final List<Optional<DefaultSource>> defaults = new ArrayList<>(List.of(Optional.empty()));

        final QueryDefinition definition = new QueryDefinition("Q", "T", "D", parameters, defaults);
        parameters.clear();
        defaults.clear();

        assertEquals(List.of("Route"), definition.parameterNames());
        assertEquals(1, definition.defaults().size());
        assertThrows(
            UnsupportedOperationException.class,
            () -> definition.parameters().clear()
        );
        assertThrows(
            UnsupportedOperationException.class,
            () -> definition.defaults().clear()
        );
    }
}
