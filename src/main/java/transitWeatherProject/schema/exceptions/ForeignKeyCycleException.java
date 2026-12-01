package transitWeatherProject.schema.exceptions;

/**
 * Thrown when the database's foreign keys form a cycle, so no table can be loaded first.
 */
public final class ForeignKeyCycleException extends Exception {
}
