WITH SemesterPerformance AS (
    SELECT
        p.RouteNumber,
        p.RouteDestination,
        p.Deviation,
        CASE WHEN MONTH(p.Date) BETWEEN 9 AND 12 THEN YEAR(p.Date) ELSE YEAR(p.Date) - 1 END AS AcademicYearStart,
        CASE WHEN MONTH(p.Date) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester
    FROM {schema}.Performance p
    WHERE MONTH(p.Date) IN (1, 2, 3, 4, 9, 10, 11, 12)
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
        AVG(CAST(CASE WHEN Deviation < 0 THEN -Deviation END AS FLOAT)) AS AvgLateness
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
SELECT TOP (:RowLimit)
    AcademicYearStart,
    Semester,
    SemesterRank,
    RouteNumber,
    RouteDestination,
    TotalObservations,
    LateObservations,
    CAST(LatePercentage AS DECIMAL(18, 2)) AS LatePercentage,
    CAST(AvgLateness AS DECIMAL(18, 1)) AS AvgLateness
FROM RankedRoutes
WHERE SemesterRank <= :TopN
ORDER BY AcademicYearStart, Semester, SemesterRank
