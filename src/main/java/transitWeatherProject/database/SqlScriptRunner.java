package transitWeatherProject.database;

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
        List<String> statements = SqlScriptParser.statements(ClasspathResources.readUtf8(resource), resource);
        Transactions.inTransaction(connection, () -> SqlStatements.execute(connection, statements));
    }
}
