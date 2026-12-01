package transitWeatherProject.schema;

import java.util.List;

public record ForeignKey(String parent, List<String> columns, List<String> parentColumns) {

    public List<String> referencedColumns(TableSchema parentTable) {
        return parentColumns.isEmpty() ? parentTable.primaryKey : parentColumns;
    }
}
