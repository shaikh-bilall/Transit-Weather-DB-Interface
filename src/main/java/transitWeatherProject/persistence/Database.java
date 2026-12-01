package transitWeatherProject.persistence;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Everything that differs between database products. Code above this layer never
 * contains SQL written for one product.
 *
 * <p>There's one connection for the whole session, with foreign keys enforced and
 * auto-commit on between calls.
 */
public interface Database extends AutoCloseable {

    Connection connection();

    QueryStore queries();

    Catalogue catalogue();

    SchemaStore schema();

    RowStore rows();

    @Override
    void close() throws SQLException;
}
