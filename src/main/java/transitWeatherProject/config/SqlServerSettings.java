package transitWeatherProject.config;

import com.google.common.base.Preconditions;

import transitWeatherProject.config.exceptions.MissingSqlServerSettingException;
import transitWeatherProject.config.exceptions.UnreadableSqlServerSettingsException;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Where the SQL Server database is and who signs in to it.
 *
 * @param server   the host name of the server
 * @param database the name of the database on the server
 * @param user     the user who signs in
 * @param password the user's password
 */
public record SqlServerSettings(
    String server,
    String database,
    String user,
    String password
) {

    /**
     * Stores the settings of one SQL Server database.
     *
     * @param server   the host name of the server
     * @param database the name of the database on the server
     * @param user     the user who signs in
     * @param password the user's password
     */
    public SqlServerSettings {
        checkSqlServerSettings(
            server,
            database,
            user,
            password
        );
    }

    /**
     * Reads the settings from a file.
     *
     * @param file the settings file
     * @return the settings
     * @throws UnreadableSqlServerSettingsException if the file doesn't exist or can't be read
     * @throws MissingSqlServerSettingException if a setting is missing or blank
     */
    public static SqlServerSettings read(
        final Path file
    )
        throws UnreadableSqlServerSettingsException,
        MissingSqlServerSettingException
    {
        Preconditions.checkNotNull(
            file,
            "SqlServerSettings.read: file must not be null"
        );

        final Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException | IllegalArgumentException unreadable) {
            throw new UnreadableSqlServerSettingsException();
        }

        return new SqlServerSettings(
            setting(properties, "server"),
            setting(properties, "database"),
            setting(properties, "user"),
            setting(properties, "password")
        );
    }

    // Returns one required setting.
    private static String setting(
        final Properties properties,
        final String key
    )
        throws MissingSqlServerSettingException
    {
        final String value = properties.getProperty(key);
        if (
            value == null ||
            value.isBlank()
        ) {
            throw new MissingSqlServerSettingException();
        }

        return value.strip();
    }

    // Checks that every setting is given.
    private static void checkSqlServerSettings(
        final String server,
        final String database,
        final String user,
        final String password
    ) {
        Preconditions.checkNotNull(
            server,
            "SqlServerSettings: server must not be null"
        );
        Preconditions.checkNotNull(
            database,
            "SqlServerSettings: database must not be null"
        );
        Preconditions.checkNotNull(
            user,
            "SqlServerSettings: user must not be null"
        );
        Preconditions.checkNotNull(
            password,
            "SqlServerSettings: password must not be null"
        );
    }
}
