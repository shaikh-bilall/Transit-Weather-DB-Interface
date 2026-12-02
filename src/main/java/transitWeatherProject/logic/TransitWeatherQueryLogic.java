package transitWeatherProject.logic;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import transitWeatherProject.logic.domain.ColumnRef;
import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.logic.domain.QueryResult;
import transitWeatherProject.logic.exceptions.EndDateBeforeDataException;
import transitWeatherProject.logic.exceptions.EndDateBeforeStartDateException;
import transitWeatherProject.logic.exceptions.StartDateAfterDataException;
import transitWeatherProject.logic.exceptions.StartDateAfterEndDateException;
import transitWeatherProject.logic.exceptions.ValueAboveMaximumException;
import transitWeatherProject.logic.exceptions.ValueBelowMinimumException;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;
import transitWeatherProject.logic.exceptions.ValueNotInDataException;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.Persistence;
import transitWeatherProject.persistence.QueryStore;

/**
 * A query fetches one row more than it shows, so the result can say whether it was
 * cut short.
 */
public final class TransitWeatherQueryLogic implements QueryLogic {

    private static final String START_DATE = "StartDate";
    private static final String END_DATE = "EndDate";

    private final int rowLimit;

    public TransitWeatherQueryLogic(int rowLimit) {
        Preconditions.checkArgument(rowLimit > 0, "TransitWeatherQueryLogic: rowLimit must be positive");
        this.rowLimit = rowLimit;
    }

    @Override
    public List<QueryEntry> predefinedQueries() throws IOException {
        return Persistence.get().queries().predefinedQueries();
    }

    @Override
    public List<QueryEntry> browseQueries() throws IOException {
        return Persistence.get().queries().browseQueries();
    }

    @Override
    public PreparedQuery prepare(String queryId) throws SQLException, IOException {
        Preconditions.checkNotNull(queryId, "TransitWeatherQueryLogic.prepare: queryId must not be null");
        return Persistence.get().queries().query(queryId);
    }

    /**
     * @throws ValueNotADateException if the parameter is a date and the input isn't one
     * @throws ValueNotATimeException if the parameter is a time and the input isn't one
     * @throws ValueNotAWholeNumberException if the parameter is an integer and the input isn't one
     * @throws ValueNotADecimalNumberException if the parameter is a decimal and the input isn't a number
     * @throws ValueBelowMinimumException if the number is below the parameter's minimum
     * @throws ValueAboveMaximumException if the number is above the parameter's maximum
     * @throws StartDateAfterEndDateException if the first date is after the query's last date
     * @throws EndDateBeforeStartDateException if the last date is before the query's first date
     * @throws ValueNotInDataException if the text isn't one of the values in the data
     * @throws StartDateAfterDataException if the first date is after the last date in the data
     * @throws EndDateBeforeDataException if the last date is before the first date in the data
     */
    @Override
    public PreparedQuery withInput(PreparedQuery query, int parameter, String input)
            throws SQLException, ValueNotADateException, ValueNotATimeException, ValueNotAWholeNumberException,
            ValueNotADecimalNumberException, ValueBelowMinimumException, ValueAboveMaximumException,
            StartDateAfterEndDateException, EndDateBeforeStartDateException, ValueNotInDataException,
            StartDateAfterDataException, EndDateBeforeDataException {
        Preconditions.checkNotNull(query, "TransitWeatherQueryLogic.withInput: query must not be null");
        Preconditions.checkElementIndex(parameter, query.parameters().size(),
                "TransitWeatherQueryLogic.withInput: parameter");
        ParameterSpec spec = query.parameters().get(parameter);
        Object value = ParameterParser.parse(spec, input);
        checkDateRange(query, spec.name(), value);
        checkAgainstData(spec, value);
        return query.withValue(parameter, value);
    }

    @Override
    public List<String> knownValues(ParameterSpec parameter, int limit) throws SQLException {
        Preconditions.checkNotNull(parameter, "TransitWeatherQueryLogic.knownValues: parameter must not be null");
        Preconditions.checkArgument(parameter.knownValues().isPresent(),
                "TransitWeatherQueryLogic.knownValues: the parameter has no known values");
        return Persistence.get().queries().distinctValues(parameter.knownValues().get(), limit);
    }

    @Override
    public Object dataEnd(ParameterSpec parameter, boolean last) throws SQLException {
        Preconditions.checkNotNull(parameter, "TransitWeatherQueryLogic.dataEnd: parameter must not be null");
        Preconditions.checkArgument(parameter.knownValues().isPresent(),
                "TransitWeatherQueryLogic.dataEnd: the parameter has no known values");
        return Persistence.get().queries().columnEnd(parameter.knownValues().get(), last, parameter.type());
    }

    /**
     * A value that the data can't contain would only match nothing, so it's refused
     * here rather than shown as an empty result. A value left empty (any) isn't checked.
     */
    private static void checkAgainstData(ParameterSpec spec, Object value)
            throws SQLException, ValueNotInDataException, StartDateAfterDataException, EndDateBeforeDataException {
        if (value == null || spec.knownValues().isEmpty()) {
            return;
        }
        ColumnRef column = spec.knownValues().get();
        QueryStore store = Persistence.get().queries();
        if (spec.type() == ParameterType.TEXT && !store.contains(column, spec.type(), value)) {
            throw new ValueNotInDataException();
        }
        if (spec.type() == ParameterType.DATE && spec.name().equals(START_DATE)
                && store.columnEnd(column, true, spec.type()) instanceof LocalDate last
                && ((LocalDate) value).isAfter(last)) {
            throw new StartDateAfterDataException();
        }
        if (spec.type() == ParameterType.DATE && spec.name().equals(END_DATE)
                && store.columnEnd(column, false, spec.type()) instanceof LocalDate first
                && ((LocalDate) value).isBefore(first)) {
            throw new EndDateBeforeDataException();
        }
    }

    /**
     * A query's date range is its StartDate and EndDate parameters. A new first date
     * may not come after the last date, nor a new last date before the first; a date
     * left empty (any) limits nothing.
     */
    private static void checkDateRange(PreparedQuery query, String name, Object value)
            throws StartDateAfterEndDateException, EndDateBeforeStartDateException {
        if (!(value instanceof LocalDate date)) {
            return;
        }
        if (name.equals(START_DATE)
                && valueOf(query, END_DATE) instanceof LocalDate end && date.isAfter(end)) {
            throw new StartDateAfterEndDateException();
        }
        if (name.equals(END_DATE)
                && valueOf(query, START_DATE) instanceof LocalDate start && date.isBefore(start)) {
            throw new EndDateBeforeStartDateException();
        }
    }

    private static Object valueOf(PreparedQuery query, String name) {
        for (int i = 0; i < query.parameters().size(); i++) {
            if (query.parameters().get(i).name().equals(name)) {
                return query.values().get(i);
            }
        }
        return null;
    }

    @Override
    public QueryResult run(PreparedQuery query) throws SQLException {
        Preconditions.checkNotNull(query, "TransitWeatherQueryLogic.run: query must not be null");
        Database database = Persistence.get();
        try (PreparedStatement statement = database.connection().prepareStatement(query.sql())) {
            bindAll(database, statement, query);
            try (ResultSet rs = statement.executeQuery()) {
                return readResult(rs);
            }
        }
    }

    private void bindAll(Database database, PreparedStatement statement, PreparedQuery query) throws SQLException {
        for (int i = 0; i < query.bindingOrder().size(); i++) {
            int parameter = query.bindingOrder().get(i);
            if (parameter == PreparedQuery.ROW_LIMIT) {
                database.queries().bind(statement, i + 1, ParameterType.INTEGER, rowLimit + 1L);
            } else {
                database.queries().bind(statement, i + 1, query.parameters().get(parameter).type(),
                        query.values().get(parameter));
            }
        }
    }

    private QueryResult readResult(ResultSet rs) throws SQLException {
        ResultSetMetaData metadata = rs.getMetaData();
        List<String> columns = new ArrayList<>();
        for (int c = 1; c <= metadata.getColumnCount(); c++) {
            columns.add(metadata.getColumnLabel(c));
        }
        List<List<String>> rows = new ArrayList<>();
        boolean moreRows = false;
        while (rs.next()) {
            if (rows.size() == rowLimit) {
                moreRows = true;
                break;
            }
            rows.add(readRow(rs, columns.size()));
        }
        return new QueryResult(columns, rows, moreRows);
    }

    private static List<String> readRow(ResultSet rs, int columnCount) throws SQLException {
        List<String> row = new ArrayList<>(columnCount);
        for (int c = 1; c <= columnCount; c++) {
            String cell = rs.getString(c);
            row.add(cell == null ? QueryResult.NULL : cell);
        }
        return row;
    }
}
