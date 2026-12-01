SELECT
    COALESCE(w.Category, 'Unclassified') AS Category,
    c.StartTime,
    c.EndTime,
    COUNT(*) AS TotalObservations,
    SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    ROUND(100.0 * SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*), 2) AS LatePercentage,
    ROUND(AVG(ABS(p.Deviation)), 1) AS AvgAbsDeviation
FROM Performance p
JOIN TimeAndWeather w
    ON p.Date = w.Date
    AND p.Time = w.Time
LEFT JOIN CategoryLookUp c
    ON w.Category = c.Category
WHERE p.Date BETWEEN :StartDate AND :EndDate
  AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
  AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
GROUP BY w.Category, c.StartTime, c.EndTime
ORDER BY Category
LIMIT :RowLimit
