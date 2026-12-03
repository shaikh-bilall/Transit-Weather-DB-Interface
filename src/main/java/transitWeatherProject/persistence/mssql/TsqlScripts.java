package transitWeatherProject.persistence.mssql;

import com.google.common.base.Preconditions;

import transitWeatherProject.utils.ClasspathResources;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The T-SQL scripts kept as resources.
 */
final class TsqlScripts {

    /**
     * The script that creates the tables.
     */
    static final String SCHEMA = "/mssql/schema.sql";
    /**
     * The script that creates the indexes.
     */
    static final String INDEXES = "/mssql/indexes.sql";

    // Some statements, such as CREATE TRIGGER, must be alone in their batch.
    private static final Pattern BATCH_SEPARATOR = Pattern.compile("(?im)^\\s*GO\\s*$");
    private static final Pattern CREATE_TABLE = Pattern.compile(
        "(?i)CREATE\\s+TABLE\\s+(?:\\{schema}\\.)?\\[?(\\w+)]?"
    );
    private static final Pattern LINE_COMMENT = Pattern.compile("--[^\\n]*");

    // Prevents instantiation.
    private TsqlScripts() {
    }

    /**
     * Runs a script in the application's schema.
     *
     * @param connection the session's connection
     * @param names      the schema that holds the application's tables
     * @param resource   the script
     */
    static void run(
        final Connection connection,
        final MssqlSchemaNames names,
        final String resource
    )
        throws SQLException,
        IOException
    {
        Preconditions.checkNotNull(
            connection,
            "TsqlScripts.run: connection must not be null"
        );
        Preconditions.checkNotNull(
            names,
            "TsqlScripts.run: names must not be null"
        );

        try (Statement st = connection.createStatement()) {
            for (String batch : batches(names.resolve(ClasspathResources.readUtf8(resource)))) {
                st.execute(batch);
            }
        }
    }

    /**
     * Splits a script into the batches that run on their own.
     *
     * @param script the script
     * @return the batches that hold any SQL, in order
     */
    static List<String> batches(
        final String script
    ) {
        Preconditions.checkNotNull(
            script,
            "TsqlScripts.batches: script must not be null"
        );

        final List<String> batches = new ArrayList<>();
        for (String batch : BATCH_SEPARATOR.split(script)) {
            if (!withoutComments(batch).isBlank()) {
                batches.add(batch);
            }
        }
        return batches;
    }

    /**
     * Lists the tables the schema script creates.
     *
     * @return the names of the application's tables
     */
    static Set<String> schemaTables()
        throws IOException
    {
        final Set<String> tables = new LinkedHashSet<>();
        final Matcher matcher = CREATE_TABLE.matcher(withoutComments(ClasspathResources.readUtf8(SCHEMA)));
        while (matcher.find()) {
            tables.add(matcher.group(1));
        }
        return tables;
    }

    // Removes the line comments from SQL.
    private static String withoutComments(
        final String sql
    ) {
        return LINE_COMMENT.matcher(sql).replaceAll("");
    }
}
