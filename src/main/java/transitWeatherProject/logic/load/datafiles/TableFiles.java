package transitWeatherProject.logic.load.datafiles;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.load.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.logic.load.datafiles.exceptions.SingleFileAndMonthlyShardsException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Finds the CSV files that hold each table's rows.
 */
public final class TableFiles {

    /**
     * The name of the data folder's subfolder that holds the tables' files.
     */
    public static final String DB_DIR = "db";

    // A table's rows are in one file, or split into one file per month.
    private static final String MONTHLY_SHARD_SUFFIX = "-\\d{4}-(0[1-9]|1[0-2])\\.csv";

    private final Path dbDir;

    /**
     * Finds the tables' files in a data folder.
     *
     * @param dataDir the data folder
     * @throws MissingDbDirectoryException if the data folder has no {@code db} folder
     */
    public TableFiles(
        final Path dataDir
    )
        throws MissingDbDirectoryException
    {
        Preconditions.checkNotNull(
            dataDir,
            "TableFiles: dataDir must not be null"
        );

        this.dbDir = dataDir.resolve(DB_DIR);
        if (!Files.isDirectory(dbDir)) {
            throw new MissingDbDirectoryException();
        }
    }

    /**
     * @return the folder that holds the tables' files
     */
    public Path dbDir() {
        return dbDir;
    }

    /**
     * Finds the files that hold one table's rows.
     *
     * @param table the table's name
     * @return the table's files, in chronological order
     * @throws SingleFileAndMonthlyShardsException if the table has both a single file and monthly files
     */
    public List<Path> forTable(
        final String table
    )
        throws IOException,
        SingleFileAndMonthlyShardsException
    {
        Preconditions.checkNotNull(
            table,
            "TableFiles.forTable: table must not be null"
        );

        final List<Path> files = listRegularFiles();
        final Optional<Path> singleFile = findSingleFile(files, table);
        final List<Path> shards = findShardsInOrder(files, table);
        if (
            singleFile.isPresent() &&
            !shards.isEmpty()
        ) {
            throw new SingleFileAndMonthlyShardsException();
        }

        return singleFile.map(List::of).orElse(shards);
    }

    // Returns the files in the folder, without subfolders.
    private List<Path> listRegularFiles()
        throws IOException
    {
        final List<Path> files;
        try (Stream<Path> entries = Files.list(dbDir)) {
            files = entries.filter(Files::isRegularFile).toList();
        }
        return files;
    }

    // Finds the single file that holds a table's rows, if there is one.
    private static Optional<Path> findSingleFile(
        final List<Path> files,
        final String table
    ) {
        final String singleName = table + ".csv";
        return files.stream()
            .filter(path -> fileName(path).equals(singleName))
            .findFirst();
    }

    // Finds a table's monthly files, in chronological order.
    private static List<Path> findShardsInOrder(
        final List<Path> files,
        final String table
    ) {
        final Pattern shardName = Pattern.compile(Pattern.quote(table) + MONTHLY_SHARD_SUFFIX);
        return files.stream()
            .filter(path -> shardName.matcher(fileName(path)).matches())
            .sorted()
            .toList();
    }

    // Returns a file's name without its folder.
    private static String fileName(
        final Path path
    ) {
        return path.getFileName().toString();
    }
}
