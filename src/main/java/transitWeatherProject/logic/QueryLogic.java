package transitWeatherProject.logic;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.logic.domain.QueryResult;
import transitWeatherProject.logic.exceptions.ValueAboveMaximumException;
import transitWeatherProject.logic.exceptions.ValueBelowMinimumException;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;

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
     */
    PreparedQuery withInput(PreparedQuery query, int parameter, String input)
            throws ValueNotADateException, ValueNotATimeException, ValueNotAWholeNumberException,
            ValueNotADecimalNumberException, ValueBelowMinimumException, ValueAboveMaximumException;

    QueryResult run(PreparedQuery query) throws SQLException;
}
