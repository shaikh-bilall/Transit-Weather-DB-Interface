-- The denominator is the observed weather hours in each group.
WITH ObservedHours AS (
    SELECT
        CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN YEAR(w.Date) ELSE YEAR(w.Date) - 1 END AS AcademicYearStart,
        CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester,
        COALESCE(w.Category, 'Unclassified') AS Category,
        COUNT(*) AS ObservedHours
    FROM {schema}.TimeAndWeather w
    WHERE MONTH(w.Date) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND w.Date BETWEEN :StartDate AND :EndDate
    GROUP BY CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN YEAR(w.Date) ELSE YEAR(w.Date) - 1 END, CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END, COALESCE(w.Category, 'Unclassified')
),
PassUpCounts AS (
    SELECT
        CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN YEAR(w.Date) ELSE YEAR(w.Date) - 1 END AS AcademicYearStart,
        CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester,
        COALESCE(w.Category, 'Unclassified') AS Category,
        COUNT(*) AS TotalPassUps
    FROM {schema}.PassUp pu
    JOIN {schema}.TimeAndWeather w
        ON pu.Date = w.Date
        AND pu.Time = w.Time
    WHERE MONTH(w.Date) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND pu.Date BETWEEN :StartDate AND :EndDate
      AND (:PassUpType IS NULL OR pu.PassUpType = :PassUpType)
      AND (:RouteNumber IS NULL OR pu.RouteNumber = :RouteNumber)
    GROUP BY CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN YEAR(w.Date) ELSE YEAR(w.Date) - 1 END, CASE WHEN MONTH(w.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END, COALESCE(w.Category, 'Unclassified')
)
SELECT TOP (:RowLimit)
    h.AcademicYearStart,
    h.Semester,
    h.Category,
    c.StartTime,
    c.EndTime,
    COALESCE(pc.TotalPassUps, 0) AS TotalPassUps,
    h.ObservedHours,
    CAST(100.0 * COALESCE(pc.TotalPassUps, 0) / h.ObservedHours AS DECIMAL(18, 2)) AS PassUpsPer100Hours
FROM ObservedHours h
LEFT JOIN PassUpCounts pc
    ON h.AcademicYearStart = pc.AcademicYearStart
    AND h.Semester = pc.Semester
    AND h.Category = pc.Category
LEFT JOIN {schema}.CategoryLookUp c
    ON h.Category = c.Category
ORDER BY h.AcademicYearStart, h.Semester, h.Category
