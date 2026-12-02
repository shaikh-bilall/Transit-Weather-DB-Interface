-- The denominator is how often each hour appears in the weather data, so hours
-- without pass-ups still count; the type, route and neighbourhood filters apply to pass-ups only.
WITH ObservedHours AS (
    SELECT
        w.Time AS HourBlock,
        COUNT(*) AS ObservedHours
    FROM {schema}.TimeAndWeather w
    WHERE w.Date BETWEEN :StartDate AND :EndDate
    GROUP BY w.Time
),
PassUpCounts AS (
    SELECT
        pu.Time AS HourBlock,
        COUNT(*) AS TotalPassUps
    FROM {schema}.PassUp pu
    WHERE pu.Date BETWEEN :StartDate AND :EndDate
      AND (:PassUpType IS NULL OR pu.PassUpType = :PassUpType)
      AND (:RouteNumber IS NULL OR pu.RouteNumber = :RouteNumber)
      AND (:Neighborhood IS NULL OR pu.NeighborhoodName = :Neighborhood)
    GROUP BY pu.Time
)
SELECT TOP (:RowLimit)
    h.HourBlock,
    COALESCE(pc.TotalPassUps, 0) AS TotalPassUps,
    h.ObservedHours,
    CAST(100.0 * COALESCE(pc.TotalPassUps, 0) / h.ObservedHours AS DECIMAL(18, 2)) AS PassUpsPer100Hours
FROM ObservedHours h
LEFT JOIN PassUpCounts pc
    ON h.HourBlock = pc.HourBlock
ORDER BY PassUpsPer100Hours DESC, h.HourBlock
