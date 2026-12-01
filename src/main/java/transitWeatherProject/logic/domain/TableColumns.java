package transitWeatherProject.logic.domain;

import java.util.List;
import java.util.Set;

public record TableColumns(List<String> names, Set<String> required, List<String> primaryKey) {
}
