SELECT StopNumber, StopName, Latitude, Longitude, NeighborhoodName
FROM BusStop
WHERE (:Neighborhood IS NULL OR NeighborhoodName = :Neighborhood)
  AND (:StopNumber IS NULL OR StopNumber = :StopNumber)
ORDER BY StopNumber
LIMIT :RowLimit
