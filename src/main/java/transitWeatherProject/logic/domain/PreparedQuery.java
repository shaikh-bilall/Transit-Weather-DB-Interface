package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A query in one database's SQL, with a current value for each logical parameter.
 *
 * <p>A logical parameter can fill more than one placeholder: an exact-match filter
 * is written {@code (? IS NULL OR col = ?)}, so its value is bound twice. The binding
 * order names, for each placeholder in turn, the logical parameter it takes. A null
 * value means the filter is off.
 *
 * <p>The row limit is a placeholder too, marked in the binding order rather than
 * being a logical parameter, because where it falls in the SQL differs between
 * databases.
 */
public record PreparedQuery(String id, String title, String description, String sql,
                            List<ParameterSpec> parameters, List<Object> values, List<Integer> bindingOrder) {

    public static final int ROW_LIMIT = -1;

    public PreparedQuery {
        checkPreparedQuery(id, title, description, sql, parameters, values, bindingOrder);
        parameters = List.copyOf(parameters);
        values = Collections.unmodifiableList(new ArrayList<>(values));
        bindingOrder = List.copyOf(bindingOrder);
    }

    public PreparedQuery withValue(int index, Object value) {
        Preconditions.checkElementIndex(index, values.size(), "PreparedQuery.withValue: index");
        List<Object> changed = new ArrayList<>(values);
        changed.set(index, value);
        return new PreparedQuery(id, title, description, sql, parameters, changed, bindingOrder);
    }

    private static void checkPreparedQuery(String id, String title, String description, String sql,
                                           List<ParameterSpec> parameters, List<Object> values,
                                           List<Integer> bindingOrder) {
        Preconditions.checkNotNull(id, "PreparedQuery: id must not be null");
        Preconditions.checkNotNull(title, "PreparedQuery: title must not be null");
        Preconditions.checkNotNull(description, "PreparedQuery: description must not be null");
        Preconditions.checkNotNull(sql, "PreparedQuery: sql must not be null");
        Preconditions.checkNotNull(parameters, "PreparedQuery: parameters must not be null");
        Preconditions.checkNotNull(values, "PreparedQuery: values must not be null");
        Preconditions.checkNotNull(bindingOrder, "PreparedQuery: bindingOrder must not be null");
        Preconditions.checkArgument(values.size() == parameters.size(),
                "PreparedQuery: one value per parameter");
        Preconditions.checkArgument(Collections.frequency(bindingOrder, ROW_LIMIT) == 1,
                "PreparedQuery: bindingOrder must place the row limit exactly once");
        for (Integer parameter : bindingOrder) {
            Preconditions.checkNotNull(parameter, "PreparedQuery: bindingOrder entries must not be null");
            if (parameter != ROW_LIMIT) {
                Preconditions.checkElementIndex(parameter, parameters.size(), "PreparedQuery: bindingOrder entry");
            }
        }
    }
}
