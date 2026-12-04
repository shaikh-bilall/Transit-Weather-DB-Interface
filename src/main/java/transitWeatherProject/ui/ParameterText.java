package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.ParameterSpec;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * How a parameter is shown in a prompt.
 */
final class ParameterText {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    // Prevents instantiation.
    private ParameterText() {
    }

    /**
     * Returns the prompt for one parameter.
     *
     * @param parameter the parameter
     * @param value     its current value
     * @return the prompt
     */
    static String prompt(
        final ParameterSpec parameter,
        final Object value
    ) {
        Preconditions.checkNotNull(
            parameter,
            "ParameterText.prompt: parameter must not be null"
        );

        return String.format("  %s (%s) [%s]: ", parameter.label(), form(parameter), value(value));
    }

    /**
     * Describes how a parameter's value is written.
     *
     * @param parameter the parameter
     * @return the description, with the parameter's bounds
     */
    static String form(
        final ParameterSpec parameter
    ) {
        final String form = switch (parameter.type()) {
            case DATE -> "YYYY-MM-DD";
            case TIME -> "HH:MM or HH:MM:SS";
            case INTEGER -> "whole number";
            case DECIMAL -> "number";
            case TEXT -> "exact value, blank for any";
        };
        return form + bounds(parameter);
    }

    /**
     * Writes a parameter's value as it's shown.
     *
     * @param value the value, or {@code null} for none
     * @return the value as text
     */
    static String value(
        final Object value
    ) {
        return switch (value) {
            case null -> "any";
            case LocalTime time -> time.format(TIME);
            case BigDecimal number -> number.toPlainString();
            default -> value.toString();
        };
    }

    // Describes a number's bounds, if it has any.
    private static String bounds(
        final ParameterSpec parameter
    ) {
        final String bounds;
        if (
            parameter.minimum().isPresent() &&
            parameter.maximum().isPresent()
        ) {
            bounds = " from " + parameter.minimum().get().toPlainString() + " to "
                + parameter.maximum().get().toPlainString();
        } else if (parameter.minimum().isPresent()) {
            bounds = ", at least " + parameter.minimum().get().toPlainString();
        } else if (parameter.maximum().isPresent()) {
            bounds = ", at most " + parameter.maximum().get().toPlainString();
        } else {
            bounds = "";
        }
        return bounds;
    }
}
