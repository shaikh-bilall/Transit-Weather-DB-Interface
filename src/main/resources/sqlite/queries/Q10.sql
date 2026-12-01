-- Hours missing a reading are left out rather than put in a band.
WITH Banded AS (
    SELECT
        p.Deviation,
        CASE WHEN w.SnowOnGround >= :SnowCutoff THEN 'High snow' ELSE 'Low snow' END AS SnowBand,
        CASE WHEN w.Precipitation >= :PrecipCutoff THEN 'High precipitation' ELSE 'Low precipitation' END AS PrecipBand
    FROM Performance p
    JOIN TimeAndWeather w
        ON p.Date = w.Date
        AND p.Time = w.Time
    WHERE w.SnowOnGround IS NOT NULL
      AND w.Precipitation IS NOT NULL
      AND p.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
      AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
      AND (:Category IS NULL OR w.Category = :Category)
)
SELECT
    SnowBand,
    PrecipBand,
    COUNT(*) AS TotalObservations,
    SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    ROUND(100.0 * SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*), 2) AS LatePercentage,
    ROUND(AVG(ABS(Deviation)), 1) AS AvgAbsDeviation
FROM Banded
GROUP BY SnowBand, PrecipBand
ORDER BY AvgAbsDeviation DESC, SnowBand, PrecipBand
LIMIT :RowLimit
