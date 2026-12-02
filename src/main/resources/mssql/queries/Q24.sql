-- A day is wet or snowy if any of its hours had precipitation.
WITH DailyWeather AS (
    SELECT
        w.Date,
        CASE WHEN MAX(w.Precipitation) > 0 THEN 'Wet/Snowy' ELSE 'Dry' END AS PrecipitationCondition
    FROM {schema}.TimeAndWeather w
    WHERE w.Precipitation IS NOT NULL
      AND w.Date BETWEEN :StartDate AND :EndDate
    GROUP BY w.Date
),
RoutePerformance AS (
    SELECT
        p.RouteNumber,
        p.RouteDestination,
        d.PrecipitationCondition,
        COUNT(*) AS TotalObservations,
        100.0 * SUM(CASE WHEN p.Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*) AS LatePercentage
    FROM {schema}.Performance p
    JOIN DailyWeather d
        ON p.Date = d.Date
    WHERE (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
    GROUP BY p.RouteNumber, p.RouteDestination, d.PrecipitationCondition
)
SELECT TOP (:RowLimit)
    RANK() OVER (ORDER BY wet.LatePercentage - dry.LatePercentage DESC) AS RouteRank,
    dry.RouteNumber,
    dry.RouteDestination,
    dry.TotalObservations AS DryObservations,
    wet.TotalObservations AS WetObservations,
    CAST(dry.LatePercentage AS DECIMAL(18, 2)) AS DryLatePercentage,
    CAST(wet.LatePercentage AS DECIMAL(18, 2)) AS WetLatePercentage,
    CAST(wet.LatePercentage - dry.LatePercentage AS DECIMAL(18, 2)) AS LatePercentageDifference
FROM RoutePerformance dry
JOIN RoutePerformance wet
    ON dry.RouteNumber = wet.RouteNumber
    AND dry.RouteDestination = wet.RouteDestination
WHERE dry.PrecipitationCondition = 'Dry'
  AND wet.PrecipitationCondition = 'Wet/Snowy'
ORDER BY RouteRank, dry.RouteNumber, dry.RouteDestination
