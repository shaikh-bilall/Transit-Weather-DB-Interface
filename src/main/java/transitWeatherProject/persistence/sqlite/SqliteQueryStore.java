package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.persistence.common.ClasspathQueryStore;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * The queries of a SQLite database.
 */
final class SqliteQueryStore extends ClasspathQueryStore {

    // Dates and times are stored as text, which compares in time order only in this form.
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * Starts a query store over one connection.
     *
     * @param connection the session's connection
     */
    SqliteQueryStore(
        final Connection connection
    ) {
        super(connection, "/sqlite/queries/");
    }

    /**
     * Quotes a name for SQLite's SQL.
     *
     * @param identifier the name
     * @return the quoted name
     */
    @Override
    protected String quote(
        final String identifier
    ) {
        return SqlIdentifiers.quote(identifier);
    }

    /**
     * Binds one value to a placeholder of a statement.
     *
     * @param statement the statement
     * @param position  the one-based position of the placeholder
     * @param type      the kind of value
     * @param value     the value, or {@code null} for none
     */
    @Override
    public void bind(
        final PreparedStatement statement,
        final int position,
        final ParameterType type,
        final Object value
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            statement,
            "SqliteQueryStore.bind: statement must not be null"
        );
        Preconditions.checkNotNull(
            type,
            "SqliteQueryStore.bind: type must not be null"
        );

        if (value == null) {
            statement.setNull(position, Types.NULL);
        } else {
            switch (type) {
                case DATE -> statement.setString(position, ((LocalDate) value).toString());
                case TIME -> statement.setString(position, ((LocalTime) value).format(TIME));
                case INTEGER -> statement.setLong(position, (Long) value);
                case DECIMAL -> statement.setDouble(position, ((BigDecimal) value).doubleValue());
                case TEXT -> statement.setString(position, (String) value);
            }
        }
    }
}
