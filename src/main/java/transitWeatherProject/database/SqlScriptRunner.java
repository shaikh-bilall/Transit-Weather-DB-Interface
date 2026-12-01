package transitWeatherProject.database;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import transitWeatherProject.utils.ClasspathResources;
import transitWeatherProject.utils.SqlStatements;
import transitWeatherProject.utils.Transactions;

public final class SqlScriptRunner {

    private SqlScriptRunner() {
    }

    public static void runResource(Connection connection, String resource) throws SQLException, IOException {
        Preconditions.checkNotNull(connection, "SqlScriptRunner.runResource: connection must not be null");
        Preconditions.checkNotNull(resource, "SqlScriptRunner.runResource: resource must not be null");
        List<String> statements = SqlScriptParser.statements(ClasspathResources.readUtf8(resource));
        Transactions.inTransaction(connection, () -> SqlStatements.execute(connection, statements));
    }
}
