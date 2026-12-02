-- Start = Sep or Jan, End = Dec or Apr, Middle = the months between.
WITH PhasedPerformance AS (
    SELECT
        p.RouteNumber,
        p.RouteDestination,
        p.Deviation,
        CASE WHEN MONTH(p.Date) BETWEEN 9 AND 12 THEN YEAR(p.Date) ELSE YEAR(p.Date) - 1 END AS AcademicYearStart,
        CASE WHEN MONTH(p.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester,
        CASE
            WHEN MONTH(p.Date) IN (9, 1) THEN 1
            WHEN MONTH(p.Date) IN (12, 4) THEN 3
            ELSE 2
        END AS Phase
    FROM {schema}.Performance p
    WHERE MONTH(p.Date) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND p.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
      AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
)
SELECT TOP (:RowLimit)
    AcademicYearStart,
    Semester,
    RouteNumber,
    RouteDestination,
    CASE Phase WHEN 1 THEN 'Start' WHEN 2 THEN 'Middle' ELSE 'End' END AS TermPhase,
    COUNT(*) AS TotalObservations,
    SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    CAST(100.0 * SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*) AS DECIMAL(18, 2)) AS LatePercentage,
    CAST(AVG(CAST(ABS(Deviation) AS FLOAT)) AS DECIMAL(18, 1)) AS AvgAbsDeviation
FROM PhasedPerformance
GROUP BY AcademicYearStart, Semester, RouteNumber, RouteDestination, Phase
ORDER BY AcademicYearStart, Semester, RouteNumber, RouteDestination, Phase
