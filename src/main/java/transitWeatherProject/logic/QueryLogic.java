package transitWeatherProject.logic;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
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

/**
 * Predefined queries and table browsing. Every query is prepared and bound, so
 * nothing a person enters becomes part of the SQL.
 */
public interface QueryLogic {

    List<QueryEntry> predefinedQueries() throws IOException;

    List<QueryEntry> browseQueries() throws IOException;

    PreparedQuery prepare(String queryId) throws SQLException, IOException;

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
    PreparedQuery withInput(PreparedQuery query, int parameter, String input)
            throws SQLException, ValueNotADateException, ValueNotATimeException, ValueNotAWholeNumberException,
            ValueNotADecimalNumberException, ValueBelowMinimumException, ValueAboveMaximumException,
            StartDateAfterEndDateException, EndDateBeforeStartDateException, ValueNotInDataException,
            StartDateAfterDataException, EndDateBeforeDataException;


    /** The values a parameter's text may take, in order, at most {@code limit} of them. */
    List<String> knownValues(ParameterSpec parameter, int limit) throws SQLException;

    /** The first or last of a date parameter's dates in the data, or null when there are none. */
    Object dataEnd(ParameterSpec parameter, boolean last) throws SQLException;

    QueryResult run(PreparedQuery query) throws SQLException;
}
