package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.persistence.common.ClasspathQueryStore;

/**
 * Dates and times are stored as text ({@code YYYY-MM-DD}, {@code HH:MM:SS}), so they
 * are bound as text in that form and compare in time order.
 */
final class SqliteQueryStore extends ClasspathQueryStore {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    SqliteQueryStore(Connection connection) {
        super(connection, "/sqlite/queries/");
    }

    @Override
    protected String quote(String identifier) {
        return SqlIdentifiers.quote(identifier);
    }

    @Override
    public void bind(PreparedStatement statement, int position, ParameterType type, Object value)
            throws SQLException {
        Preconditions.checkNotNull(statement, "SqliteQueryStore.bind: statement must not be null");
        Preconditions.checkNotNull(type, "SqliteQueryStore.bind: type must not be null");
        if (value == null) {
            statement.setNull(position, Types.NULL);
            return;
        }
        switch (type) {
            case DATE -> statement.setString(position, ((LocalDate) value).toString());
            case TIME -> statement.setString(position, ((LocalTime) value).format(TIME));
            case INTEGER -> statement.setLong(position, (Long) value);
            case DECIMAL -> statement.setDouble(position, ((BigDecimal) value).doubleValue());
            case TEXT -> statement.setString(position, (String) value);
        }
    }
}
