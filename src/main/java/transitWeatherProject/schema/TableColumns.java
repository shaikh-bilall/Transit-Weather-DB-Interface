package transitWeatherProject.schema;

import java.util.List;
import java.util.Set;

record TableColumns(List<String> names, Set<String> required, List<String> primaryKey,
                    List<String> nullableKey) {
}
