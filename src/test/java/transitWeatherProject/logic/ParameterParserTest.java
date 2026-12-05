package transitWeatherProject.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.exceptions.ValueAboveMaximumException;
import transitWeatherProject.logic.exceptions.ValueBelowMinimumException;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ParameterParserTest {

    private static final ParameterSpec DATE = new ParameterSpec("D", "Date", ParameterType.DATE);
    private static final ParameterSpec TIME = new ParameterSpec("T", "Time", ParameterType.TIME);
    private static final ParameterSpec TEXT = new ParameterSpec("X", "Text", ParameterType.TEXT);
    private static final ParameterSpec HOURS = new ParameterSpec(
        "H",
        "Hours",
        ParameterType.INTEGER,
        Optional.of(BigDecimal.ONE),
        Optional.of(new BigDecimal("24"))
    );
    private static final ParameterSpec CUTOFF = new ParameterSpec(
        "C",
        "Cutoff",
        ParameterType.DECIMAL,
        Optional.of(BigDecimal.ZERO),
        Optional.of(new BigDecimal("500"))
    );
    private static final ParameterSpec ANY_NUMBER = new ParameterSpec("N", "Number", ParameterType.DECIMAL);

    // ---------- values of each type ----------

    // name, parameter, input, expected value
    static Stream<Arguments> validInputs() {
        return Stream.of(
            Arguments.of("date", DATE, "2023-09-01", LocalDate.of(2023, 9, 1)),
            Arguments.of("leap day", DATE, "2024-02-29", LocalDate.of(2024, 2, 29)),
            Arguments.of("time with seconds", TIME, "08:30:15", LocalTime.of(8, 30, 15)),
            Arguments.of("time without seconds", TIME, "08:30", LocalTime.of(8, 30)),
            Arguments.of("whole number", HOURS, "12", 12L),
            Arguments.of("decimal number", CUTOFF, "2.5", new BigDecimal("2.5")),
            Arguments.of("whole decimal number", CUTOFF, "3", new BigDecimal("3")),
            Arguments.of("negative number without bounds", ANY_NUMBER, "-97.1", new BigDecimal("-97.1")),
            Arguments.of("text", TEXT, "Downtown", "Downtown")
        );
    }

    @ParameterizedTest(name = "parses {0}")
    @MethodSource("validInputs")
    void parsesAValueOfTheParametersType(
        final String name,
        final ParameterSpec parameter,
        final String input,
        final Object expected
    )
        throws Exception
    {
        assertEquals(expected, ParameterParser.parse(parameter, input));
    }

    @ParameterizedTest(name = "blank text: \"{0}\"")
    @ValueSource(strings = {"", "   "})
    void blankTextHasNoValue(
        final String input
    )
        throws Exception
    {
        assertNull(ParameterParser.parse(TEXT, input));
    }

    // ---------- bounds ----------

    // name, parameter, input, expected value
    static Stream<Arguments> valuesOnABound() {
        return Stream.of(
            Arguments.of("whole number at its minimum", HOURS, "1", 1L),
            Arguments.of("whole number at its maximum", HOURS, "24", 24L),
            Arguments.of("decimal number at its minimum", CUTOFF, "0", new BigDecimal("0")),
            Arguments.of("decimal number at its maximum", CUTOFF, "500", new BigDecimal("500"))
        );
    }

    @ParameterizedTest(name = "accepts {0}")
    @MethodSource("valuesOnABound")
    void acceptsANumberOnItsBound(
        final String name,
        final ParameterSpec parameter,
        final String input,
        final Object expected
    )
        throws Exception
    {
        assertEquals(expected, ParameterParser.parse(parameter, input));
    }

    // ---------- values that can't be used ----------

    // name, parameter, input, expected exception
    static Stream<Arguments> invalidInputs() {
        return Stream.of(
            Arguments.of("impossible date", DATE, "2023-02-30", ValueNotADateException.class),
            Arguments.of("date in another form", DATE, "01/09/2023", ValueNotADateException.class),
            Arguments.of("text as a date", DATE, "yesterday", ValueNotADateException.class),
            Arguments.of("impossible time", TIME, "24:00", ValueNotATimeException.class),
            Arguments.of("text as a time", TIME, "noon", ValueNotATimeException.class),
            Arguments.of("decimal as a whole number", HOURS, "1.5", ValueNotAWholeNumberException.class),
            Arguments.of("text as a whole number", HOURS, "twelve", ValueNotAWholeNumberException.class),
            Arguments.of("text as a decimal number", CUTOFF, "lots", ValueNotADecimalNumberException.class),
            Arguments.of("whole number below its minimum", HOURS, "0", ValueBelowMinimumException.class),
            Arguments.of("whole number above its maximum", HOURS, "25", ValueAboveMaximumException.class),
            Arguments.of("decimal number below its minimum",
                CUTOFF, "-0.1", ValueBelowMinimumException.class),
            Arguments.of("decimal number above its maximum",
                CUTOFF, "500.1", ValueAboveMaximumException.class)
        );
    }

    @ParameterizedTest(name = "rejects {0}")
    @MethodSource("invalidInputs")
    void rejectsAValueThatCannotBeUsed(
        final String name,
        final ParameterSpec parameter,
        final String input,
        final Class<? extends Exception> expected
    ) {
        assertThrows(
            expected,
            () -> ParameterParser.parse(parameter, input)
        );
    }

    @Test
    void aNumberWithoutBoundsTakesAnyValue()
        throws Exception
    {
        assertEquals(
            new BigDecimal("1000000"),
            ParameterParser.parse(ANY_NUMBER, "1000000")
        );
    }
}
