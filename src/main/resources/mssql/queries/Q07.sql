SELECT TOP (:RowLimit)
    sa.RouteNumber,
    sa.RouteDestination,
    sa.StopNumber,
    bs.StopName,
    bs.Latitude,
    bs.Longitude,
    bs.NeighborhoodName
FROM {schema}.StoppedAt sa
JOIN {schema}.BusStop bs
    ON sa.StopNumber = bs.StopNumber
WHERE (:RouteNumber IS NULL OR sa.RouteNumber = :RouteNumber)
  AND (:RouteDestination IS NULL OR sa.RouteDestination = :RouteDestination)
  AND (:StopNumber IS NULL OR sa.StopNumber = :StopNumber)
  AND (:Neighborhood IS NULL OR bs.NeighborhoodName = :Neighborhood)
ORDER BY sa.RouteNumber, sa.RouteDestination, sa.StopNumber
