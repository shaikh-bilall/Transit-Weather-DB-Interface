-- Fall = Sep-Dec, Winter = Jan-Apr; lateness is shown as a positive number of seconds.
WITH SemesterPerformance AS (
    SELECT
        p.Deviation,
        CASE WHEN MONTH(p.Date) BETWEEN 9 AND 12 THEN YEAR(p.Date) ELSE YEAR(p.Date) - 1 END AS AcademicYearStart,
        CASE WHEN MONTH(p.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester
    FROM {schema}.Performance p
    WHERE MONTH(p.Date) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND p.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
      AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
)
SELECT TOP (:RowLimit)
    AcademicYearStart,
    Semester,
    COUNT(*) AS TotalObservations,
    SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    CAST(100.0 * SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*) AS DECIMAL(18, 2)) AS LatePercentage,
    CAST(AVG(CAST(ABS(Deviation) AS FLOAT)) AS DECIMAL(18, 1)) AS AvgAbsDeviation,
    CAST(AVG(CAST(CASE WHEN Deviation < 0 THEN -Deviation END AS FLOAT)) AS DECIMAL(18, 1)) AS AvgLateness
FROM SemesterPerformance
GROUP BY AcademicYearStart, Semester
ORDER BY AcademicYearStart, Semester
