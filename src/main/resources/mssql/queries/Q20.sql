-- Routes need observations in both conditions to be compared.
WITH RouteSnowCounts AS (
    SELECT
        p.RouteNumber,
        p.RouteDestination,
        SUM(CASE WHEN w.SnowOnGround = 0 THEN 1 ELSE 0 END) AS NoSnowObservations,
        SUM(CASE WHEN w.SnowOnGround = 0 AND p.Deviation < 0 THEN 1 ELSE 0 END) AS NoSnowLateObservations,
        SUM(CASE WHEN w.SnowOnGround > 0 THEN 1 ELSE 0 END) AS SnowObservations,
        SUM(CASE WHEN w.SnowOnGround > 0 AND p.Deviation < 0 THEN 1 ELSE 0 END) AS SnowLateObservations
    FROM {schema}.Performance p
    JOIN {schema}.TimeAndWeather w
        ON p.Date = w.Date
        AND p.Time = w.Time
    WHERE w.SnowOnGround IS NOT NULL
      AND p.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
      AND (:Category IS NULL OR w.Category = :Category)
    GROUP BY p.RouteNumber, p.RouteDestination
)
SELECT TOP (:RowLimit)
    RouteNumber,
    RouteDestination,
    NoSnowObservations,
    SnowObservations,
    CAST(100.0 * NoSnowLateObservations / NoSnowObservations AS DECIMAL(18, 2)) AS NoSnowLatePercentage,
    CAST(100.0 * SnowLateObservations / SnowObservations AS DECIMAL(18, 2)) AS SnowLatePercentage,
    CAST(100.0 * SnowLateObservations / SnowObservations
        - 100.0 * NoSnowLateObservations / NoSnowObservations AS DECIMAL(18, 2)) AS LatePercentageDifference
FROM RouteSnowCounts
WHERE NoSnowObservations > 0
  AND SnowObservations > 0
ORDER BY LatePercentageDifference DESC, RouteNumber, RouteDestination
