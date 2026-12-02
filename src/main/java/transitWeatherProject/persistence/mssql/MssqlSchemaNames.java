package transitWeatherProject.persistence.mssql;

import static transitWeatherProject.persistence.mssql.MssqlIdentifiers.quote;

import com.google.common.base.Preconditions;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * The schema that holds the application's tables. On a shared server, such as the
 * course's, every user signs in to the same database, has their own schema named
 * after them, and can't create anything in the default schema dbo. So every name is
 * written with the schema: the T-SQL resources write {@value #PLACEHOLDER} before
 * each table, and it's replaced with this schema when they run.
 */
final class MssqlSchemaNames {

    static final String PLACEHOLDER = "{schema}";

    /** The schema named after and owned by the signed-in user, or else their default schema. */
    private static final String OWN_SCHEMA = """
            SELECT COALESCE(
                (SELECT name FROM sys.schemas WHERE name = USER_NAME() AND principal_id = USER_ID()),
                SCHEMA_NAME())""";

    private final String schema;

    MssqlSchemaNames(String schema) {
        Preconditions.checkNotNull(schema, "MssqlSchemaNames: schema must not be null");
        Preconditions.checkArgument(!schema.isBlank(), "MssqlSchemaNames: schema must not be blank");
        this.schema = schema;
    }

    static MssqlSchemaNames ofSignedInUser(Connection connection) throws SQLException {
        Preconditions.checkNotNull(connection, "MssqlSchemaNames.ofSignedInUser: connection must not be null");
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(OWN_SCHEMA)) {
            rs.next();
            return new MssqlSchemaNames(rs.getString(1));
        }
    }

    String schema() {
        return schema;
    }

    String table(String name) {
        Preconditions.checkNotNull(name, "MssqlSchemaNames.table: name must not be null");
        return quote(schema) + "." + quote(name);
    }

    String resolve(String sql) {
        Preconditions.checkNotNull(sql, "MssqlSchemaNames.resolve: sql must not be null");
        return sql.replace(PLACEHOLDER, quote(schema));
    }
}
