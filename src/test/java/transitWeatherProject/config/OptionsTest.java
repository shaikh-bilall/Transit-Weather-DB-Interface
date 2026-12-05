package transitWeatherProject.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import transitWeatherProject.config.exceptions.BatchSizeNotANumberException;
import transitWeatherProject.config.exceptions.ConflictingDatabaseOptionsException;
import transitWeatherProject.config.exceptions.MissingArgumentValueException;
import transitWeatherProject.config.exceptions.MissingSqlServerSettingException;
import transitWeatherProject.config.exceptions.NonPositiveBatchSizeException;
import transitWeatherProject.config.exceptions.UnknownArgumentException;
import transitWeatherProject.config.exceptions.UnreadableSqlServerSettingsException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OptionsTest {

    private static final int BATCH_SIZE = 10;
    private static final List<String> COMPLETE_SETTINGS = List.of(
        "server=uranium.cs.umanitoba.ca",
        "database=cs3380",
        "user=someone",
        "password= secret "
    );

    @TempDir
    Path dir;

    // Writes a settings file with the given lines.
    private Path settingsFile(
        final List<String> lines
    )
        throws Exception
    {
        final Path file = dir.resolve("s.properties");
        Files.writeString(file, String.join("\n", lines) + "\n");
        return file;
    }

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
    void readsTheDataFolderSettingsFileAndBatchSize()
        throws Exception
    {
        final Options options = OptionsParser.parse(
            new String[]{"--data-dir", "d", "--sqlserver", "s.properties", "--batch-size", "" + BATCH_SIZE}
        );

        assertEquals(Path.of("d"), options.dataDir());
        assertEquals(Path.of("s.properties"), options.sqlServerSettings());
        assertEquals(BATCH_SIZE, options.batchSize());
    }

    @Test
    void readsALocalDatabase()
        throws Exception
    {
        assertEquals(
            Optional.of(Path.of("x.db")),
            OptionsParser.parse(new String[]{"--db", "x.db"}).sqliteDatabase()
        );
    }

    @ParameterizedTest(name = "help: {0}")
    @ValueSource(strings = {"--help"})
    void readsAHelpRequest(
        final String flag
    )
        throws Exception
    {
        assertTrue(OptionsParser.parse(new String[]{flag}).helpRequested());
    }

    // name, arguments, expected exception
    static Stream<Arguments> badArguments() {
        return Stream.of(
            Arguments.of("unknown option",
                new String[]{"--reset"},
                UnknownArgumentException.class),
            Arguments.of("option without its value",
                new String[]{"--sqlserver"},
                MissingArgumentValueException.class),
            Arguments.of("both databases",
                new String[]{"--db", "x.db", "--sqlserver", "s.properties"},
                ConflictingDatabaseOptionsException.class),
            Arguments.of("batch size not a number",
                new String[]{"--batch-size", "many"},
                BatchSizeNotANumberException.class),
            Arguments.of("batch size zero",
                new String[]{"--batch-size", "0"},
                NonPositiveBatchSizeException.class)
        );
    }

    @ParameterizedTest(name = "rejects: {0}")
    @MethodSource("badArguments")
    void rejectsBadArguments(
        final String name,
        final String[] args,
        final Class<? extends Exception> expected
    ) {
        assertThrows(
            expected,
            () -> OptionsParser.parse(args)
        );
    }

    // ---------- SQL Server settings file ----------

    @Test
    void readsTheSqlServerSettingsFile()
        throws Exception
    {
        assertEquals(
            new SqlServerSettings("uranium.cs.umanitoba.ca", "cs3380", "someone", "secret"),
            SqlServerSettings.read(settingsFile(COMPLETE_SETTINGS))
        );
    }

    @ParameterizedTest(name = "missing setting: {0}")
    @ValueSource(strings = {"password"})
    void rejectsAFileMissingASetting(
        final String key
    )
        throws Exception
    {
        final List<String> lines = new ArrayList<>(COMPLETE_SETTINGS);
        lines.removeIf(line -> line.startsWith(key + "="));
        final Path file = settingsFile(lines);

        assertThrows(
            MissingSqlServerSettingException.class,
            () -> SqlServerSettings.read(file)
        );
    }

    @Test
    void rejectsAFileThatDoesNotExist() {
        assertThrows(
            UnreadableSqlServerSettingsException.class,
            () -> SqlServerSettings.read(dir.resolve("missing.properties"))
        );
    }
}
