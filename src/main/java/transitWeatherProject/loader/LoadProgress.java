package transitWeatherProject.loader;

import com.google.common.base.Preconditions;
import java.io.PrintStream;
import java.nio.file.Path;
import transitWeatherProject.datafiles.TableFiles;

final class LoadProgress {

    private final PrintStream out;

    LoadProgress(PrintStream out) {
        Preconditions.checkNotNull(out, "LoadProgress: out must not be null");
        this.out = out;
    }

    void stage(String message) {
        out.println(message);
    }

    void noFiles(String table) {
        out.printf("%-15s no files in %s/ (skipped)%n", table, TableFiles.DB_DIR);
    }

    void fileLoaded(String table, Path file, long rows, double seconds) {
        out.printf("%-15s %-40s %,12d rows %7.1f s%n", table, file.getFileName(), rows, seconds);
    }
}
