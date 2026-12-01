SELECT
    CASE WHEN w.Precipitation > 0 THEN 'Wet/Snowy' ELSE 'Dry' END AS PrecipitationCondition,
    COUNT(*) AS TotalObservations,
    SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    ROUND(100.0 * SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*), 2) AS LatePercentage,
    ROUND(AVG(ABS(p.Deviation)), 1) AS AvgAbsDeviation
FROM Performance p
JOIN TimeAndWeather w
    ON p.Date = w.Date
    AND p.Time = w.Time
WHERE w.Precipitation IS NOT NULL
  AND p.Date BETWEEN :StartDate AND :EndDate
  AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
  AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
  AND (:Category IS NULL OR w.Category = :Category)
GROUP BY CASE WHEN w.Precipitation > 0 THEN 'Wet/Snowy' ELSE 'Dry' END
ORDER BY PrecipitationCondition
LIMIT :RowLimit
