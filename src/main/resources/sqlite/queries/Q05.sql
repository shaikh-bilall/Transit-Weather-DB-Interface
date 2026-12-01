-- Fall = Sep-Dec, Winter = Jan-Apr. The denominator is the observed weather hours,
-- so hours without pass-ups still count; the route and type filters apply to pass-ups only.
WITH ObservedHours AS (
    SELECT
        CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', w.Date) AS INTEGER) ELSE CAST(strftime('%Y', w.Date) AS INTEGER) - 1 END AS AcademicYearStart,
        CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester,
        COUNT(*) AS ObservedHours
    FROM TimeAndWeather w
    WHERE CAST(strftime('%m', w.Date) AS INTEGER) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND w.Date BETWEEN :StartDate AND :EndDate
    GROUP BY CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', w.Date) AS INTEGER) ELSE CAST(strftime('%Y', w.Date) AS INTEGER) - 1 END, CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END
),
PassUpCounts AS (
    SELECT
        CASE WHEN CAST(strftime('%m', pu.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', pu.Date) AS INTEGER) ELSE CAST(strftime('%Y', pu.Date) AS INTEGER) - 1 END AS AcademicYearStart,
        CASE WHEN CAST(strftime('%m', pu.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester,
        COUNT(*) AS TotalPassUps
    FROM PassUp pu
    WHERE CAST(strftime('%m', pu.Date) AS INTEGER) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND pu.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR pu.RouteNumber = :RouteNumber)
      AND (:RouteDestination IS NULL OR pu.RouteDestination = :RouteDestination)
      AND (:PassUpType IS NULL OR pu.PassUpType = :PassUpType)
    GROUP BY CASE WHEN CAST(strftime('%m', pu.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', pu.Date) AS INTEGER) ELSE CAST(strftime('%Y', pu.Date) AS INTEGER) - 1 END, CASE WHEN CAST(strftime('%m', pu.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END
)
SELECT
    h.AcademicYearStart,
    h.Semester,
    COALESCE(pc.TotalPassUps, 0) AS TotalPassUps,
    h.ObservedHours,
    ROUND(100.0 * COALESCE(pc.TotalPassUps, 0) / h.ObservedHours, 2) AS PassUpsPer100Hours
FROM ObservedHours h
LEFT JOIN PassUpCounts pc
    ON h.AcademicYearStart = pc.AcademicYearStart
    AND h.Semester = pc.Semester
ORDER BY h.AcademicYearStart, h.Semester
LIMIT :RowLimit
