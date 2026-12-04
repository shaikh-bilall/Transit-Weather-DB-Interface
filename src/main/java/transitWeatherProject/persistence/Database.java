package transitWeatherProject.persistence;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Everything that differs between database products.
 */
public interface Database extends AutoCloseable {

    /**
     * @return the session's connection
     */
    Connection connection();

    /**
     * @return the database's queries
     */
    QueryStore queries();

    /**
     * @return the database's description of its tables
     */
    Catalogue catalogue();

    /**
     * @return the database's tables and indexes
     */
    SchemaStore schema();

    /**
     * @return the database's rows
     */
    RowStore rows();

    /**
     * Closes the session.
     */
    @Override
    void close()
        throws SQLException;
}
