package transitWeatherProject.logic.domain;

/**
 * The kind of value a query parameter takes.
 */
public enum ParameterType {
    /**
     * A calendar date.
     */
    DATE,
    /**
     * A time of day.
     */
    TIME,
    /**
     * A whole number.
     */
    INTEGER,
    /**
     * A decimal number.
     */
    DECIMAL,
    /**
     * Free text.
     */
    TEXT
}
