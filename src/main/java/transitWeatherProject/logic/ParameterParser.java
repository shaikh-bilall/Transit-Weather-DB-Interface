package transitWeatherProject.logic;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.exceptions.ValueAboveMaximumException;
import transitWeatherProject.logic.exceptions.ValueBelowMinimumException;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * Turns what the user typed into a parameter's value.
 */
final class ParameterParser {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd")
        .withResolverStyle(ResolverStyle.STRICT);

    // Prevents instantiation.
    private ParameterParser() {
    }

    /**
     * Turns what the user typed into a value of the parameter's type.
     *
     * @param parameter the parameter
     * @param input     what the user typed
     * @return the value, or {@code null} for blank text
     * @throws ValueNotADateException if the parameter is a date and the input isn't one
     * @throws ValueNotATimeException if the parameter is a time and the input isn't one
     * @throws ValueNotAWholeNumberException if the parameter is an integer and the input isn't one
     * @throws ValueNotADecimalNumberException if the parameter is a decimal and the input isn't a number
     * @throws ValueBelowMinimumException if the number is below the parameter's minimum
     * @throws ValueAboveMaximumException if the number is above the parameter's maximum
     */
    static Object parse(
        final ParameterSpec parameter,
        final String input
    )
        throws ValueNotADateException,
        ValueNotATimeException,
        ValueNotAWholeNumberException,
        ValueNotADecimalNumberException,
        ValueBelowMinimumException,
        ValueAboveMaximumException
    {
        Preconditions.checkNotNull(
            parameter,
            "ParameterParser.parse: parameter must not be null"
        );
        Preconditions.checkNotNull(
            input,
            "ParameterParser.parse: input must not be null"
        );

        final String value = input.strip();
        return switch (parameter.type()) {
            case DATE -> date(value);
            case TIME -> time(value);
            case INTEGER -> withinBounds(parameter, wholeNumber(value));
            case DECIMAL -> withinBounds(parameter, decimalNumber(value));
            case TEXT -> (value.isEmpty()) ? null : value;
        };
    }

    // Reads a date.
    private static LocalDate date(
        final String value
    )
        throws ValueNotADateException
    {
        final LocalDate date;
        try {
            date = LocalDate.parse(value, DATE);
        } catch (DateTimeParseException notADate) {
            throw new ValueNotADateException();
        }
        return date;
    }

    // Reads a time of day.
    private static LocalTime time(
        final String value
    )
        throws ValueNotATimeException
    {
        final LocalTime time;
        try {
            time = LocalTime.parse(value, DateTimeFormatter.ISO_LOCAL_TIME);
        } catch (DateTimeParseException notATime) {
            throw new ValueNotATimeException();
        }
        return time;
    }

    // Reads a whole number.
    private static long wholeNumber(
        final String value
    )
        throws ValueNotAWholeNumberException
    {
        final long number;
        try {
            number = Long.parseLong(value);
        } catch (NumberFormatException notAWholeNumber) {
            throw new ValueNotAWholeNumberException();
        }
        return number;
    }

    // Reads a decimal number.
    private static BigDecimal decimalNumber(
        final String value
    )
        throws ValueNotADecimalNumberException
    {
        final BigDecimal number;
        try {
            number = new BigDecimal(value);
        } catch (NumberFormatException notANumber) {
            throw new ValueNotADecimalNumberException();
        }
        return number;
    }

    // Checks that a whole number is within the parameter's bounds.
    private static long withinBounds(
        final ParameterSpec parameter,
        final long value
    )
        throws ValueBelowMinimumException,
        ValueAboveMaximumException
    {
        withinBounds(parameter, BigDecimal.valueOf(value));
        return value;
    }

    // Checks that a number is within the parameter's bounds.
    private static BigDecimal withinBounds(
        final ParameterSpec parameter,
        final BigDecimal value
    )
        throws ValueBelowMinimumException,
        ValueAboveMaximumException
    {
        if (
            parameter.minimum().isPresent() &&
            value.compareTo(parameter.minimum().get()) < 0
        ) {
            throw new ValueBelowMinimumException();
        }
        if (
            parameter.maximum().isPresent() &&
            value.compareTo(parameter.maximum().get()) > 0
        ) {
            throw new ValueAboveMaximumException();
        }

        return value;
    }
}
