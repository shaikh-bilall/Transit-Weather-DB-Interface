-- Routes observed in only one semester are flagged, not treated as zero in the other.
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
      AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
),
RouteTerms AS (
    SELECT
        AcademicYearStart,
        RouteNumber,
        RouteDestination,
        SUM(CASE WHEN Semester = 'Fall' THEN 1 ELSE 0 END) AS FallObservations,
        SUM(CASE WHEN Semester = 'Fall' AND Deviation < 0 THEN 1 ELSE 0 END) AS FallLateObservations,
        SUM(CASE WHEN Semester = 'Winter' THEN 1 ELSE 0 END) AS WinterObservations,
        SUM(CASE WHEN Semester = 'Winter' AND Deviation < 0 THEN 1 ELSE 0 END) AS WinterLateObservations
    FROM SemesterPerformance
    GROUP BY AcademicYearStart, RouteNumber, RouteDestination
)
SELECT
    AcademicYearStart,
    RouteNumber,
    RouteDestination,
    FallObservations,
    WinterObservations,
    ROUND(100.0 * FallLateObservations / NULLIF(FallObservations, 0), 2) AS FallLatePercentage,
    ROUND(100.0 * WinterLateObservations / NULLIF(WinterObservations, 0), 2) AS WinterLatePercentage,
    ROUND(100.0 * WinterLateObservations / NULLIF(WinterObservations, 0)
        - 100.0 * FallLateObservations / NULLIF(FallObservations, 0), 2) AS LatePercentageChange,
    CASE WHEN FallObservations = 0 OR WinterObservations = 0
         THEN 'Not directly comparable' ELSE 'Comparable' END AS ComparisonStatus
FROM RouteTerms
ORDER BY LatePercentageChange DESC, AcademicYearStart, RouteNumber, RouteDestination
LIMIT :RowLimit
