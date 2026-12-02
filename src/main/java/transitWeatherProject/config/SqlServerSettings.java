package transitWeatherProject.config;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import transitWeatherProject.config.exceptions.MissingSqlServerSettingException;
import transitWeatherProject.config.exceptions.UnreadableSqlServerSettingsException;

/**
 * Where the SQL Server database is and who signs in to it. The settings live in a
 * file that isn't committed, because it holds a password:
 *
 * <pre>
 * server=uranium.cs.umanitoba.ca
 * database=cs3380
 * user=...
 * password=...
 * </pre>
 */
public record SqlServerSettings(String server, String database, String user, String password) {

    public SqlServerSettings {
        checkSqlServerSettings(server, database, user, password);
    }

    /**
     * @throws UnreadableSqlServerSettingsException if the file doesn't exist or can't be read
     * @throws MissingSqlServerSettingException if a setting is missing or blank
     */
    public static SqlServerSettings read(Path file)
            throws UnreadableSqlServerSettingsException, MissingSqlServerSettingException {
        Preconditions.checkNotNull(file, "SqlServerSettings.read: file must not be null");
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException | IllegalArgumentException unreadable) {
            throw new UnreadableSqlServerSettingsException();
        }
        return new SqlServerSettings(setting(properties, "server"), setting(properties, "database"),
                setting(properties, "user"), setting(properties, "password"));
    }

    private static String setting(Properties properties, String key) throws MissingSqlServerSettingException {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new MissingSqlServerSettingException();
        }
        return value.strip();
    }

    private static void checkSqlServerSettings(String server, String database, String user, String password) {
        Preconditions.checkNotNull(server, "SqlServerSettings: server must not be null");
        Preconditions.checkNotNull(database, "SqlServerSettings: database must not be null");
        Preconditions.checkNotNull(user, "SqlServerSettings: user must not be null");
        Preconditions.checkNotNull(password, "SqlServerSettings: password must not be null");
    }
}
