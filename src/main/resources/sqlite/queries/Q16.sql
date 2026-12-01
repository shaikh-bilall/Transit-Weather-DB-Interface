SELECT
    bs.StopNumber,
    bs.StopName,
    bs.Latitude,
    bs.Longitude,
    bs.NeighborhoodName,
    COUNT(p.Deviation) AS TotalObservations,
    SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    ROUND(100.0 * SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) / NULLIF(COUNT(p.Deviation), 0), 2) AS LatePercentage,
    ROUND(AVG(ABS(p.Deviation)), 1) AS AvgAbsDeviation,
    CASE WHEN COUNT(p.Deviation) = 0 THEN 'No performance data' ELSE 'Has performance data' END AS DataStatus
FROM BusStop bs
LEFT JOIN Performance p
    ON bs.StopNumber = p.StopNumber
    AND p.Date BETWEEN :StartDate AND :EndDate
    AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
    AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
WHERE (:Neighborhood IS NULL OR bs.NeighborhoodName = :Neighborhood)
GROUP BY bs.StopNumber, bs.StopName, bs.Latitude, bs.Longitude, bs.NeighborhoodName
ORDER BY LatePercentage DESC, AvgAbsDeviation DESC, bs.StopNumber
LIMIT :RowLimit
