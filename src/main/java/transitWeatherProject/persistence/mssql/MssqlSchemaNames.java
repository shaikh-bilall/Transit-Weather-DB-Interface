package transitWeatherProject.persistence.mssql;

import com.google.common.base.Preconditions;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static transitWeatherProject.persistence.mssql.MssqlIdentifiers.quote;

/**
 * The schema that holds the application's tables.
 */
final class MssqlSchemaNames {

    /**
     * Marks where the schema goes in the T-SQL resources.
     */
    static final String PLACEHOLDER = "{schema}";

    // The schema named after and owned by the signed-in user, or else their default schema.
    private static final String OWN_SCHEMA = """
        SELECT COALESCE(
            (SELECT name FROM sys.schemas WHERE name = USER_NAME() AND principal_id = USER_ID()),
            SCHEMA_NAME())""";

    private final String schema;

    /**
     * Stores the schema's name.
     *
     * @param schema the schema's name
     */
    MssqlSchemaNames(
        final String schema
    ) {
        checkMssqlSchemaNames(schema);

        this.schema = schema;
    }

    /**
     * Finds the schema of the signed-in user.
     *
     * @param connection the session's connection
     * @return the user's schema
     */
    static MssqlSchemaNames ofSignedInUser(
        final Connection connection
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            connection,
            "MssqlSchemaNames.ofSignedInUser: connection must not be null"
        );

        final MssqlSchemaNames names;
        try (
            Statement st = connection.createStatement();
            ResultSet rs = st.executeQuery(OWN_SCHEMA)
        ) {
            rs.next();
            names = new MssqlSchemaNames(rs.getString(1));
        }
        return names;
    }

    /**
     * @return the schema's name
     */
    String schema() {
        return schema;
    }

    /**
     * Names a table with the schema.
     *
     * @param name the table's name
     * @return the table as SQL names it
     */
    String table(
        final String name
    ) {
        Preconditions.checkNotNull(
            name,
            "MssqlSchemaNames.table: name must not be null"
        );

        return quote(schema) + "." + quote(name);
    }

    /**
     * Fills in the schema in a T-SQL resource.
     *
     * @param sql the resource's SQL
     * @return the SQL with the schema filled in
     */
    String resolve(
        final String sql
    ) {
        Preconditions.checkNotNull(
            sql,
            "MssqlSchemaNames.resolve: sql must not be null"
        );

        return sql.replace(PLACEHOLDER, quote(schema));
    }

    // Checks that the schema's name is given and not blank.
    private static void checkMssqlSchemaNames(
        final String schema
    ) {
        Preconditions.checkNotNull(
            schema,
            "MssqlSchemaNames: schema must not be null"
        );
        Preconditions.checkArgument(
            !schema.isBlank(),
            "MssqlSchemaNames: schema must not be blank"
        );
    }
}
