package transitWeatherProject.logic;

import com.google.common.base.Preconditions;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.exceptions.ValueAboveMaximumException;
import transitWeatherProject.logic.exceptions.ValueBelowMinimumException;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;

/**
 * Turns what a person typed into a parameter's value. Dates and times are written as
 * the database stores them, {@code YYYY-MM-DD} and {@code HH:MM:SS} (or {@code HH:MM}).
 * Blank text turns an exact-match filter off.
 */
final class ParameterParser {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    private ParameterParser() {
    }

    /**
     * @throws ValueNotADateException if the parameter is a date and the input isn't one
     * @throws ValueNotATimeException if the parameter is a time and the input isn't one
     * @throws ValueNotAWholeNumberException if the parameter is an integer and the input isn't one
     * @throws ValueNotADecimalNumberException if the parameter is a decimal and the input isn't a number
     * @throws ValueBelowMinimumException if the number is below the parameter's minimum
     * @throws ValueAboveMaximumException if the number is above the parameter's maximum
     */
    static Object parse(ParameterSpec parameter, String input)
            throws ValueNotADateException, ValueNotATimeException, ValueNotAWholeNumberException,
            ValueNotADecimalNumberException, ValueBelowMinimumException, ValueAboveMaximumException {
        Preconditions.checkNotNull(parameter, "ParameterParser.parse: parameter must not be null");
        Preconditions.checkNotNull(input, "ParameterParser.parse: input must not be null");
        String value = input.strip();
        return switch (parameter.type()) {
            case DATE -> date(value);
            case TIME -> time(value);
            case INTEGER -> withinBounds(parameter, wholeNumber(value));
            case DECIMAL -> withinBounds(parameter, decimalNumber(value));
            case TEXT -> value.isEmpty() ? null : value;
        };
    }

    private static LocalDate date(String value) throws ValueNotADateException {
        try {
            return LocalDate.parse(value, DATE);
        } catch (DateTimeParseException notADate) {
            throw new ValueNotADateException();
        }
    }

    private static LocalTime time(String value) throws ValueNotATimeException {
        try {
            return LocalTime.parse(value, DateTimeFormatter.ISO_LOCAL_TIME);
        } catch (DateTimeParseException notATime) {
            throw new ValueNotATimeException();
        }
    }

    private static long wholeNumber(String value) throws ValueNotAWholeNumberException {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException notAWholeNumber) {
            throw new ValueNotAWholeNumberException();
        }
    }

    private static BigDecimal decimalNumber(String value) throws ValueNotADecimalNumberException {
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException notANumber) {
            throw new ValueNotADecimalNumberException();
        }
    }

    private static long withinBounds(ParameterSpec parameter, long value)
            throws ValueBelowMinimumException, ValueAboveMaximumException {
        withinBounds(parameter, BigDecimal.valueOf(value));
        return value;
    }

    private static BigDecimal withinBounds(ParameterSpec parameter, BigDecimal value)
            throws ValueBelowMinimumException, ValueAboveMaximumException {
        if (parameter.minimum().isPresent() && value.compareTo(parameter.minimum().get()) < 0) {
            throw new ValueBelowMinimumException();
        }
        if (parameter.maximum().isPresent() && value.compareTo(parameter.maximum().get()) > 0) {
            throw new ValueAboveMaximumException();
        }
        return value;
    }
}
