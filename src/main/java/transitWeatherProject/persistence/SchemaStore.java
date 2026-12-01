package transitWeatherProject.persistence;

import java.io.IOException;
import java.sql.SQLException;

public interface SchemaStore {

    void recreateTables() throws SQLException, IOException;

    void createIndexes() throws SQLException, IOException;

    void updateStatistics() throws SQLException;
}
