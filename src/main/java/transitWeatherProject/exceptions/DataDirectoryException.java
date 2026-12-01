package transitWeatherProject.exceptions;

/**
 * The pipeline's data directory is missing, or its files break the naming contract.
 */
public final class DataDirectoryException extends TransitWeatherException {

    public DataDirectoryException(String message) {
        super(message);
    }
}
