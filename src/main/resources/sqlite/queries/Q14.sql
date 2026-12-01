-- Every year and band combination is listed, so combinations seen in only one
-- semester are marked rather than dropped.
WITH Banded AS (
    SELECT
        p.Deviation,
        CASE WHEN CAST(strftime('%m', p.Date) AS INTEGER) BETWEEN 9 AND 12 THEN CAST(strftime('%Y', p.Date) AS INTEGER) ELSE CAST(strftime('%Y', p.Date) AS INTEGER) - 1 END AS AcademicYearStart,
        CASE WHEN CAST(strftime('%m', p.Date) AS INTEGER) BETWEEN 9 AND 12 THEN 'Fall' ELSE 'Winter' END AS Semester,
        CASE WHEN w.SnowOnGround >= :SnowCutoff THEN 'High snow' ELSE 'Low snow' END AS SnowBand,
        CASE WHEN w.Precipitation >= :PrecipCutoff THEN 'High precipitation' ELSE 'Low precipitation' END AS PrecipBand
    FROM Performance p
    JOIN TimeAndWeather w
        ON p.Date = w.Date
        AND p.Time = w.Time
    WHERE CAST(strftime('%m', p.Date) AS INTEGER) IN (1, 2, 3, 4, 9, 10, 11, 12)
      AND w.SnowOnGround IS NOT NULL
      AND w.Precipitation IS NOT NULL
      AND p.Date BETWEEN :StartDate AND :EndDate
      AND (:RouteNumber IS NULL OR p.RouteNumber = :RouteNumber)
      AND (:RouteDestination IS NULL OR p.RouteDestination = :RouteDestination)
),
BandCombos AS (
    SELECT y.AcademicYearStart, s.SnowBand, pc.PrecipBand
    FROM (SELECT DISTINCT AcademicYearStart FROM Banded) y
    CROSS JOIN (SELECT 'Low snow' AS SnowBand UNION ALL SELECT 'High snow') s
    CROSS JOIN (SELECT 'Low precipitation' AS PrecipBand UNION ALL SELECT 'High precipitation') pc
),
SemesterStats AS (
    SELECT
        AcademicYearStart,
        Semester,
        SnowBand,
        PrecipBand,
        COUNT(*) AS TotalObservations,
        ROUND(100.0 * SUM(CASE WHEN Deviation < 0 THEN 1 ELSE 0 END) / COUNT(*), 2) AS LatePercentage,
        ROUND(AVG(ABS(Deviation)), 1) AS AvgAbsDeviation
    FROM Banded
    GROUP BY AcademicYearStart, Semester, SnowBand, PrecipBand
)
SELECT
    bc.AcademicYearStart,
    bc.SnowBand,
    bc.PrecipBand,
    COALESCE(f.TotalObservations, 0) AS FallObservations,
    f.LatePercentage AS FallLatePercentage,
    f.AvgAbsDeviation AS FallAvgAbsDeviation,
    COALESCE(wi.TotalObservations, 0) AS WinterObservations,
    wi.LatePercentage AS WinterLatePercentage,
    wi.AvgAbsDeviation AS WinterAvgAbsDeviation,
    CASE WHEN f.TotalObservations IS NULL OR wi.TotalObservations IS NULL
         THEN 'Unavailable for comparison' ELSE 'Comparable' END AS ComparisonStatus
FROM BandCombos bc
LEFT JOIN SemesterStats f
    ON bc.AcademicYearStart = f.AcademicYearStart AND f.Semester = 'Fall'
    AND bc.SnowBand = f.SnowBand AND bc.PrecipBand = f.PrecipBand
LEFT JOIN SemesterStats wi
    ON bc.AcademicYearStart = wi.AcademicYearStart AND wi.Semester = 'Winter'
    AND bc.SnowBand = wi.SnowBand AND bc.PrecipBand = wi.PrecipBand
ORDER BY bc.AcademicYearStart, bc.SnowBand, bc.PrecipBand
LIMIT :RowLimit
