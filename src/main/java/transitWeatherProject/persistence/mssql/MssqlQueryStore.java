package transitWeatherProject.persistence.mssql;

import com.google.common.base.Preconditions;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.persistence.common.ClasspathQueryStore;

/**
 * Dates and times are stored as DATE and TIME, so they are bound with those types,
 * and text is bound as Unicode to match the NVARCHAR columns without a conversion
 * that would stop an index from being used.
 */
final class MssqlQueryStore extends ClasspathQueryStore {

    private final MssqlSchemaNames names;

    MssqlQueryStore(Connection connection, MssqlSchemaNames names) {
        super(connection, "/mssql/queries/");
        Preconditions.checkNotNull(names, "MssqlQueryStore: names must not be null");
        this.names = names;
    }

    @Override
    protected String quote(String identifier) {
        return MssqlIdentifiers.quote(identifier);
    }

    @Override
    protected String table(String name) {
        return names.table(name);
    }

    @Override
    protected String resolve(String sql) {
        return names.resolve(sql);
    }

    @Override
    public void bind(PreparedStatement statement, int position, ParameterType type, Object value)
            throws SQLException {
        Preconditions.checkNotNull(statement, "MssqlQueryStore.bind: statement must not be null");
        Preconditions.checkNotNull(type, "MssqlQueryStore.bind: type must not be null");
        if (value == null) {
            statement.setNull(position, sqlType(type));
            return;
        }
        switch (type) {
            case DATE, TIME -> statement.setObject(position, value, sqlType(type));
            case INTEGER -> statement.setLong(position, (Long) value);
            case DECIMAL -> statement.setBigDecimal(position, (BigDecimal) value);
            case TEXT -> statement.setNString(position, (String) value);
        }
    }

    private static int sqlType(ParameterType type) {
        return switch (type) {
            case DATE -> Types.DATE;
            case TIME -> Types.TIME;
            case INTEGER -> Types.BIGINT;
            case DECIMAL -> Types.DECIMAL;
            case TEXT -> Types.NVARCHAR;
        };
    }
}
