package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A query in one database's SQL, with a current value for each of its parameters.
 *
 * @param id           the query's identifier
 * @param title        the query's name as shown in a menu
 * @param description  what the query answers
 * @param sql          the query's SQL
 * @param parameters   the query's parameters
 * @param values       the current value of each parameter, in the same order
 * @param bindingOrder for each placeholder in the SQL, the parameter it takes, or {@link #ROW_LIMIT}
 */
public record PreparedQuery(
    String id,
    String title,
    String description,
    String sql,
    List<ParameterSpec> parameters,
    List<Object> values,
    List<Integer> bindingOrder
) {

    /**
     * Marks the placeholder that takes the row limit.
     */
    public static final int ROW_LIMIT = -1;

    /**
     * Stores a query with its current values.
     *
     * @param id           the query's identifier
     * @param title        the query's name as shown in a menu
     * @param description  what the query answers
     * @param sql          the query's SQL
     * @param parameters   the query's parameters
     * @param values       the current value of each parameter, in the same order
     * @param bindingOrder for each placeholder in the SQL, the parameter it takes, or {@link #ROW_LIMIT}
     */
    public PreparedQuery {
        checkPreparedQuery(
            id,
            title,
            description,
            sql,
            parameters,
            values,
            bindingOrder
        );

        parameters = List.copyOf(parameters);
        values = Collections.unmodifiableList(new ArrayList<>(values));
        bindingOrder = List.copyOf(bindingOrder);
    }

    /**
     * Returns this query with one parameter's value changed.
     *
     * @param index the zero-based index of the parameter
     * @param value the new value
     * @return a new query with the changed value
     */
    public PreparedQuery withValue(
        final int index,
        final Object value
    ) {
        Preconditions.checkElementIndex(
            index,
            values.size(),
            "PreparedQuery.withValue: index"
        );

        final List<Object> changed = new ArrayList<>(values);
        changed.set(index, value);

        return new PreparedQuery(
            id,
            title,
            description,
            sql,
            parameters,
            changed,
            bindingOrder
        );
    }

    // Checks that there is one value per parameter
    // and every placeholder takes a parameter or the row limit, which appears once.
    private static void checkPreparedQuery(
        final String id,
        final String title,
        final String description,
        final String sql,
        final List<ParameterSpec> parameters,
        final List<Object> values,
        final List<Integer> bindingOrder
    ) {
        Preconditions.checkNotNull(
            id,
            "PreparedQuery: id must not be null"
        );
        Preconditions.checkNotNull(
            title,
            "PreparedQuery: title must not be null"
        );
        Preconditions.checkNotNull(
            description,
            "PreparedQuery: description must not be null"
        );
        Preconditions.checkNotNull(
            sql,
            "PreparedQuery: sql must not be null"
        );
        Preconditions.checkNotNull(
            parameters,
            "PreparedQuery: parameters must not be null"
        );
        Preconditions.checkNotNull(
            values,
            "PreparedQuery: values must not be null"
        );
        Preconditions.checkNotNull(
            bindingOrder,
            "PreparedQuery: bindingOrder must not be null"
        );
        Preconditions.checkArgument(
            values.size() == parameters.size(),
            "PreparedQuery: one value per parameter"
        );
        Preconditions.checkArgument(
            Collections.frequency(bindingOrder, ROW_LIMIT) == 1,
            "PreparedQuery: bindingOrder must place the row limit exactly once"
        );

        for (Integer parameter : bindingOrder) {
            Preconditions.checkNotNull(
                parameter,
                "PreparedQuery: bindingOrder entries must not be null"
            );
            if (parameter != ROW_LIMIT) {
                Preconditions.checkElementIndex(
                    parameter,
                    parameters.size(),
                    "PreparedQuery: bindingOrder entry"
                );
            }
        }
    }
}
