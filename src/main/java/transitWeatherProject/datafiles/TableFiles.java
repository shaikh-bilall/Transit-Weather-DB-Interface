package transitWeatherProject.datafiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import transitWeatherProject.exceptions.DataDirectoryException;

/**
 * Finds the CSV files for each table under the pipeline's {@code data/db/} directory.
 *
 * <p>Contract (see the header of {@code schema.sql}): a table's rows are in
 * {@code db/<Table>.csv}, or split into monthly shards {@code db/<Table>-YYYY-MM.csv},
 * but not both. Shards are returned in chronological order.
 */
public final class TableFiles {

    public static final String DB_DIR = "db";

    private static final String MONTHLY_SHARD_SUFFIX = "-\\d{4}-(0[1-9]|1[0-2])\\.csv";

    private final Path dbDir;

    public TableFiles(Path dataDir) {
        this.dbDir = dataDir.resolve(DB_DIR);
        requireDbDirectory(dataDir);
    }

    public Path dbDir() {
        return dbDir;
    }

    public List<Path> forTable(String table) throws IOException {
        List<Path> files = listRegularFiles();
        Optional<Path> singleFile = findSingleFile(files, table);
        List<Path> shards = findShardsInOrder(files, table);
        requireOneLayout(table, singleFile, shards);
        return singleFile.map(List::of).orElse(shards);
    }

    private void requireDbDirectory(Path dataDir) {
        if (!Files.isDirectory(dbDir)) {
            throw new DataDirectoryException("No '" + DB_DIR + "' directory under " + dataDir.toAbsolutePath()
                    + ". Copy the pipeline's data/db/ folder into this project's data/ folder.");
        }
    }

    private List<Path> listRegularFiles() throws IOException {
        try (Stream<Path> entries = Files.list(dbDir)) {
            return entries.filter(Files::isRegularFile).toList();
        }
    }

    private static Optional<Path> findSingleFile(List<Path> files, String table) {
        String singleName = singleFileName(table);
        return files.stream().filter(path -> fileName(path).equals(singleName)).findFirst();
    }

    private static List<Path> findShardsInOrder(List<Path> files, String table) {
        Pattern shardName = Pattern.compile(Pattern.quote(table) + MONTHLY_SHARD_SUFFIX);
        return files.stream().filter(path -> shardName.matcher(fileName(path)).matches()).sorted().toList();
    }

    private void requireOneLayout(String table, Optional<Path> singleFile, List<Path> shards) {
        if (singleFile.isPresent() && !shards.isEmpty()) {
            throw new DataDirectoryException("Both " + singleFileName(table) + " and monthly shards of " + table
                    + " exist in " + dbDir + "; the pipeline must write one or the other.");
        }
    }

    private static String singleFileName(String table) {
        return table + ".csv";
    }

    private static String fileName(Path path) {
        return path.getFileName().toString();
    }
}
