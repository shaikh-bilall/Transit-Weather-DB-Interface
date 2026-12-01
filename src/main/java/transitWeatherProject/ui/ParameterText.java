package transitWeatherProject.ui;

import com.google.common.base.Preconditions;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import transitWeatherProject.logic.domain.ParameterSpec;

/**
 * How a parameter is shown in a prompt: its label, the form its value is written in,
 * and its current value. A text filter without a value matches everything.
 */
final class ParameterText {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private ParameterText() {
    }

    static String prompt(ParameterSpec parameter, Object value) {
        Preconditions.checkNotNull(parameter, "ParameterText.prompt: parameter must not be null");
        return String.format("  %s (%s) [%s]: ", parameter.label(), form(parameter), value(value));
    }

    static String form(ParameterSpec parameter) {
        String form = switch (parameter.type()) {
            case DATE -> "YYYY-MM-DD";
            case TIME -> "HH:MM or HH:MM:SS";
            case INTEGER -> "whole number";
            case DECIMAL -> "number";
            case TEXT -> "exact value, blank for any";
        };
        return form + bounds(parameter);
    }

    static String value(Object value) {
        return switch (value) {
            case null -> "any";
            case LocalTime time -> time.format(TIME);
            case BigDecimal number -> number.toPlainString();
            default -> value.toString();
        };
    }

    private static String bounds(ParameterSpec parameter) {
        if (parameter.minimum().isPresent() && parameter.maximum().isPresent()) {
            return " from " + parameter.minimum().get().toPlainString() + " to "
                    + parameter.maximum().get().toPlainString();
        }
        if (parameter.minimum().isPresent()) {
            return ", at least " + parameter.minimum().get().toPlainString();
        }
        if (parameter.maximum().isPresent()) {
            return ", at most " + parameter.maximum().get().toPlainString();
        }
        return "";
    }
}
