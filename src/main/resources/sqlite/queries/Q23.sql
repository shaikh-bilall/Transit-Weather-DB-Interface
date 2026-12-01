WITH SemesterPerformance AS (
    SELECT
        p.RouteNumber,
        p.RouteDestination,
        p.Deviation,
        CASE WHEN CAST(strftime('%m', p.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', p.Date) AS INTEGER) ELSE CAST(strftime('%Y', p.Date) AS INTEGER) - 1 END AS AcademicYearStart,
        CASE WHEN CAST(strftime('%m', p.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester
    FROM Performance p
    WHERE CAST(strftime('%m', p.Date) AS INTEGER) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND p.Date BETWEEN :StartDate AND :EndDate
),
RouteSummary AS (
    SELECT
        AcademicYearStart,
        Semester,
        RouteNumber,
        RouteDestination,
        COUNT(*) AS TotalObservations,
        SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) AS LateObservations,
        100.0 * SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*) AS LatePercentage,
        AVG(CASE WHEN Deviation < 0 THEN -Deviation END) AS AvgLateness
    FROM SemesterPerformance
    GROUP BY AcademicYearStart, Semester, RouteNumber, RouteDestination
),
RankedRoutes AS (
    SELECT
        *,
        ROW_NUMBER() OVER (
            PARTITION BY AcademicYearStart, Semester
            ORDER BY LatePercentage DESC, AvgLateness DESC, RouteNumber, RouteDestination
        ) AS SemesterRank
    FROM RouteSummary
)
SELECT
    AcademicYearStart,
    Semester,
    SemesterRank,
    RouteNumber,
    RouteDestination,
    TotalObservations,
    LateObservations,
    ROUND(LatePercentage, 2) AS LatePercentage,
    ROUND(AvgLateness, 1) AS AvgLateness
FROM RankedRoutes
WHERE SemesterRank <= :TopN
ORDER BY AcademicYearStart, Semester, SemesterRank
LIMIT :RowLimit
