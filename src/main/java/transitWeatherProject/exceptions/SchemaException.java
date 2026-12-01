package transitWeatherProject.exceptions;

/**
 * The database schema, or a SQL script that defines it, can't be read or used.
 */
public final class SchemaException extends TransitWeatherException {

    public SchemaException(String message) {
        super(message);
    }
}
