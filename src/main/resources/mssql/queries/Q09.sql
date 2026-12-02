SELECT TOP (:RowLimit)
    pu.Date,
    pu.PassUpTime,
    pu.PassUpType,
    pu.Latitude,
    pu.Longitude,
    COALESCE(pu.RouteNumber, 'Unassigned') AS RouteNumber,
    COALESCE(pu.RouteDestination, 'Unassigned') AS RouteDestination,
    COALESCE(pu.NeighborhoodName, 'Unassigned') AS NeighborhoodName,
    w.Category,
    w.Temperature,
    w.SnowOnGround,
    w.Precipitation
FROM {schema}.PassUp pu
LEFT JOIN {schema}.TimeAndWeather w
    ON pu.Date = w.Date
    AND pu.Time = w.Time
WHERE pu.Date BETWEEN :StartDate AND :EndDate
  AND (:PassUpType IS NULL OR pu.PassUpType = :PassUpType)
  AND (:RouteNumber IS NULL OR pu.RouteNumber = :RouteNumber)
  AND (:Neighborhood IS NULL OR pu.NeighborhoodName = :Neighborhood)
ORDER BY pu.Date, pu.PassUpTime, pu.PassUpID
