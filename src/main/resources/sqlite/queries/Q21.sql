WITH SnowPerformance AS (
    SELECT
        p.Deviation,
        CASE
            WHEN w.SnowOnGround = 0 THEN 1
            WHEN w.SnowOnGround <= 5 THEN 2
            WHEN w.SnowOnGround <= 10 THEN 3
            WHEN w.SnowOnGround <= 20 THEN 4
            ELSE 5
        END AS SnowLevel
    FROM Performance p
    JOIN TimeAndWeather w
        ON p.Date = w.Date
        AND p.Time = w.Time
    WHERE w.SnowOnGround IS NOT NULL
      AND p.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
      AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
      AND (:Category IS NULL OR w.Category = :Category)
)
SELECT
    CASE SnowLevel
        WHEN 1 THEN '0cm' WHEN 2 THEN '1-5cm' WHEN 3 THEN '6-10cm' WHEN 4 THEN '11-20cm' ELSE '>20cm'
    END AS SnowCategory,
    COUNT(*) AS TotalObservations,
    SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    ROUND(100.0 * SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*), 2) AS LatePercentage,
    ROUND(AVG(CASE WHEN Deviation < 0 THEN -Deviation END), 1) AS AvgLateness
FROM SnowPerformance
GROUP BY SnowLevel
ORDER BY SnowLevel
LIMIT :RowLimit
