package transitWeatherProject.logic.load;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.exceptions.ForeignKeyCycleException;
import transitWeatherProject.logic.exceptions.ForeignKeyToMissingTableException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Orders tables so that every table comes after the tables it references.
 */
public final class DependencyOrder {

    // Prevents instantiation.
    private DependencyOrder() {
    }

    /**
     * Orders tables so that every table comes after the tables it references.
     *
     * @param unordered the tables, in any order
     * @return the same tables, parents first
     * @throws ForeignKeyToMissingTableException if a foreign key references a table that isn't in the list
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     */
    public static List<TableSchema> parentsFirst(
        final List<TableSchema> unordered
    )
        throws ForeignKeyToMissingTableException,
        ForeignKeyCycleException
    {
        Preconditions.checkNotNull(
            unordered,
            "DependencyOrder.parentsFirst: unordered must not be null"
        );

        final Map<String, TableSchema> tables = new LinkedHashMap<>();
        for (TableSchema table : unordered) {
            tables.put(table.name, table);
        }
        requireReferencedTablesExist(tables);

        final List<TableSchema> ordered = new ArrayList<>();
        final Set<String> placed = new LinkedHashSet<>();
        while (placed.size() < tables.size()) {
            boolean progress = false;
            for (TableSchema table : tables.values()) {
                if (
                    !placed.contains(table.name) &&
                    parentsArePlaced(table, placed)
                ) {
                    ordered.add(table);
                    placed.add(table.name);
                    progress = true;
                }
            }
            if (!progress) {
                throw new ForeignKeyCycleException();
            }
        }

        return ordered;
    }

    // Checks that every referenced table is in the list.
    private static void requireReferencedTablesExist(
        final Map<String, TableSchema> tables
    )
        throws ForeignKeyToMissingTableException
    {
        for (TableSchema table : tables.values()) {
            if (!tables.keySet().containsAll(table.references)) {
                throw new ForeignKeyToMissingTableException();
            }
        }
    }

    // Tells whether every table a table references, other than itself, is already placed.
    private static boolean parentsArePlaced(
        final TableSchema table,
        final Set<String> placed
    ) {
        boolean parentsArePlaced = true;
        for (String parent : table.references) {
            if (
                !parent.equalsIgnoreCase(table.name) &&
                !placed.contains(parent)
            ) {
                parentsArePlaced = false;
            }
        }
        return parentsArePlaced;
    }
}
