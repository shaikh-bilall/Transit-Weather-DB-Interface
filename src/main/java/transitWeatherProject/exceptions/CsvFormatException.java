package transitWeatherProject.exceptions;

/**
 * A file that isn't valid comma-separated data with a header row.
 */
public final class CsvFormatException extends TransitWeatherException {

    public CsvFormatException(String message) {
        super(message);
    }
}
