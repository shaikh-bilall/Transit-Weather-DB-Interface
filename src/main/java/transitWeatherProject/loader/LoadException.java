package transitWeatherProject.loader;

/**
 * A problem that stops the load: a missing or malformed input file, a header that
 * doesn't match the pipeline's output contract, or a database error.
 */
public class LoadException extends RuntimeException {

    public LoadException(String message) {
        super(message);
    }

    public LoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
