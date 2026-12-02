SELECT TOP (:RowLimit) StopNumber, StopName, Latitude, Longitude, NeighborhoodName
FROM {schema}.BusStop
WHERE (:Neighborhood IS NULL OR NeighborhoodName = :Neighborhood)
  AND (:StopNumber IS NULL OR StopNumber = :StopNumber)
ORDER BY StopNumber
