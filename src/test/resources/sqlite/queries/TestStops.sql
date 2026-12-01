-- :NotAParameter is ignored inside a comment
SELECT StopNumber, StopName, NeighborhoodName
FROM BusStop
WHERE (:Neighborhood IS NULL OR NeighborhoodName = :Neighborhood)
  AND Latitude >= :MinLatitude
  AND StopName <> 'Closed: :Neighborhood'
ORDER BY StopNumber
LIMIT :RowLimit
