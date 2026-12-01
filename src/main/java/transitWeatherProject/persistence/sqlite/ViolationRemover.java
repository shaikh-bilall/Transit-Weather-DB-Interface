package transitWeatherProject.persistence.sqlite;

import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.quote;
import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.quoteAll;

import com.google.common.base.Preconditions;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import transitWeatherProject.logic.domain.RemovedRows;
import transitWeatherProject.logic.domain.TableSchema;

final class ViolationRemover {

    private final Connection connection;

    ViolationRemover(Connection connection) {
        Preconditions.checkNotNull(connection, "ViolationRemover: connection must not be null");
        this.connection = connection;
    }

    RemovedRows deleteWhere(TableSchema table, String condition) throws SQLException {
        String from = " FROM " + quote(table.name) + " WHERE " + condition;
        try (Statement st = connection.createStatement()) {
            List<String> samples = sampleKeys(st, table, from);
            if (samples.isEmpty()) {
                return new RemovedRows(0, List.of());
            }
            return new RemovedRows(st.executeUpdate("DELETE" + from), samples);
        }
    }

    private static List<String> sampleKeys(Statement st, TableSchema table, String from) throws SQLException {
        List<String> samples = new ArrayList<>();
        String query = "SELECT " + quoteAll(table.primaryKey) + from + " LIMIT " + RemovedRows.SAMPLE_KEYS;
        try (ResultSet rs = st.executeQuery(query)) {
            while (rs.next()) {
                samples.add(formatKey(rs, table.primaryKey.size()));
            }
        }
        return samples;
    }

    private static String formatKey(ResultSet rs, int keyColumns) throws SQLException {
        List<String> values = new ArrayList<>(keyColumns);
        for (int i = 1; i <= keyColumns; i++) {
            values.add(String.valueOf(rs.getString(i)));
        }
        return values.size() == 1 ? values.get(0) : "(" + String.join(", ", values) + ")";
    }
}
