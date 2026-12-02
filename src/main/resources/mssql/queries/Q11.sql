SELECT TOP (:RowLimit)
    Neighborhood,
    TotalPassUps
FROM (
    SELECT
        n.Name AS Neighborhood,
        COUNT(pu.PassUpID) AS TotalPassUps
    FROM {schema}.Neighborhood n
    LEFT JOIN {schema}.PassUp pu
        ON n.Name = pu.NeighborhoodName
        AND pu.Date BETWEEN :StartDate AND :EndDate
        AND (:PassUpType IS NULL OR pu.PassUpType = :PassUpType)
        AND (:RouteNumber IS NULL OR pu.RouteNumber = :RouteNumber)
    GROUP BY n.Name
    UNION ALL
    SELECT
        'Unassigned' AS Neighborhood,
        COUNT(*) AS TotalPassUps
    FROM {schema}.PassUp pu
    WHERE pu.NeighborhoodName IS NULL
      AND pu.Date BETWEEN :StartDate AND :EndDate
      AND (:PassUpType IS NULL OR pu.PassUpType = :PassUpType)
      AND (:RouteNumber IS NULL OR pu.RouteNumber = :RouteNumber)
) counts
ORDER BY TotalPassUps DESC, Neighborhood
