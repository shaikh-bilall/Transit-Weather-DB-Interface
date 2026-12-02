package transitWeatherProject.persistence.mssql;

import com.google.common.base.Preconditions;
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
import transitWeatherProject.utils.ClasspathResources;

/**
 * The T-SQL scripts kept as resources. A script is split into batches at lines that
 * hold only GO, because some statements, such as CREATE TRIGGER, must be alone in
 * their batch. Each table name starts with the schema placeholder
 * ({@link MssqlSchemaNames#PLACEHOLDER}), filled in when the script runs.
 */
final class TsqlScripts {

    static final String SCHEMA = "/mssql/schema.sql";
    static final String INDEXES = "/mssql/indexes.sql";

    private static final Pattern BATCH_SEPARATOR = Pattern.compile("(?im)^\\s*GO\\s*$");
    private static final Pattern CREATE_TABLE = Pattern.compile("(?i)CREATE\\s+TABLE\\s+(?:\\{schema}\\.)?\\[?(\\w+)]?");
    private static final Pattern LINE_COMMENT = Pattern.compile("--[^\\n]*");

    private TsqlScripts() {
    }

    static void run(Connection connection, MssqlSchemaNames names, String resource) throws SQLException, IOException {
        Preconditions.checkNotNull(connection, "TsqlScripts.run: connection must not be null");
        Preconditions.checkNotNull(names, "TsqlScripts.run: names must not be null");
        try (Statement st = connection.createStatement()) {
            for (String batch : batches(names.resolve(ClasspathResources.readUtf8(resource)))) {
                st.execute(batch);
            }
        }
    }

    static List<String> batches(String script) {
        Preconditions.checkNotNull(script, "TsqlScripts.batches: script must not be null");
        List<String> batches = new ArrayList<>();
        for (String batch : BATCH_SEPARATOR.split(script)) {
            if (!withoutComments(batch).isBlank()) {
                batches.add(batch);
            }
        }
        return batches;
    }

    /**
     * The database may hold other work besides this application's tables, so only
     * the tables the schema creates count as the application's.
     */
    static Set<String> schemaTables() throws IOException {
        Set<String> tables = new LinkedHashSet<>();
        Matcher matcher = CREATE_TABLE.matcher(withoutComments(ClasspathResources.readUtf8(SCHEMA)));
        while (matcher.find()) {
            tables.add(matcher.group(1));
        }
        return tables;
    }

    private static String withoutComments(String sql) {
        return LINE_COMMENT.matcher(sql).replaceAll("");
    }
}
