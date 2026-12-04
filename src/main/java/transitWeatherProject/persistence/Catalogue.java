package transitWeatherProject.persistence;

import transitWeatherProject.logic.domain.TableSchema;

import java.sql.SQLException;
import java.util.List;

/**
 * The tables the database has, as the database describes them.
 */
public interface Catalogue {

    /**
     * @return the shape of every table
     */
    List<TableSchema> tables()
        throws SQLException;
}
