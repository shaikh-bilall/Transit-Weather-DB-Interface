package transitWeatherProject.persistence.common;

import com.google.common.base.Preconditions;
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
import transitWeatherProject.logic.domain.ColumnRef;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.persistence.QueryStore;
import transitWeatherProject.utils.ClasspathResources;

/**
 * The queries every database shares: one spec per query and one SQL file per query
 * in each database's own folder. Each database supplies how it quotes a name and how
 * it binds a value.
 */
public abstract class ClasspathQueryStore implements QueryStore {

    private final Connection connection;
    private final String sqlFolder;

    protected ClasspathQueryStore(Connection connection, String sqlFolder) {
        checkClasspathQueryStore(connection, sqlFolder);
        this.connection = connection;
        this.sqlFolder = sqlFolder;
    }

    protected abstract String quote(String identifier);

    /** How SQL names a table; by default its quoted name alone. */
    protected String table(String name) {
        return quote(name);
    }

    /** The SQL of a query file as it's run; by default unchanged. */
    protected String resolve(String sql) {
        return sql;
    }

    @Override
    public final List<QueryEntry> predefinedQueries() throws IOException {
        return entries(QueryDefinitions.PREDEFINED);
    }

    @Override
    public final List<QueryEntry> browseQueries() throws IOException {
        return entries(QueryDefinitions.BROWSE);
    }

    @Override
    public final PreparedQuery query(String queryId) throws SQLException, IOException {
        Preconditions.checkNotNull(queryId, "ClasspathQueryStore.query: queryId must not be null");
        QueryDefinition definition = QueryDefinitions.read(queryId);
        NamedParameters.PositionalSql sql = NamedParameters.toPositional(
                resolve(ClasspathResources.readUtf8(sqlFolder + queryId + ".sql")), definition.parameterNames());
        return new PreparedQuery(queryId, definition.title(), definition.description(), sql.sql(),
                definition.parameters(), defaultValues(definition), sql.bindingOrder());
    }

    private static List<QueryEntry> entries(String menu) throws IOException {
        List<QueryEntry> entries = new ArrayList<>();
        for (String id : QueryDefinitions.ids(menu)) {
            entries.add(new QueryEntry(id, QueryDefinitions.read(id).title()));
        }
        return entries;
    }

    private List<Object> defaultValues(QueryDefinition definition) throws SQLException {
        List<Object> values = new ArrayList<>();
        for (int i = 0; i < definition.parameters().size(); i++) {
            Optional<DefaultSource> source = definition.defaults().get(i);
            values.add(source.isEmpty() ? null : defaultValue(source.get(), definition.parameters().get(i).type()));
        }
        return values;
    }

    private Object defaultValue(DefaultSource source, ParameterType type) throws SQLException {
        return switch (source) {
            case DefaultSource.ColumnEnd end -> lookUp(end, type);
            case DefaultSource.Fixed fixed -> parse(fixed.text(), type);
        };
    }

    private Object lookUp(DefaultSource.ColumnEnd source, ParameterType type) throws SQLException {
        return columnEnd(new ColumnRef(source.table(), source.column()), source.maximum(), type);
    }

    @Override
    public final Object columnEnd(ColumnRef column, boolean maximum, ParameterType type) throws SQLException {
        Preconditions.checkNotNull(column, "ClasspathQueryStore.columnEnd: column must not be null");
        Preconditions.checkNotNull(type, "ClasspathQueryStore.columnEnd: type must not be null");
        String sql = "SELECT " + (maximum ? "MAX(" : "MIN(") + quote(column.column()) + ") FROM "
                + table(column.table());
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            String text = rs.getString(1);
            return text == null ? null : parse(text, type);
        }
    }

    /** Written with EXISTS, which both databases accept, so it stops at the first match. */
    @Override
    public final boolean contains(ColumnRef column, ParameterType type, Object value) throws SQLException {
        Preconditions.checkNotNull(column, "ClasspathQueryStore.contains: column must not be null");
        Preconditions.checkNotNull(type, "ClasspathQueryStore.contains: type must not be null");
        Preconditions.checkNotNull(value, "ClasspathQueryStore.contains: value must not be null");
        String sql = "SELECT CASE WHEN EXISTS (SELECT 1 FROM " + table(column.table()) + " WHERE "
                + quote(column.column()) + " = ?) THEN 1 ELSE 0 END";
        try (PreparedStatement st = connection.prepareStatement(sql)) {
            bind(st, 1, type, value);
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                return rs.getInt(1) == 1;
            }
        }
    }

    /** The row cap is set on the statement, since the databases write a limit differently. */
    @Override
    public final List<String> distinctValues(ColumnRef column, int limit) throws SQLException {
        Preconditions.checkNotNull(column, "ClasspathQueryStore.distinctValues: column must not be null");
        Preconditions.checkArgument(limit > 0, "ClasspathQueryStore.distinctValues: limit must be positive");
        String name = quote(column.column());
        String sql = "SELECT DISTINCT " + name + " FROM " + table(column.table()) + " WHERE " + name
                + " IS NOT NULL ORDER BY " + name;
        List<String> values = new ArrayList<>();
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

    private static Object parse(String text, ParameterType type) {
        return switch (type) {
            case DATE -> LocalDate.parse(text);
            case TIME -> LocalTime.parse(text);
            case INTEGER -> Long.parseLong(text);
            case DECIMAL -> new BigDecimal(text);
            case TEXT -> text;
        };
    }

    private static void checkClasspathQueryStore(Connection connection, String sqlFolder) {
        Preconditions.checkNotNull(connection, "ClasspathQueryStore: connection must not be null");
        Preconditions.checkNotNull(sqlFolder, "ClasspathQueryStore: sqlFolder must not be null");
    }
}
