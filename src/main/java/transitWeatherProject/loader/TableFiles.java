package transitWeatherProject.loader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Finds the CSV files for each table under the pipeline's {@code data/db/} directory.
 *
 * <p>Contract (see the header of {@code schema.sql}): a table's rows are in
 * {@code db/<Table>.csv}, or split into monthly shards {@code db/<Table>-YYYY-MM.csv},
 * but not both. Shards are returned in chronological (name) order.
 */
public final class TableFiles {

    public static final String DB_DIR = "db";

    private final Path dbDir;

    /** @param dataDir the pipeline's {@code data} directory (the one containing {@code db/}) */
    public TableFiles(Path dataDir) {
        this.dbDir = dataDir.resolve(DB_DIR);
        if (!Files.isDirectory(dbDir)) {
            throw new LoadException("No '" + DB_DIR + "' directory under " + dataDir.toAbsolutePath()
                    + ". Pass the pipeline's data directory, and run the pipeline so it writes data/db/.");
        }
    }

    public Path dbDir() {
        return dbDir;
    }

    public List<Path> forTable(String table) throws IOException {
        Pattern shard = Pattern.compile(Pattern.quote(table) + "-\\d{4}-(0[1-9]|1[0-2])\\.csv");
        String single = table + ".csv";
        Path singleFile = null;
        List<Path> shards = new ArrayList<>();
        try (Stream<Path> files = Files.list(dbDir)) {
            for (Path path : (Iterable<Path>) files::iterator) {
                if (!Files.isRegularFile(path)) {
                    continue;
                }
                String name = path.getFileName().toString();
                if (name.equals(single)) {
                    singleFile = path;
                } else if (shard.matcher(name).matches()) {
                    shards.add(path);
                }
            }
        }
        if (singleFile != null && !shards.isEmpty()) {
            throw new LoadException("Both " + single + " and monthly shards of " + table + " exist in "
                    + dbDir + "; the pipeline must write one or the other.");
        }
        if (singleFile != null) {
            return List.of(singleFile);
        }
        shards.sort(null);
        return shards;
    }
}
