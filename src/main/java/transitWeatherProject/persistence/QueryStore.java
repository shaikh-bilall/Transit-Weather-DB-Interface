package transitWeatherProject.persistence;

import transitWeatherProject.logic.domain.ColumnRef;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;

import java.io.IOException;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

/**
 * The predefined and table-browse queries, in this database's SQL.
 */
public interface QueryStore {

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
    PreparedQuery query(
        final String queryId
    )
        throws SQLException,
        IOException;

    /**
     * Binds one value to a placeholder of a statement.
     *
     * @param statement the statement
     * @param position  the one-based position of the placeholder
     * @param type      the kind of value
     * @param value     the value, or {@code null} for none
     */
    void bind(
        final PreparedStatement statement,
        final int position,
        final ParameterType type,
        final Object value
    )
        throws SQLException;

    /**
     * Tells whether some row has exactly this value in a column.
     *
     * @param column the column
     * @param type   the kind of value
     * @param value  the value
     * @return {@code true} if some row has the value
     */
    boolean contains(
        final ColumnRef column,
        final ParameterType type,
        final Object value
    )
        throws SQLException;

    /**
     * Lists a column's different values.
     *
     * @param column the column
     * @param limit  the most values to list
     * @return the values, in order
     */
    List<String> distinctValues(
        final ColumnRef column,
        final int limit
    )
        throws SQLException;

    /**
     * Finds a column's smallest or largest value.
     *
     * @param column  the column
     * @param maximum {@code true} for the largest value, {@code false} for the smallest
     * @param type    the kind of value
     * @return the value, or {@code null} if the column has none
     */
    Object columnEnd(
        final ColumnRef column,
        final boolean maximum,
        final ParameterType type
    )
        throws SQLException;
}
