package transitWeatherProject.persistence;

import java.sql.SQLException;
import java.util.List;
import transitWeatherProject.logic.domain.TableSchema;

public interface Catalogue {

    List<TableSchema> tables() throws SQLException;
}
