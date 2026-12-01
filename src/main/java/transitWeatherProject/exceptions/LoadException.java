package transitWeatherProject.exceptions;

/**
 * A problem that stops the load: a file that doesn't match the pipeline's output
 * contract, or a database that can't be loaded into.
 */
public final class LoadException extends TransitWeatherException {

    public LoadException(String message) {
        super(message);
    }

    public LoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
