WITH SemesterPerformance AS (
    SELECT
        p.Deviation,
        COALESCE(w.Category, 'Unclassified') AS Category,
        CASE WHEN CAST(strftime('%m', p.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', p.Date) AS INTEGER) ELSE CAST(strftime('%Y', p.Date) AS INTEGER) - 1 END AS AcademicYearStart,
        CASE WHEN CAST(strftime('%m', p.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester
    FROM Performance p
    JOIN TimeAndWeather w
        ON p.Date = w.Date
        AND p.Time = w.Time
    WHERE CAST(strftime('%m', p.Date) AS INTEGER) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND p.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
      AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
)
SELECT
    AcademicYearStart,
    Semester,
    Category,
    COUNT(*) AS TotalObservations,
    SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    ROUND(100.0 * SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*), 2) AS LatePercentage,
    ROUND(AVG(ABS(Deviation)), 1) AS AvgAbsDeviation
FROM SemesterPerformance
GROUP BY AcademicYearStart, Semester, Category
ORDER BY AcademicYearStart, Semester, Category
LIMIT :RowLimit
