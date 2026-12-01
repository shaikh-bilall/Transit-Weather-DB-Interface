WITH PerformanceWeather AS (
    SELECT
        p.Deviation,
        CASE WHEN w.Precipitation > 0 THEN 'Wet/Snowy' ELSE 'Dry' END AS PrecipitationCondition,
        CASE WHEN CAST(strftime('%m', p.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', p.Date) AS INTEGER) ELSE CAST(strftime('%Y', p.Date) AS INTEGER) - 1 END AS AcademicYearStart
    FROM Performance p
    JOIN TimeAndWeather w
        ON p.Date = w.Date
        AND p.Time = w.Time
    WHERE CAST(strftime('%m', p.Date) AS INTEGER) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND w.Precipitation IS NOT NULL
      AND p.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
      AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
      AND (:Category IS NULL OR w.Category = :Category)
)
SELECT
    AcademicYearStart,
    SUM(CASE WHEN PrecipitationCondition = 'Dry' THEN 1 ELSE 0 END) AS DryObservations,
    ROUND(100.0 * SUM(CASE WHEN PrecipitationCondition = 'Dry' AND Deviation < 0 THEN 1 ELSE 0 END) / NULLIF(SUM(CASE WHEN PrecipitationCondition = 'Dry' THEN 1 ELSE 0 END), 0), 2) AS DryLatePercentage,
    SUM(CASE WHEN PrecipitationCondition = 'Wet/Snowy' THEN 1 ELSE 0 END) AS WetObservations,
    ROUND(100.0 * SUM(CASE WHEN PrecipitationCondition = 'Wet/Snowy' AND Deviation < 0 THEN 1 ELSE 0 END) / NULLIF(SUM(CASE WHEN PrecipitationCondition = 'Wet/Snowy' THEN 1 ELSE 0 END), 0), 2) AS WetLatePercentage,
    ROUND(100.0 * SUM(CASE WHEN PrecipitationCondition = 'Wet/Snowy' AND Deviation < 0 THEN 1 ELSE 0 END) / NULLIF(SUM(CASE WHEN PrecipitationCondition = 'Wet/Snowy' THEN 1 ELSE 0 END), 0)
        - 100.0 * SUM(CASE WHEN PrecipitationCondition = 'Dry' AND Deviation < 0 THEN 1 ELSE 0 END) / NULLIF(SUM(CASE WHEN PrecipitationCondition = 'Dry' THEN 1 ELSE 0 END), 0), 2) AS LatePercentageDifference
FROM PerformanceWeather
GROUP BY AcademicYearStart
ORDER BY AcademicYearStart
LIMIT :RowLimit
