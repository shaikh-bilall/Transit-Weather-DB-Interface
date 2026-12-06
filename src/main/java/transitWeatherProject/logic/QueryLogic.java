package transitWeatherProject.logic;

import transitWeatherProject.logic.domain.DataPeriod;
import transitWeatherProject.logic.domain.ParameterSpec;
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

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Predefined queries and table browsing.
 */
public interface QueryLogic {

    /**
     * @return the predefined queries, in menu order
     */
    List<QueryEntry> predefinedQueries()
        throws IOException;

    /**
     * @return the queries that browse each table, in menu order
     */
    List<QueryEntry> browseQueries()
        throws IOException;

    /**
     * Prepares a query with its default values.
     *
     * @param queryId the query's identifier
     * @return the query, ready to run
     */
    PreparedQuery prepare(
        final String queryId
    )
        throws SQLException,
        IOException;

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
    PreparedQuery withInput(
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
        EndDateBeforeDataException;

    /**
     * Lists the values a text parameter may take.
     *
     * @param parameter the parameter
     * @param limit     the most values to list
     * @return the values, in order
     */
    List<String> knownValues(
        final ParameterSpec parameter,
        final int limit
    )
        throws SQLException;

    /**
     * Finds the first or last date in the data for a date parameter.
     *
     * @param parameter the parameter
     * @param last      {@code true} for the last date, {@code false} for the first
     * @return the date, or {@code null} if the data has none
     */
    Object dataEnd(
        final ParameterSpec parameter,
        final boolean last
    )
        throws SQLException;

    /**
     * Finds the period the database has data for.
     *
     * @return the period, or empty if the database has no data yet
     */
    Optional<DataPeriod> dataPeriod()
        throws SQLException;

    /**
     * Runs a query.
     *
     * @param query the query, with its current values
     * @return the first rows of its result
     */
    QueryResult run(
        final PreparedQuery query
    )
        throws SQLException;
}
