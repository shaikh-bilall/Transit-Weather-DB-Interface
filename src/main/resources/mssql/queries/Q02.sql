SELECT TOP (:RowLimit)
    CASE WHEN w.Precipitation > 0 THEN 'Wet/Snowy' ELSE 'Dry' END AS PrecipitationCondition,
    COUNT(*) AS TotalObservations,
    SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    CAST(100.0 * SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*) AS DECIMAL(18, 2)) AS LatePercentage,
    CAST(AVG(CAST(ABS(p.Deviation) AS FLOAT)) AS DECIMAL(18, 1)) AS AvgAbsDeviation
FROM {schema}.Performance p
JOIN {schema}.TimeAndWeather w
    ON p.Date = w.Date
    AND p.Time = w.Time
WHERE w.Precipitation IS NOT NULL
  AND p.Date BETWEEN :StartDate AND :EndDate
  AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
  AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
  AND (:Category IS NULL OR w.Category = :Category)
GROUP BY CASE WHEN w.Precipitation > 0 THEN 'Wet/Snowy' ELSE 'Dry' END
ORDER BY PrecipitationCondition
