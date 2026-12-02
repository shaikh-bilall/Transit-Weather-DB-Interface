SELECT TOP (:RowLimit)
    w.Date,
    w.Time,
    w.Category,
    w.Temperature,
    w.SnowOnGround,
    w.WindChill,
    w.Precipitation,
    p.RouteNumber,
    p.RouteDestination,
    p.StopNumber,
    bs.NeighborhoodName,
    p.ScheduledTime,
    p.Deviation
FROM {schema}.TimeAndWeather w
LEFT JOIN {schema}.Performance p
    ON w.Date = p.Date
    AND w.Time = p.Time
LEFT JOIN {schema}.BusStop bs
    ON p.StopNumber = bs.StopNumber
WHERE w.Date BETWEEN :StartDate AND :EndDate
  AND (:Category IS NULL OR w.Category = :Category)
  AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
  AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
  AND (:StopNumber IS NULL OR p.StopNumber = :StopNumber)
ORDER BY w.Date, w.Time, p.RouteNumber, p.RouteDestination, p.StopNumber, p.ScheduledTime
