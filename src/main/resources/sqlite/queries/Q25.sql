-- Start = Sep or Jan, End = Dec or Apr, Middle = the months between.
WITH PhasedPerformance AS (
    SELECT
        p.RouteNumber,
        p.RouteDestination,
        p.Deviation,
        CASE WHEN CAST(strftime('%m', p.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', p.Date) AS INTEGER) ELSE CAST(strftime('%Y', p.Date) AS INTEGER) - 1 END AS AcademicYearStart,
        CASE WHEN CAST(strftime('%m', p.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester,
        CASE
            WHEN CAST(strftime('%m', p.Date) AS INTEGER) IN (9, 1) THEN 1
            WHEN CAST(strftime('%m', p.Date) AS INTEGER) IN (12, 4) THEN 3
            ELSE 2
        END AS Phase
    FROM Performance p
    WHERE CAST(strftime('%m', p.Date) AS INTEGER) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND p.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
      AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
)
SELECT
    AcademicYearStart,
    Semester,
    RouteNumber,
    RouteDestination,
    CASE Phase WHEN 1 THEN 'Start' WHEN 2 THEN 'Middle' ELSE 'End' END AS TermPhase,
    COUNT(*) AS TotalObservations,
    SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
    ROUND(100.0 * SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*), 2) AS LatePercentage,
    ROUND(AVG(ABS(Deviation)), 1) AS AvgAbsDeviation
FROM PhasedPerformance
GROUP BY AcademicYearStart, Semester, RouteNumber, RouteDestination, Phase
ORDER BY AcademicYearStart, Semester, RouteNumber, RouteDestination, Phase
LIMIT :RowLimit
