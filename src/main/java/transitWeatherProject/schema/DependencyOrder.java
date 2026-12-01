package transitWeatherProject.schema;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.schema.exceptions.ForeignKeyCycleException;
import transitWeatherProject.schema.exceptions.ForeignKeyToMissingTableException;

final class DependencyOrder {

    private DependencyOrder() {
    }

    static List<TableSchema> parentsFirst(Map<String, TableSchema> tables)
            throws ForeignKeyToMissingTableException, ForeignKeyCycleException {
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
