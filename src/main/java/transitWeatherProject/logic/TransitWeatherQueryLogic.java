package transitWeatherProject.logic;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.ColumnRef;
import transitWeatherProject.logic.domain.DataPeriod;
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

import java.io.IOException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The {@link QueryLogic} of the transit and weather database.
 */
public final class TransitWeatherQueryLogic implements QueryLogic {

    private static final String START_DATE = "StartDate";
    private static final String END_DATE = "EndDate";
    // Every dated row refers to an hour of weather, so these dates span all the data.
    private static final ColumnRef DATES = new ColumnRef("TimeAndWeather", "Date");

    private final int rowLimit;

    /**
     * Starts the query logic.
     *
     * @param rowLimit the most rows a result shows
     */
    public TransitWeatherQueryLogic(
        final int rowLimit
    ) {
        checkTransitWeatherQueryLogic(rowLimit);

        this.rowLimit = rowLimit;
    }

    /**
     * @return the predefined queries, in menu order
     */
    @Override
    public List<QueryEntry> predefinedQueries()
        throws IOException
    {
        return Persistence.get().queries().predefinedQueries();
    }

    /**
     * @return the queries that browse each table, in menu order
     */
    @Override
    public List<QueryEntry> browseQueries()
        throws IOException
    {
        return Persistence.get().queries().browseQueries();
    }

    /**
     * Prepares a query with its default values.
     *
     * @param queryId the query's identifier
     * @return the query, ready to run
     */
    @Override
    public PreparedQuery prepare(
        final String queryId
    )
        throws SQLException,
        IOException
    {
        Preconditions.checkNotNull(
            queryId,
            "TransitWeatherQueryLogic.prepare: queryId must not be null"
        );

        return Persistence.get().queries().query(queryId);
    }

    /**
     * Sets one parameter of a query from what the user typed.
     *
     * @param query     the query
     * @param parameter the zero-based index of the parameter
     * @param input     what the user typed
     * @return a new query with the parameter set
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
    public PreparedQuery withInput(
        final PreparedQuery query,
        final int parameter,
        final String input
    )
        throws SQLException,
        ValueNotADateException,
        ValueNotATimeException,
        ValueNotAWholeNumberException,
        ValueNotADecimalNumberException,
        ValueBelowMinimumException,
        ValueAboveMaximumException,
        StartDateAfterEndDateException,
        EndDateBeforeStartDateException,
        ValueNotInDataException,
        StartDateAfterDataException,
        EndDateBeforeDataException
    {
        Preconditions.checkNotNull(
            query,
            "TransitWeatherQueryLogic.withInput: query must not be null"
        );
        Preconditions.checkElementIndex(
            parameter,
            query.parameters().size(),
            "TransitWeatherQueryLogic.withInput: parameter"
        );

        final ParameterSpec spec = query.parameters().get(parameter);
        final Object value = ParameterParser.parse(spec, input);
        checkDateRange(query, spec.name(), value);
        checkAgainstData(spec, value);

        return query.withValue(parameter, value);
    }

    /**
     * Lists the values a text parameter may take.
     *
     * @param parameter the parameter
     * @param limit     the most values to list
     * @return the values, in order
     */
    @Override
    public List<String> knownValues(
        final ParameterSpec parameter,
        final int limit
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            parameter,
            "TransitWeatherQueryLogic.knownValues: parameter must not be null"
        );
        Preconditions.checkArgument(
            parameter.knownValues().isPresent(),
            "TransitWeatherQueryLogic.knownValues: the parameter has no known values"
        );

        return Persistence.get().queries().distinctValues(parameter.knownValues().get(), limit);
    }

    /**
     * Finds the first or last date in the data for a date parameter.
     *
     * @param parameter the parameter
     * @param last      {@code true} for the last date, {@code false} for the first
     * @return the date, or {@code null} if the data has none
     */
    @Override
    public Object dataEnd(
        final ParameterSpec parameter,
        final boolean last
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            parameter,
            "TransitWeatherQueryLogic.dataEnd: parameter must not be null"
        );
        Preconditions.checkArgument(
            parameter.knownValues().isPresent(),
            "TransitWeatherQueryLogic.dataEnd: the parameter has no known values"
        );

        return Persistence.get().queries().columnEnd(parameter.knownValues().get(), last, parameter.type());
    }

    /**
     * Finds the period the database has data for.
     *
     * @return the period, or empty if the database has no data yet
     */
    @Override
    public Optional<DataPeriod> dataPeriod()
        throws SQLException
    {
        final QueryStore store = Persistence.get().queries();
        final Optional<DataPeriod> period;
        if (
            store.columnEnd(DATES, false, ParameterType.DATE) instanceof LocalDate first &&
            store.columnEnd(DATES, true, ParameterType.DATE) instanceof LocalDate last
        ) {
            period = Optional.of(new DataPeriod(first, last));
        } else {
            period = Optional.empty();
        }
        return period;
    }

    /**
     * Runs a query.
     *
     * @param query the query, with its current values
     * @return the first rows of its result
     */
    @Override
    public QueryResult run(
        final PreparedQuery query
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            query,
            "TransitWeatherQueryLogic.run: query must not be null"
        );

        final Database database = Persistence.get();
        final QueryResult result;
        try (PreparedStatement statement = database.connection().prepareStatement(query.sql())) {
            bindAll(database, statement, query);
            try (ResultSet resultSet = statement.executeQuery()) {
                result = readResult(resultSet);
            }
        }
        return result;
    }

    // Checks that the row limit is positive.
    private static void checkTransitWeatherQueryLogic(
        final int rowLimit
    ) {
        Preconditions.checkArgument(
            rowLimit > 0,
            "TransitWeatherQueryLogic: rowLimit must be positive"
        );
    }

    // Refuses a value the data can't contain, since it could only match nothing.
    private static void checkAgainstData(
        final ParameterSpec spec,
        final Object value
    )
        throws SQLException,
        ValueNotInDataException,
        StartDateAfterDataException,
        EndDateBeforeDataException
    {
        if (
            value != null &&
            spec.knownValues().isPresent()
        ) {
            final ColumnRef column = spec.knownValues().get();
            final QueryStore store = Persistence.get().queries();
            if (
                spec.type() == ParameterType.TEXT &&
                !store.contains(column, spec.type(), value)
            ) {
                throw new ValueNotInDataException();
            }
            if (
                spec.type() == ParameterType.DATE &&
                spec.name().equals(START_DATE) &&
                store.columnEnd(column, true, spec.type()) instanceof LocalDate last &&
                ((LocalDate) value).isAfter(last)
            ) {
                throw new StartDateAfterDataException();
            }
            if (
                spec.type() == ParameterType.DATE &&
                spec.name().equals(END_DATE) &&
                store.columnEnd(column, false, spec.type()) instanceof LocalDate first &&
                ((LocalDate) value).isBefore(first)
            ) {
                throw new EndDateBeforeDataException();
            }
        }
    }

    // Checks that a new date keeps the query's date range from running backwards.
    private static void checkDateRange(
        final PreparedQuery query,
        final String name,
        final Object value
    )
        throws StartDateAfterEndDateException,
        EndDateBeforeStartDateException
    {
        if (value instanceof LocalDate date) {
            if (
                name.equals(START_DATE) &&
                valueOf(query, END_DATE) instanceof LocalDate end &&
                date.isAfter(end)
            ) {
                throw new StartDateAfterEndDateException();
            }
            if (
                name.equals(END_DATE) &&
                valueOf(query, START_DATE) instanceof LocalDate start &&
                date.isBefore(start)
            ) {
                throw new EndDateBeforeStartDateException();
            }
        }
    }

    // Returns the current value of the parameter with the given name, if the query has one.
    private static Object valueOf(
        final PreparedQuery query,
        final String name
    ) {
        Object value = null;
        boolean found = false;
        int i = 0;
        while (
            !found &&
            i < query.parameters().size()
        ) {
            if (query.parameters().get(i).name().equals(name)) {
                value = query.values().get(i);
                found = true;
            }
            i++;
        }
        return value;
    }

    // Binds the query's values and its row limit to the statement's placeholders.
    private void bindAll(
        final Database database,
        final PreparedStatement statement,
        final PreparedQuery query
    )
        throws SQLException
    {
        for (int i = 0; i < query.bindingOrder().size(); i++) {
            final int parameter = query.bindingOrder().get(i);
            if (parameter == PreparedQuery.ROW_LIMIT) {
                database.queries().bind(
                    statement,
                    i + 1,
                    ParameterType.INTEGER,
                    rowLimit + 1L
                );
            } else {
                database.queries().bind(
                    statement,
                    i + 1,
                    query.parameters().get(parameter).type(),
                    query.values().get(parameter)
                );
            }
        }
    }

    // Reads the first rows of a result and whether it has more.
    private QueryResult readResult(
        final ResultSet resultSet
    )
        throws SQLException
    {
        final ResultSetMetaData metadata = resultSet.getMetaData();
        final List<String> columns = new ArrayList<>();
        for (int c = 1; c <= metadata.getColumnCount(); c++) {
            columns.add(metadata.getColumnLabel(c));
        }

        final List<List<String>> rows = new ArrayList<>();
        boolean moreRows = false;
        while (
            !moreRows &&
            resultSet.next()
        ) {
            if (rows.size() == rowLimit) {
                moreRows = true;
            } else {
                rows.add(readRow(resultSet, columns.size()));
            }
        }

        return new QueryResult(columns, rows, moreRows);
    }

    // Reads one row, showing a missing value the same way in every query.
    private static List<String> readRow(
        final ResultSet resultSet,
        final int columnCount
    )
        throws SQLException
    {
        final List<String> row = new ArrayList<>(columnCount);
        for (int c = 1; c <= columnCount; c++) {
            final String cell = resultSet.getString(c);
            row.add((cell == null) ? QueryResult.NULL : cell);
        }
        return row;
    }
}
