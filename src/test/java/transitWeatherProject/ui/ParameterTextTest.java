package transitWeatherProject.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.ParameterType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParameterTextTest {

    private static final ParameterSpec CUTOFF = new ParameterSpec(
        "Cutoff",
        "High snow from",
        ParameterType.DECIMAL,
        Optional.of(new BigDecimal("0.5")),
        Optional.of(new BigDecimal("500"))
    );

    // ---------- prompts ----------

    @Test
    void aPromptShowsTheParametersLabelFormAndCurrentValue() {
        final ParameterSpec date = new ParameterSpec("StartDate", "First date", ParameterType.DATE);
        final LocalDate value = LocalDate.of(2023, 9, 1);

        final String prompt = ParameterText.prompt(date, value);

        assertTrue(prompt.contains("First date"), prompt);
        assertTrue(prompt.contains(ParameterText.form(date)), prompt);
        assertTrue(prompt.contains(ParameterText.value(value)), prompt);
    }

    @Test
    void aPromptForAParameterWithoutAValueShowsThatItHasNone() {
        final ParameterSpec route = new ParameterSpec("Route", "Route number", ParameterType.TEXT);

        assertTrue(ParameterText.prompt(route, null).contains(ParameterText.value(null)));
    }

    // ---------- forms ----------

    @Test
    void aNumbersFormShowsItsBounds() {
        final String form = ParameterText.form(CUTOFF);

        assertTrue(form.contains("0.5"), form);
        assertTrue(form.contains("500"), form);
    }

    @ParameterizedTest(name = "a {0} has a form")
    @EnumSource(ParameterType.class)
    void everyTypeHasAForm(
        final ParameterType type
    ) {
        assertFalse(ParameterText.form(new ParameterSpec("P", "P", type)).isBlank());
    }

    // ---------- values ----------

    @Test
    void noValueIsShownAsText() {
        assertFalse(ParameterText.value(null).isBlank());
    }
}
