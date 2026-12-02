-- Routes observed in only one semester are flagged, not treated as zero in the other.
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
SELECT TOP (:RowLimit)
    AcademicYearStart,
    RouteNumber,
    RouteDestination,
    FallObservations,
    WinterObservations,
    CAST(100.0 * FallLateObservations / NULLIF(FallObservations, 0) AS DECIMAL(18, 2)) AS FallLatePercentage,
    CAST(100.0 * WinterLateObservations / NULLIF(WinterObservations, 0) AS DECIMAL(18, 2)) AS WinterLatePercentage,
    CAST(100.0 * WinterLateObservations / NULLIF(WinterObservations, 0)
        - 100.0 * FallLateObservations / NULLIF(FallObservations, 0) AS DECIMAL(18, 2)) AS LatePercentageChange,
    CASE WHEN FallObservations = 0 OR WinterObservations = 0
         THEN 'Not directly comparable' ELSE 'Comparable' END AS ComparisonStatus
FROM RouteTerms
ORDER BY LatePercentageChange DESC, AcademicYearStart, RouteNumber, RouteDestination
