package transitWeatherProject.exceptions;

/**
 * A fatal error in this project, so that callers can handle every one of them in
 * one place.
 */
public abstract class TransitWeatherException extends RuntimeException {

    protected TransitWeatherException(String message) {
        super(message);
    }

    protected TransitWeatherException(String message, Throwable cause) {
        super(message, cause);
    }
}
