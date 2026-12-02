package transitWeatherProject.persistence;

import java.io.IOException;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import transitWeatherProject.logic.domain.ColumnRef;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;

/**
 * The predefined and table-browse queries in this database's SQL. Each query has
 * the same logical parameters, in the same order, in every database's version.
 */
public interface QueryStore {

    List<QueryEntry> predefinedQueries() throws IOException;

    List<QueryEntry> browseQueries() throws IOException;

    /**
     * Range parameters default to the current minimum or maximum in the database,
     * so the defaults are looked up each time a query is prepared.
     */
    PreparedQuery query(String queryId) throws SQLException, IOException;

    void bind(PreparedStatement statement, int position, ParameterType type, Object value) throws SQLException;

    /** Whether some row has exactly this value in the column. */
    boolean contains(ColumnRef column, ParameterType type, Object value) throws SQLException;

    /** The column's different values in order, at most {@code limit} of them. */
    List<String> distinctValues(ColumnRef column, int limit) throws SQLException;

    /** The column's smallest or largest value, or null when it has none. */
    Object columnEnd(ColumnRef column, boolean maximum, ParameterType type) throws SQLException;
}
