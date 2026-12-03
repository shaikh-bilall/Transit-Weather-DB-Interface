package transitWeatherProject.logic.load.datafiles;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import transitWeatherProject.logic.load.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.logic.load.datafiles.exceptions.SingleFileAndMonthlyShardsException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TableFilesTest {

    @TempDir
    Path dataDir;
    Path db;

    @BeforeEach
    void createDbDir()
        throws IOException
    {
        db = Files.createDirectory(dataDir.resolve("db"));
    }

    // Creates a file with the given name in the db folder.
    private void touch(
        final String name
    )
        throws IOException
    {
        Files.writeString(db.resolve(name), "x\n");
    }

    // Returns the files' names without their folders.
    private static List<String> names(
        final List<Path> paths
    ) {
        return paths.stream()
            .map(path -> path.getFileName().toString())
            .toList();
    }

    // ---------- finding a table's files ----------

    @Test
    void findsASingleTableFile()
        throws Exception
    {
        touch("BusStop.csv");

        assertEquals(
            List.of("BusStop.csv"),
            names(new TableFiles(dataDir).forTable("BusStop"))
        );
    }

    @Test
    void findsMonthlyShardsInChronologicalOrder()
        throws Exception
    {
        touch("Performance-2024-01.csv");
        touch("Performance-2023-12.csv");
        touch("Performance-2023-09.csv");

        assertEquals(
            List.of("Performance-2023-09.csv", "Performance-2023-12.csv", "Performance-2024-01.csv"),
            names(new TableFiles(dataDir).forTable("Performance"))
        );
    }

    @Test
    void ignoresFilesOutsideTheNamingContract()
        throws Exception
    {
        touch("Performance-2023-13.csv");   // no month 13
        touch("Performance-2023-9.csv");    // month must be two digits
        touch("Performance.txt");
        touch("performance.csv");           // table names are case-sensitive
        touch("PerformanceX.csv");

        assertEquals(
            List.of(),
            new TableFiles(dataDir).forTable("Performance")
        );
    }

    @Test
    void doesNotConfuseTablesThatSharePrefixes()
        throws Exception
    {
        touch("Bus.csv");
        touch("BusStop.csv");

        assertEquals(
            List.of("Bus.csv"),
            names(new TableFiles(dataDir).forTable("Bus"))
        );
    }

    // ---------- invalid folders ----------

    @Test
    void rejectsASingleFileAlongsideShards()
        throws Exception
    {
        touch("PassUp.csv");
        touch("PassUp-2023-09.csv");

        assertThrows(
            SingleFileAndMonthlyShardsException.class,
            () -> new TableFiles(dataDir).forTable("PassUp")
        );
    }

    @Test
    void requiresADbDirectory(
        @TempDir final Path empty
    ) {
        assertThrows(
            MissingDbDirectoryException.class,
            () -> new TableFiles(empty)
        );
    }
}
