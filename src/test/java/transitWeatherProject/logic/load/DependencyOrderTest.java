package transitWeatherProject.logic.load;

import org.junit.jupiter.api.Test;

import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.TableColumns;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.exceptions.ForeignKeyCycleException;
import transitWeatherProject.logic.exceptions.ForeignKeyToMissingTableException;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DependencyOrderTest {

    // A table with one key column that references each of the given parents.
    private static TableSchema table(
        final String name,
        final String... parents
    ) {
        final List<ForeignKey> foreignKeys = new ArrayList<>();
        for (String parent : parents) {
            foreignKeys.add(new ForeignKey(parent, List.of(parent + "Id"), List.of()));
        }
        return new TableSchema(
            name,
            new TableColumns(List.of("Id"), Set.of("Id"), List.of("Id")),
            foreignKeys
        );
    }

    // Checks that every table comes after the tables it references.
    private static void assertParentsFirst(
        final List<TableSchema> ordered
    ) {
        final List<String> placed = new ArrayList<>();
        for (TableSchema table : ordered) {
            for (String parent : table.references) {
                assertTrue(placed.contains(parent), table.name + " comes before its parent " + parent);
            }
            placed.add(table.name);
        }
    }

    // ---------- ordering ----------

    @Test
    void everyTableComesAfterTheTablesItReferences()
        throws Exception
    {
        final List<TableSchema> unordered = List.of(
            table("Performance", "StoppedAt", "TimeAndWeather"),
            table("StoppedAt", "BusRoute", "BusStop"),
            table("BusStop", "Neighborhood"),
            table("BusRoute"),
            table("TimeAndWeather"),
            table("Neighborhood")
        );

        final List<TableSchema> ordered = DependencyOrder.parentsFirst(unordered);

        assertParentsFirst(ordered);
    }

    @Test
    void returnsTheSameTables()
        throws Exception
    {
        final List<TableSchema> unordered = List.of(
            table("Child", "Parent"),
            table("Parent"),
            table("Other")
        );

        final List<TableSchema> ordered = DependencyOrder.parentsFirst(unordered);

        assertEquals(Set.copyOf(unordered), Set.copyOf(ordered));
        assertEquals(unordered.size(), ordered.size());
    }

    @Test
    void anEmptyListStaysEmpty()
        throws Exception
    {
        assertEquals(List.of(), DependencyOrder.parentsFirst(List.of()));
    }

    // ---------- foreign keys that can't be ordered ----------

    @Test
    void rejectsAForeignKeyToATableNotInTheList() {
        final List<TableSchema> unordered = List.of(table("Child", "Missing"));

        assertThrows(
            ForeignKeyToMissingTableException.class,
            () -> DependencyOrder.parentsFirst(unordered)
        );
    }

    @Test
    void rejectsForeignKeysThatFormACycle() {
        final List<TableSchema> unordered = List.of(
            table("A", "C"),
            table("B", "A"),
            table("C", "B")
        );

        assertThrows(
            ForeignKeyCycleException.class,
            () -> DependencyOrder.parentsFirst(unordered)
        );
    }
}
