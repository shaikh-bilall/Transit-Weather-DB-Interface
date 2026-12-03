package transitWeatherProject.logic.domain;

import java.util.List;
import java.util.Set;

/**
 * The columns of one table.
 *
 * @param names      the names of every column, in order
 * @param required   the columns that must have a value
 * @param primaryKey the columns of the primary key, in order
 */
public record TableColumns(
    List<String> names,
    Set<String> required,
    List<String> primaryKey
) {
}
