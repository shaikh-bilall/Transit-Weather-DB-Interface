SELECT TOP (:RowLimit) Category, StartTime, EndTime
FROM {schema}.CategoryLookUp
ORDER BY Category
