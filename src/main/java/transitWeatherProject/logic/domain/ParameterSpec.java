package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * One parameter of a query, as the user is asked for it.
 *
 * @param name        the name the query refers to it by
 * @param label       the name shown to the user
 * @param type        the kind of value it takes
 * @param minimum     the smallest value allowed, for a number
 * @param maximum     the largest value allowed, for a number
 * @param knownValues the column its values come from, for text or a date
 */
public record ParameterSpec(
    String name,
    String label,
    ParameterType type,
    Optional<BigDecimal> minimum,
    Optional<BigDecimal> maximum,
    Optional<ColumnRef> knownValues
) {

    /**
     * Stores one parameter.
     *
     * @param name        the name the query refers to it by
     * @param label       the name shown to the user
     * @param type        the kind of value it takes
     * @param minimum     the smallest value allowed, for a number
     * @param maximum     the largest value allowed, for a number
     * @param knownValues the column its values come from, for text or a date
     */
    public ParameterSpec {
        checkParameterSpec(
            name,
            label,
            type,
            minimum,
            maximum,
            knownValues
        );
    }

    /**
     * Stores one parameter whose values don't come from a column.
     *
     * @param name    the name the query refers to it by
     * @param label   the name shown to the user
     * @param type    the kind of value it takes
     * @param minimum the smallest value allowed, for a number
     * @param maximum the largest value allowed, for a number
     */
    public ParameterSpec(
        final String name,
        final String label,
        final ParameterType type,
        final Optional<BigDecimal> minimum,
        final Optional<BigDecimal> maximum
    ) {
        this(
            name,
            label,
            type,
            minimum,
            maximum,
            Optional.empty()
        );
    }

    /**
     * Stores one parameter without bounds or a column its values come from.
     *
     * @param name  the name the query refers to it by
     * @param label the name shown to the user
     * @param type  the kind of value it takes
     */
    public ParameterSpec(
        final String name,
        final String label,
        final ParameterType type
    ) {
        this(
            name,
            label,
            type,
            Optional.empty(),
            Optional.empty(),
            Optional.empty()
        );
    }

    // Checks that only numbers have bounds, the bounds are in order,
    // and only text and dates have a column their values come from.
    private static void checkParameterSpec(
        final String name,
        final String label,
        final ParameterType type,
        final Optional<BigDecimal> minimum,
        final Optional<BigDecimal> maximum,
        final Optional<ColumnRef> knownValues
    ) {
        Preconditions.checkNotNull(
            name,
            "ParameterSpec: name must not be null"
        );
        Preconditions.checkNotNull(
            label,
            "ParameterSpec: label must not be null"
        );
        Preconditions.checkNotNull(
            type,
            "ParameterSpec: type must not be null"
        );
        Preconditions.checkNotNull(
            minimum,
            "ParameterSpec: minimum must not be null"
        );
        Preconditions.checkNotNull(
            maximum,
            "ParameterSpec: maximum must not be null"
        );
        Preconditions.checkNotNull(
            knownValues,
            "ParameterSpec: knownValues must not be null"
        );

        final boolean numeric = type == ParameterType.INTEGER || type == ParameterType.DECIMAL;
        Preconditions.checkArgument(
            numeric || (minimum.isEmpty() && maximum.isEmpty()),
            "ParameterSpec: only numbers have bounds"
        );
        Preconditions.checkArgument(
            minimum.isEmpty() ||
            maximum.isEmpty() ||
            minimum.get().compareTo(maximum.get()) <= 0,
            "ParameterSpec: minimum must not exceed maximum"
        );
        Preconditions.checkArgument(
            knownValues.isEmpty() ||
            type == ParameterType.TEXT ||
            type == ParameterType.DATE,
            "ParameterSpec: only text and dates have known values"
        );
    }
}
