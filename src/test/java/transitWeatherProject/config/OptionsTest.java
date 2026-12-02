package transitWeatherProject.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import transitWeatherProject.config.exceptions.BatchSizeNotANumberException;
import transitWeatherProject.config.exceptions.MissingArgumentValueException;
import transitWeatherProject.config.exceptions.MissingSqlServerSettingException;
import transitWeatherProject.config.exceptions.NonPositiveBatchSizeException;
import transitWeatherProject.config.exceptions.UnknownArgumentException;
import transitWeatherProject.config.exceptions.UnreadableSqlServerSettingsException;

class OptionsTest {

    @TempDir
    Path dir;

    @Test
    void defaultsToTheLocalSqliteFile() throws Exception {
        Options options = OptionsParser.parse(new String[0]);
        assertEquals(Options.DEFAULT_DATABASE, options.database());
        assertEquals(Optional.empty(), options.sqlServerSettings());
        assertEquals(Options.DEFAULT_BATCH_SIZE, options.batchSize());
    }

    @Test
    void readsEveryOption() throws Exception {
        Options options = OptionsParser.parse(new String[] {"--data-dir", "d", "--db", "x.db", "--sqlserver",
                "s.properties", "--batch-size", "10"});
        assertEquals(Path.of("d"), options.dataDir());
        assertEquals(Path.of("x.db"), options.database());
        assertEquals(Optional.of(Path.of("s.properties")), options.sqlServerSettings());
        assertEquals(10, options.batchSize());
        assertTrue(OptionsParser.parse(new String[] {"--help"}).helpRequested());
    }

    @Test
    void rejectsBadArguments() {
        assertThrows(UnknownArgumentException.class, () -> OptionsParser.parse(new String[] {"--reset"}));
        assertThrows(MissingArgumentValueException.class, () -> OptionsParser.parse(new String[] {"--sqlserver"}));
        assertThrows(BatchSizeNotANumberException.class,
                () -> OptionsParser.parse(new String[] {"--batch-size", "many"}));
        assertThrows(NonPositiveBatchSizeException.class,
                () -> OptionsParser.parse(new String[] {"--batch-size", "0"}));
    }

    @Test
    void readsTheSqlServerSettingsFile() throws Exception {
        Path file = dir.resolve("s.properties");
        Files.writeString(file, "server=uranium.cs.umanitoba.ca\ndatabase=cs3380\nuser=someone\npassword= secret \n");
        assertEquals(new SqlServerSettings("uranium.cs.umanitoba.ca", "cs3380", "someone", "secret"),
                SqlServerSettings.read(file));

        Files.writeString(file, "server=uranium.cs.umanitoba.ca\ndatabase=cs3380\nuser=someone\n");
        assertThrows(MissingSqlServerSettingException.class, () -> SqlServerSettings.read(file));
        assertThrows(UnreadableSqlServerSettingsException.class,
                () -> SqlServerSettings.read(dir.resolve("missing.properties")));
    }
}
