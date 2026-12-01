package transitWeatherProject.logic.load.datafiles;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import transitWeatherProject.logic.load.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.logic.load.datafiles.exceptions.SingleFileAndMonthlyShardsException;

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

    /**
     * @throws MissingDbDirectoryException if {@code dataDir} has no {@code db} folder
     */
    public TableFiles(Path dataDir) throws MissingDbDirectoryException {
        Preconditions.checkNotNull(dataDir, "TableFiles: dataDir must not be null");
        this.dbDir = dataDir.resolve(DB_DIR);
        if (!Files.isDirectory(dbDir)) {
            throw new MissingDbDirectoryException();
        }
    }

    public Path dbDir() {
        return dbDir;
    }

    /**
     * @throws SingleFileAndMonthlyShardsException if the table has both a single file and monthly shards
     */
    public List<Path> forTable(String table) throws IOException, SingleFileAndMonthlyShardsException {
        Preconditions.checkNotNull(table, "TableFiles.forTable: table must not be null");
        List<Path> files = listRegularFiles();
        Optional<Path> singleFile = findSingleFile(files, table);
        List<Path> shards = findShardsInOrder(files, table);
        if (singleFile.isPresent() && !shards.isEmpty()) {
            throw new SingleFileAndMonthlyShardsException();
        }
        return singleFile.map(List::of).orElse(shards);
    }

    private List<Path> listRegularFiles() throws IOException {
        try (Stream<Path> entries = Files.list(dbDir)) {
            return entries.filter(Files::isRegularFile).toList();
        }
    }

    private static Optional<Path> findSingleFile(List<Path> files, String table) {
        String singleName = table + ".csv";
        return files.stream().filter(path -> fileName(path).equals(singleName)).findFirst();
    }

    private static List<Path> findShardsInOrder(List<Path> files, String table) {
        Pattern shardName = Pattern.compile(Pattern.quote(table) + MONTHLY_SHARD_SUFFIX);
        return files.stream().filter(path -> shardName.matcher(fileName(path)).matches()).sorted().toList();
    }

    private static String fileName(Path path) {
        return path.getFileName().toString();
    }
}
