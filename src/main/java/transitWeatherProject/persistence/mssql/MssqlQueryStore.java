package transitWeatherProject.persistence.mssql;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.persistence.common.ClasspathQueryStore;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

/**
 * The queries of a SQL Server database.
 */
final class MssqlQueryStore extends ClasspathQueryStore {

    private final MssqlSchemaNames names;

    /**
     * Starts a query store over one connection.
     *
     * @param connection the session's connection
     * @param names      the schema that holds the application's tables
     */
    MssqlQueryStore(
        final Connection connection,
        final MssqlSchemaNames names
    ) {
        super(connection, "/mssql/queries/");
        checkMssqlQueryStore(names);

        this.names = names;
    }

    /**
     * Quotes a name for SQL Server's SQL.
     *
     * @param identifier the name
     * @return the quoted name
     */
    @Override
    protected String quote(
        final String identifier
    ) {
        return MssqlIdentifiers.quote(identifier);
    }

    /**
     * Names a table with its schema.
     *
     * @param name the table's name
     * @return the table as SQL names it
     */
    @Override
    protected String table(
        final String name
    ) {
        return names.table(name);
    }

    /**
     * Fills in the schema in a query file.
     *
     * @param sql the query file's SQL
     * @return the SQL to run
     */
    @Override
    protected String resolve(
        final String sql
    ) {
        return names.resolve(sql);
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
            "MssqlQueryStore.bind: statement must not be null"
        );
        Preconditions.checkNotNull(
            type,
            "MssqlQueryStore.bind: type must not be null"
        );

        if (value == null) {
            statement.setNull(position, sqlType(type));
        } else {
            switch (type) {
                case DATE, TIME -> statement.setObject(position, value, sqlType(type));
                case INTEGER -> statement.setLong(position, (Long) value);
                case DECIMAL -> statement.setBigDecimal(position, (BigDecimal) value);
                case TEXT -> statement.setNString(position, (String) value);
            }
        }
    }

    // Checks that the schema is given.
    private static void checkMssqlQueryStore(
        final MssqlSchemaNames names
    ) {
        Preconditions.checkNotNull(
            names,
            "MssqlQueryStore: names must not be null"
        );
    }

    // Returns the SQL type a parameter's values are bound as.
    private static int sqlType(
        final ParameterType type
    ) {
        return switch (type) {
            case DATE -> Types.DATE;
            case TIME -> Types.TIME;
            case INTEGER -> Types.BIGINT;
            case DECIMAL -> Types.DECIMAL;
            case TEXT -> Types.NVARCHAR;
        };
    }
}
