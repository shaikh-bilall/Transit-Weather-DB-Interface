package transitWeatherProject.logic.load;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.exceptions.ForeignKeyCycleException;
import transitWeatherProject.logic.exceptions.ForeignKeyToMissingTableException;

public final class DependencyOrder {

    private DependencyOrder() {
    }

    /**
     * @throws ForeignKeyToMissingTableException if a foreign key references a table that isn't in the list
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     */
    public static List<TableSchema> parentsFirst(List<TableSchema> unordered)
            throws ForeignKeyToMissingTableException, ForeignKeyCycleException {
        Preconditions.checkNotNull(unordered, "DependencyOrder.parentsFirst: unordered must not be null");
        Map<String, TableSchema> tables = new LinkedHashMap<>();
        for (TableSchema table : unordered) {
            tables.put(table.name, table);
        }
        requireReferencedTablesExist(tables);
        List<TableSchema> ordered = new ArrayList<>();
        Set<String> placed = new LinkedHashSet<>();
        while (placed.size() < tables.size()) {
            boolean progress = false;
            for (TableSchema table : tables.values()) {
                if (!placed.contains(table.name) && parentsArePlaced(table, placed)) {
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

    private static void requireReferencedTablesExist(Map<String, TableSchema> tables)
            throws ForeignKeyToMissingTableException {
        for (TableSchema table : tables.values()) {
            if (!tables.keySet().containsAll(table.references)) {
                throw new ForeignKeyToMissingTableException();
            }
        }
    }

    private static boolean parentsArePlaced(TableSchema table, Set<String> placed) {
        for (String parent : table.references) {
            if (!parent.equalsIgnoreCase(table.name) && !placed.contains(parent)) {
                return false;
            }
        }
        return true;
    }
}
