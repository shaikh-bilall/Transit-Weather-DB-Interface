SELECT TOP (:RowLimit) PassUpID, PassUpType, Date, PassUpTime, Time, Longitude, Latitude,
       RouteNumber, RouteDestination, NeighborhoodName
FROM {schema}.PassUp
WHERE Date BETWEEN :StartDate AND :EndDate
  AND (:PassUpType IS NULL OR PassUpType = :PassUpType)
  AND (:RouteNumber IS NULL OR RouteNumber = :RouteNumber)
  AND (:Neighborhood IS NULL OR NeighborhoodName = :Neighborhood)
ORDER BY PassUpID
