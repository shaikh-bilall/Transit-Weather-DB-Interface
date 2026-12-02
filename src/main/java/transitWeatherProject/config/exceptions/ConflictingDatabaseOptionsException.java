package transitWeatherProject.config.exceptions;

/**
 * Thrown when both a local SQLite file and a SQL Server settings file are given, so
 * it isn't clear which database to use.
 */
public final class ConflictingDatabaseOptionsException extends Exception {
}
