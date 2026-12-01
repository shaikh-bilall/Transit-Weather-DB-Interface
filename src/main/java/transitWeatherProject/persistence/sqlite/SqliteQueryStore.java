package transitWeatherProject.persistence.sqlite;

import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.quote;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.persistence.QueryStore;
import transitWeatherProject.persistence.common.DefaultSource;
import transitWeatherProject.persistence.common.NamedParameters;
import transitWeatherProject.persistence.common.QueryDefinition;
import transitWeatherProject.persistence.common.QueryDefinitions;
import transitWeatherProject.utils.ClasspathResources;

/**
 * Dates and times are stored as text ({@code YYYY-MM-DD}, {@code HH:MM:SS}), so they
 * are bound as text in that form and compare in time order.
 */
final class SqliteQueryStore implements QueryStore {

    private static final String SQL_FOLDER = "/sqlite/queries/";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Connection connection;

    SqliteQueryStore(Connection connection) {
        Preconditions.checkNotNull(connection, "SqliteQueryStore: connection must not be null");
        this.connection = connection;
    }

    @Override
    public List<QueryEntry> predefinedQueries() throws IOException {
        return entries(QueryDefinitions.PREDEFINED);
    }

    @Override
    public List<QueryEntry> browseQueries() throws IOException {
        return entries(QueryDefinitions.BROWSE);
    }

    @Override
    public PreparedQuery query(String queryId) throws SQLException, IOException {
        Preconditions.checkNotNull(queryId, "SqliteQueryStore.query: queryId must not be null");
        QueryDefinition definition = QueryDefinitions.read(queryId);
        NamedParameters.PositionalSql sql = NamedParameters.toPositional(
                ClasspathResources.readUtf8(SQL_FOLDER + queryId + ".sql"), definition.parameterNames());
        return new PreparedQuery(queryId, definition.title(), definition.description(), sql.sql(),
                definition.parameters(), defaultValues(definition), sql.bindingOrder());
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
        String sql = "SELECT " + (source.maximum() ? "MAX(" : "MIN(") + quote(source.column()) + ") FROM "
                + quote(source.table());
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            String text = rs.getString(1);
            return text == null ? null : parse(text, type);
        }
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
}
