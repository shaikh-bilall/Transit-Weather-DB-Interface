package transitWeatherProject.logic;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.logic.domain.QueryResult;
import transitWeatherProject.logic.exceptions.ValueAboveMaximumException;
import transitWeatherProject.logic.exceptions.ValueBelowMinimumException;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.Persistence;

/**
 * A query fetches one row more than it shows, so the result can say whether it was
 * cut short.
 */
public final class TransitWeatherQueryLogic implements QueryLogic {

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
     */
    @Override
    public PreparedQuery withInput(PreparedQuery query, int parameter, String input)
            throws ValueNotADateException, ValueNotATimeException, ValueNotAWholeNumberException,
            ValueNotADecimalNumberException, ValueBelowMinimumException, ValueAboveMaximumException {
        Preconditions.checkNotNull(query, "TransitWeatherQueryLogic.withInput: query must not be null");
        Preconditions.checkElementIndex(parameter, query.parameters().size(),
                "TransitWeatherQueryLogic.withInput: parameter");
        return query.withValue(parameter, ParameterParser.parse(query.parameters().get(parameter), input));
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
