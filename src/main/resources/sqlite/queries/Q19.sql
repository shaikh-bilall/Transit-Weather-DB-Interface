-- The denominator is the observed weather hours in each group.
WITH ObservedHours AS (
    SELECT
        CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', w.Date) AS INTEGER) ELSE CAST(strftime('%Y', w.Date) AS INTEGER) - 1 END AS AcademicYearStart,
        CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester,
        COALESCE(w.Category, 'Unclassified') AS Category,
        COUNT(*) AS ObservedHours
    FROM TimeAndWeather w
    WHERE CAST(strftime('%m', w.Date) AS INTEGER) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND w.Date BETWEEN :StartDate AND :EndDate
    GROUP BY CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', w.Date) AS INTEGER) ELSE CAST(strftime('%Y', w.Date) AS INTEGER) - 1 END, CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END, COALESCE(w.Category, 'Unclassified')
),
PassUpCounts AS (
    SELECT
        CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', w.Date) AS INTEGER) ELSE CAST(strftime('%Y', w.Date) AS INTEGER) - 1 END AS AcademicYearStart,
        CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester,
        COALESCE(w.Category, 'Unclassified') AS Category,
        COUNT(*) AS TotalPassUps
    FROM PassUp pu
    JOIN TimeAndWeather w
        ON pu.Date = w.Date
        AND pu.Time = w.Time
    WHERE CAST(strftime('%m', w.Date) AS INTEGER) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND pu.Date BETWEEN :StartDate AND :EndDate
      AND (:PassUpType IS NULL OR pu.PassUpType = :PassUpType)
      AND (:RouteNumber IS NULL OR pu.RouteNumber = :RouteNumber)
    GROUP BY CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', w.Date) AS INTEGER) ELSE CAST(strftime('%Y', w.Date) AS INTEGER) - 1 END, CASE WHEN CAST(strftime('%m', w.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END, COALESCE(w.Category, 'Unclassified')
)
SELECT
    h.AcademicYearStart,
    h.Semester,
    h.Category,
    c.StartTime,
    c.EndTime,
    COALESCE(pc.TotalPassUps, 0) AS TotalPassUps,
    h.ObservedHours,
    ROUND(100.0 * COALESCE(pc.TotalPassUps, 0) / h.ObservedHours, 2) AS PassUpsPer100Hours
FROM ObservedHours h
LEFT JOIN PassUpCounts pc
    ON h.AcademicYearStart = pc.AcademicYearStart
    AND h.Semester = pc.Semester
    AND h.Category = pc.Category
LEFT JOIN CategoryLookUp c
    ON h.Category = c.Category
ORDER BY h.AcademicYearStart, h.Semester, h.Category
LIMIT :RowLimit
