SELECT TOP (:RowLimit)
    COALESCE(pu.RouteNumber, 'Unassigned') AS RouteNumber,
    COALESCE(pu.RouteDestination, 'Unassigned') AS RouteDestination,
    COUNT(*) AS TotalPassUps
FROM {schema}.PassUp pu
WHERE pu.Date BETWEEN :StartDate AND :EndDate
  AND (:PassUpType IS NULL OR pu.PassUpType = :PassUpType)
  AND (:Neighborhood IS NULL OR pu.NeighborhoodName = :Neighborhood)
GROUP BY pu.RouteNumber, pu.RouteDestination
ORDER BY TotalPassUps DESC, RouteNumber, RouteDestination
