package transitWeatherProject.schema;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import transitWeatherProject.exceptions.SchemaException;

final class DependencyOrder {

    private DependencyOrder() {
    }

    static List<TableSchema> parentsFirst(Map<String, TableSchema> tables) {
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
            requireProgress(progress, tables);
        }
        return ordered;
    }

    private static boolean parentsArePlaced(TableSchema table, Set<String> placed) {
        for (String parent : table.references) {
            if (!parent.equalsIgnoreCase(table.name) && !placed.contains(parent)) {
                return false;
            }
        }
        return true;
    }

    private static void requireProgress(boolean progress, Map<String, TableSchema> tables) {
        if (!progress) {
            throw new SchemaException("Foreign keys form a cycle among tables " + tables.keySet()
                    + "; cannot choose a load order.");
        }
    }
}
