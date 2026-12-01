package transitWeatherProject.logic;

import java.sql.SQLException;
import java.util.List;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.logic.domain.QueryResult;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;

/**
 * Predefined queries and table browsing. Every query is prepared and bound, so
 * nothing a person enters becomes part of the SQL.
 */
public interface QueryLogic {

    List<QueryEntry> predefinedQueries();

    List<QueryEntry> browseQueries();

    PreparedQuery prepare(String queryId) throws SQLException;

    /**
     * @throws ValueNotADateException if the parameter is a date and the input isn't one
     * @throws ValueNotATimeException if the parameter is a time and the input isn't one
     * @throws ValueNotAWholeNumberException if the parameter is an integer and the input isn't one
     * @throws ValueNotADecimalNumberException if the parameter is a decimal and the input isn't a number
     */
    PreparedQuery withInput(PreparedQuery query, int parameter, String input)
            throws ValueNotADateException, ValueNotATimeException, ValueNotAWholeNumberException,
            ValueNotADecimalNumberException;

    QueryResult run(PreparedQuery query) throws SQLException;
}
