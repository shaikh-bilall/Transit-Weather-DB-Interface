SELECT
    n.Name AS Neighborhood,
    COUNT(p.Deviation) AS TotalObservations,
    SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    ROUND(100.0 * SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) / NULLIF(COUNT(p.Deviation), 0), 2) AS LatePercentage,
    ROUND(AVG(ABS(p.Deviation)), 1) AS AvgAbsDeviation,
    CASE WHEN COUNT(p.Deviation) = 0 THEN 'No performance data' ELSE 'Has performance data' END AS DataStatus
FROM Neighborhood n
LEFT JOIN BusStop bs
    ON n.Name = bs.NeighborhoodName
LEFT JOIN Performance p
    ON bs.StopNumber = p.StopNumber
    AND p.Date BETWEEN :StartDate AND :EndDate
    AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
    AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
WHERE (:Neighborhood IS NULL OR n.Name = :Neighborhood)
GROUP BY n.Name
ORDER BY AvgAbsDeviation DESC, LatePercentage DESC, n.Name
LIMIT :RowLimit
