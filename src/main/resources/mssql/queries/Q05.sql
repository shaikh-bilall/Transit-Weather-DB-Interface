-- Fall = Sep-Dec, Winter = Jan-Apr. The denominator is the observed weather hours,
-- so hours without pass-ups still count; the route and type filters apply to pass-ups only.
WITH ObservedHours AS (
    SELECT
        CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN YEAR(w.Date) ELSE YEAR(w.Date) - 1 END AS AcademicYearStart,
        CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester,
        COUNT(*) AS ObservedHours
    FROM {schema}.TimeAndWeather w
    WHERE MONTH(w.Date) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND w.Date BETWEEN :StartDate AND :EndDate
    GROUP BY CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN YEAR(w.Date) ELSE YEAR(w.Date) - 1 END, CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END
),
PassUpCounts AS (
    SELECT
        CASE WHEN MONTH(pu.Date) BETWEEN 9 AND 12 THEN YEAR(pu.Date) ELSE YEAR(pu.Date) - 1 END AS AcademicYearStart,
        CASE WHEN MONTH(pu.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester,
        COUNT(*) AS TotalPassUps
    FROM {schema}.PassUp pu
    WHERE MONTH(pu.Date) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND pu.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR pu.RouteNumber = :RouteNumber)
      AND (:RouteDestination IS NULL OR pu.RouteDestination = :RouteDestination)
      AND (:PassUpType IS NULL OR pu.PassUpType = :PassUpType)
    GROUP BY CASE WHEN MONTH(pu.Date) BETWEEN 9 AND 12 THEN YEAR(pu.Date) ELSE YEAR(pu.Date) - 1 END, CASE WHEN MONTH(pu.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END
)
SELECT TOP (:RowLimit)
    h.AcademicYearStart,
    h.Semester,
    COALESCE(pc.TotalPassUps, 0) AS TotalPassUps,
    h.ObservedHours,
    CAST(100.0 * COALESCE(pc.TotalPassUps, 0) / h.ObservedHours AS DECIMAL(18, 2)) AS PassUpsPer100Hours
FROM ObservedHours h
LEFT JOIN PassUpCounts pc
    ON h.AcademicYearStart = pc.AcademicYearStart
    AND h.Semester = pc.Semester
ORDER BY h.AcademicYearStart, h.Semester
