WITH SemesterPerformance AS (
    SELECT
        p.Deviation,
        COALESCE(w.Category, 'Unclassified') AS Category,
        CASE WHEN MONTH(p.Date) BETWEEN 9 AND 12 THEN YEAR(p.Date) ELSE YEAR(p.Date) - 1 END AS AcademicYearStart,
        CASE WHEN MONTH(p.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester
    FROM {schema}.Performance p
    JOIN {schema}.TimeAndWeather w
        ON p.Date = w.Date
        AND p.Time = w.Time
    WHERE MONTH(p.Date) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND p.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
      AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
)
SELECT TOP (:RowLimit)
    AcademicYearStart,
    Semester,
    Category,
    COUNT(*) AS TotalObservations,
    SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    CAST(100.0 * SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*) AS DECIMAL(18, 2)) AS LatePercentage,
    CAST(AVG(CAST(ABS(Deviation) AS FLOAT)) AS DECIMAL(18, 1)) AS AvgAbsDeviation
FROM SemesterPerformance
GROUP BY AcademicYearStart, Semester, Category
ORDER BY AcademicYearStart, Semester, Category
