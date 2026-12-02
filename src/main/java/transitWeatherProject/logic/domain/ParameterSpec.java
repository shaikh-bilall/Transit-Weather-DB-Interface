package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;
import java.math.BigDecimal;
import java.util.Optional;

/**
 * One logical parameter of a query. Only numbers have bounds; a date or time range
 * defaults to the first or last value in the data instead.
 *
 * <p>{@code knownValues} is the column a value must come from. Text must be one of
 * that column's values, since anything else can only match nothing. A date range
 * must reach into that column's dates: a first date no later than the last of them,
 * and a last date no earlier than the first.
 */
public record ParameterSpec(String name, String label, ParameterType type,
                            Optional<BigDecimal> minimum, Optional<BigDecimal> maximum,
                            Optional<ColumnRef> knownValues) {

    public ParameterSpec {
        checkParameterSpec(name, label, type, minimum, maximum, knownValues);
    }

    public ParameterSpec(String name, String label, ParameterType type,
                         Optional<BigDecimal> minimum, Optional<BigDecimal> maximum) {
        this(name, label, type, minimum, maximum, Optional.empty());
    }

    public ParameterSpec(String name, String label, ParameterType type) {
        this(name, label, type, Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static void checkParameterSpec(String name, String label, ParameterType type,
                                           Optional<BigDecimal> minimum, Optional<BigDecimal> maximum,
                                           Optional<ColumnRef> knownValues) {
        Preconditions.checkNotNull(name, "ParameterSpec: name must not be null");
        Preconditions.checkNotNull(label, "ParameterSpec: label must not be null");
        Preconditions.checkNotNull(type, "ParameterSpec: type must not be null");
        Preconditions.checkNotNull(minimum, "ParameterSpec: minimum must not be null");
        Preconditions.checkNotNull(maximum, "ParameterSpec: maximum must not be null");
        Preconditions.checkNotNull(knownValues, "ParameterSpec: knownValues must not be null");
        boolean numeric = type == ParameterType.INTEGER || type == ParameterType.DECIMAL;
        Preconditions.checkArgument(numeric || (minimum.isEmpty() && maximum.isEmpty()),
                "ParameterSpec: only numbers have bounds");
        Preconditions.checkArgument(minimum.isEmpty() || maximum.isEmpty()
                || minimum.get().compareTo(maximum.get()) <= 0, "ParameterSpec: minimum must not exceed maximum");
        Preconditions.checkArgument(knownValues.isEmpty() || type == ParameterType.TEXT
                || type == ParameterType.DATE, "ParameterSpec: only text and dates have known values");
    }
}
