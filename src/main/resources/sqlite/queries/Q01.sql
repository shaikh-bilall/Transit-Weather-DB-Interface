-- An observation is late when its deviation is negative.
SELECT
    p.RouteNumber,
    p.RouteDestination,
    COUNT(*) AS TotalObservations,
    SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    ROUND(100.0 * SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*), 2) AS LatePercentage,
    ROUND(AVG(ABS(p.Deviation)), 1) AS AvgAbsDeviation
FROM Performance p
WHERE p.Date BETWEEN :StartDate AND :EndDate
  AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
  AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
  AND (:StopNumber IS NULL OR p.StopNumber = :StopNumber)
GROUP BY p.RouteNumber, p.RouteDestination
ORDER BY AvgAbsDeviation DESC, LatePercentage DESC, p.RouteNumber, p.RouteDestination
LIMIT :RowLimit
