package transitWeatherProject.persistence.common;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.ColumnRef;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.persistence.QueryStore;
import transitWeatherProject.utils.ClasspathResources;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The queries every database shares, in one database's SQL.
 */
public abstract class ClasspathQueryStore implements QueryStore {

    private final Connection connection;
    private final String sqlFolder;

    /**
     * Starts a query store over one connection.
     *
     * @param connection the session's connection
     * @param sqlFolder  the folder that holds this database's version of each query
     */
    protected ClasspathQueryStore(
        final Connection connection,
        final String sqlFolder
    ) {
        checkClasspathQueryStore(connection, sqlFolder);

        this.connection = connection;
        this.sqlFolder = sqlFolder;
    }

    /**
     * Quotes a name for this database's SQL.
     *
     * @param identifier the name
     * @return the quoted name
     */
    protected abstract String quote(
        final String identifier
    );

    /**
     * Names a table in this database's SQL.
     *
     * @param name the table's name
     * @return the table as SQL names it
     */
    protected String table(
        final String name
    ) {
        return quote(name);
    }

    /**
     * Turns a query file into the SQL that is run.
     *
     * @param sql the query file's SQL
     * @return the SQL to run
     */
    protected String resolve(
        final String sql
    ) {
        return sql;
    }

    /**
     * @return the predefined queries, in menu order
     */
    @Override
    public final List<QueryEntry> predefinedQueries()
        throws IOException
    {
        return entries(QueryDefinitions.PREDEFINED);
    }

    /**
     * @return the queries that browse each table, in menu order
     */
    @Override
    public final List<QueryEntry> browseQueries()
        throws IOException
    {
        return entries(QueryDefinitions.BROWSE);
    }

    /**
     * Prepares a query with its default values.
     *
     * @param queryId the query's identifier
     * @return the query, ready to run
     */
    @Override
    public final PreparedQuery query(
        final String queryId
    )
        throws SQLException,
        IOException
    {
        Preconditions.checkNotNull(
            queryId,
            "ClasspathQueryStore.query: queryId must not be null"
        );

        final QueryDefinition definition = QueryDefinitions.read(queryId);
        final String namedSql = resolve(ClasspathResources.readUtf8(sqlFolder + queryId + ".sql"));
        final NamedParameters.PositionalSql sql = NamedParameters.toPositional(
            namedSql,
            definition.parameterNames()
        );

        return new PreparedQuery(
            queryId,
            definition.title(),
            definition.description(),
            sql.sql(),
            definition.parameters(),
            defaultValues(definition),
            sql.bindingOrder()
        );
    }

    /**
     * Finds a column's smallest or largest value.
     *
     * @param column  the column
     * @param maximum {@code true} for the largest value, {@code false} for the smallest
     * @param type    the kind of value
     * @return the value, or {@code null} if the column has none
     */
    @Override
    public final Object columnEnd(
        final ColumnRef column,
        final boolean maximum,
        final ParameterType type
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            column,
            "ClasspathQueryStore.columnEnd: column must not be null"
        );
        Preconditions.checkNotNull(
            type,
            "ClasspathQueryStore.columnEnd: type must not be null"
        );

        final String sql = "SELECT " + ((maximum) ? "MAX(" : "MIN(") + quote(column.column()) + ") FROM "
            + table(column.table());
        final Object end;
        try (
            Statement st = connection.createStatement();
            ResultSet rs = st.executeQuery(sql)
        ) {
            rs.next();
            final String text = rs.getString(1);
            end = (text == null) ? null : parse(text, type);
        }
        return end;
    }

    /**
     * Tells whether some row has exactly this value in a column.
     *
     * @param column the column
     * @param type   the kind of value
     * @param value  the value
     * @return {@code true} if some row has the value
     */
    @Override
    public final boolean contains(
        final ColumnRef column,
        final ParameterType type,
        final Object value
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            column,
            "ClasspathQueryStore.contains: column must not be null"
        );
        Preconditions.checkNotNull(
            type,
            "ClasspathQueryStore.contains: type must not be null"
        );
        Preconditions.checkNotNull(
            value,
            "ClasspathQueryStore.contains: value must not be null"
        );

        final String sql = "SELECT CASE WHEN EXISTS (SELECT 1 FROM " + table(column.table()) + " WHERE "
            + quote(column.column()) + " = ?) THEN 1 ELSE 0 END";
        final boolean contains;
        try (PreparedStatement st = connection.prepareStatement(sql)) {
            bind(st, 1, type, value);
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                contains = rs.getInt(1) == 1;
            }
        }
        return contains;
    }

    /**
     * Lists a column's different values.
     *
     * @param column the column
     * @param limit  the most values to list
     * @return the values, in order
     */
    @Override
    public final List<String> distinctValues(
        final ColumnRef column,
        final int limit
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            column,
            "ClasspathQueryStore.distinctValues: column must not be null"
        );
        Preconditions.checkArgument(
            limit > 0,
            "ClasspathQueryStore.distinctValues: limit must be positive"
        );

        final String name = quote(column.column());
        final String sql = "SELECT DISTINCT " + name + " FROM " + table(column.table()) + " WHERE " + name
            + " IS NOT NULL ORDER BY " + name;
        final List<String> values = new ArrayList<>();
        try (Statement st = connection.createStatement()) {
            st.setMaxRows(limit);
            try (ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    values.add(rs.getString(1));
                }
            }
        }
        return values;
    }

    // Lists the queries of one menu.
    private static List<QueryEntry> entries(
        final String menu
    )
        throws IOException
    {
        final List<QueryEntry> entries = new ArrayList<>();
        for (String id : QueryDefinitions.ids(menu)) {
            entries.add(new QueryEntry(id, QueryDefinitions.read(id).title()));
        }
        return entries;
    }

    // Returns each parameter's default value, or none if it has no default.
    private List<Object> defaultValues(
        final QueryDefinition definition
    )
        throws SQLException
    {
        final List<Object> values = new ArrayList<>();
        for (int i = 0; i < definition.parameters().size(); i++) {
            final Optional<DefaultSource> source = definition.defaults().get(i);
            final ParameterType type = definition.parameters().get(i).type();
            values.add((source.isEmpty()) ? null : defaultValue(source.get(), type));
        }
        return values;
    }

    // Returns one parameter's default value.
    private Object defaultValue(
        final DefaultSource source,
        final ParameterType type
    )
        throws SQLException
    {
        return switch (source) {
            case DefaultSource.ColumnEnd end -> lookUp(end, type);
            case DefaultSource.Fixed fixed -> parse(fixed.text(), type);
        };
    }

    // Looks up a default that comes from the data.
    private Object lookUp(
        final DefaultSource.ColumnEnd source,
        final ParameterType type
    )
        throws SQLException
    {
        return columnEnd(new ColumnRef(source.table(), source.column()), source.maximum(), type);
    }

    // Reads a value of the given type from its text.
    private static Object parse(
        final String text,
        final ParameterType type
    ) {
        return switch (type) {
            case DATE -> LocalDate.parse(text);
            case TIME -> LocalTime.parse(text);
            case INTEGER -> Long.parseLong(text);
            case DECIMAL -> new BigDecimal(text);
            case TEXT -> text;
        };
    }

    // Checks that the connection and the query folder are given.
    private static void checkClasspathQueryStore(
        final Connection connection,
        final String sqlFolder
    ) {
        Preconditions.checkNotNull(
            connection,
            "ClasspathQueryStore: connection must not be null"
        );
        Preconditions.checkNotNull(
            sqlFolder,
            "ClasspathQueryStore: sqlFolder must not be null"
        );
    }
}
