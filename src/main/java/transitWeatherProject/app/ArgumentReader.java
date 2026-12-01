package transitWeatherProject.app;

import com.google.common.base.Preconditions;
import java.io.PrintStream;
import java.util.Optional;
import transitWeatherProject.app.exceptions.BatchSizeNotANumberException;
import transitWeatherProject.app.exceptions.MissingArgumentValueException;
import transitWeatherProject.app.exceptions.NonPositiveBatchSizeException;
import transitWeatherProject.app.exceptions.UnknownArgumentException;

/**
 * Parses the command line, telling the person what's wrong with it if it can't be
 * parsed.
 */
final class ArgumentReader {

    private final PrintStream err;

    ArgumentReader(PrintStream err) {
        Preconditions.checkNotNull(err, "ArgumentReader: err must not be null");
        this.err = err;
    }

    Optional<LoaderOptions> read(String[] args) {
        try {
            return Optional.of(LoaderArgumentParser.parse(args));
        } catch (UnknownArgumentException e) {
            return reject("Unknown argument.");
        } catch (MissingArgumentValueException e) {
            return reject("An option is missing its value.");
        } catch (BatchSizeNotANumberException e) {
            return reject("--batch-size must be a whole number.");
        } catch (NonPositiveBatchSizeException e) {
            return reject("--batch-size must be positive.");
        }
    }

    private Optional<LoaderOptions> reject(String problem) {
        err.println("Error: " + problem);
        err.println(LoaderArgumentParser.USAGE);
        return Optional.empty();
    }
}
