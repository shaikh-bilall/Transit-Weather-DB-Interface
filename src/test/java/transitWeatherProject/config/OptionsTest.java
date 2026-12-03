package transitWeatherProject.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import transitWeatherProject.config.exceptions.BatchSizeNotANumberException;
import transitWeatherProject.config.exceptions.ConflictingDatabaseOptionsException;
import transitWeatherProject.config.exceptions.MissingArgumentValueException;
import transitWeatherProject.config.exceptions.MissingSqlServerSettingException;
import transitWeatherProject.config.exceptions.NonPositiveBatchSizeException;
import transitWeatherProject.config.exceptions.UnknownArgumentException;
import transitWeatherProject.config.exceptions.UnreadableSqlServerSettingsException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OptionsTest {

    @TempDir
    Path dir;

    // ---------- command-line arguments ----------

    @Test
    void defaultsToSqlServerWithTheSettingsFileInTheCurrentFolder()
        throws Exception
    {
        final Options options = OptionsParser.parse(new String[0]);

        assertEquals(Optional.empty(), options.sqliteDatabase());
        assertEquals(Path.of("sqlserver.properties"), options.sqlServerSettings());
        assertEquals(Options.DEFAULT_BATCH_SIZE, options.batchSize());
    }

    @Test
    void readsEveryOption()
        throws Exception
    {
        final Options options = OptionsParser.parse(
            new String[]{"--data-dir", "d", "--sqlserver", "s.properties", "--batch-size", "10"}
        );

        assertEquals(Path.of("d"), options.dataDir());
        assertEquals(Path.of("s.properties"), options.sqlServerSettings());
        assertEquals(
            Optional.of(Path.of("x.db")),
            OptionsParser.parse(new String[]{"--db", "x.db"}).sqliteDatabase()
        );
        assertEquals(10, options.batchSize());
        assertTrue(OptionsParser.parse(new String[]{"--help"}).helpRequested());
    }

    @Test
    void rejectsBadArguments() {
        assertThrows(
            UnknownArgumentException.class,
            () -> OptionsParser.parse(new String[]{"--reset"})
        );
        assertThrows(
            MissingArgumentValueException.class,
            () -> OptionsParser.parse(new String[]{"--sqlserver"})
        );
        assertThrows(
            ConflictingDatabaseOptionsException.class,
            () -> OptionsParser.parse(new String[]{"--db", "x.db", "--sqlserver", "s.properties"})
        );
        assertThrows(
            BatchSizeNotANumberException.class,
            () -> OptionsParser.parse(new String[]{"--batch-size", "many"})
        );
        assertThrows(
            NonPositiveBatchSizeException.class,
            () -> OptionsParser.parse(new String[]{"--batch-size", "0"})
        );
    }

    // ---------- SQL Server settings file ----------

    @Test
    void readsTheSqlServerSettingsFile()
        throws Exception
    {
        final Path file = dir.resolve("s.properties");

        Files.writeString(
            file,
            "server=uranium.cs.umanitoba.ca\ndatabase=cs3380\nuser=someone\npassword= secret \n"
        );
        assertEquals(
            new SqlServerSettings("uranium.cs.umanitoba.ca", "cs3380", "someone", "secret"),
            SqlServerSettings.read(file)
        );

        Files.writeString(
            file,
            "server=uranium.cs.umanitoba.ca\ndatabase=cs3380\nuser=someone\n"
        );
        assertThrows(
            MissingSqlServerSettingException.class,
            () -> SqlServerSettings.read(file)
        );
        assertThrows(
            UnreadableSqlServerSettingsException.class,
            () -> SqlServerSettings.read(dir.resolve("missing.properties"))
        );
    }
}
