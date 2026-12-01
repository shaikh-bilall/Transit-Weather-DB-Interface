package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;
import java.util.List;

public record ForeignKey(String parent, List<String> columns, List<String> parentColumns) {

    public ForeignKey {
        Preconditions.checkNotNull(parent, "ForeignKey: parent must not be null");
        Preconditions.checkNotNull(columns, "ForeignKey: columns must not be null");
        Preconditions.checkNotNull(parentColumns, "ForeignKey: parentColumns must not be null");
    }

    public List<String> referencedColumns(TableSchema parentTable) {
        Preconditions.checkNotNull(parentTable, "ForeignKey.referencedColumns: parentTable must not be null");
        return parentColumns.isEmpty() ? parentTable.primaryKey : parentColumns;
    }
}
