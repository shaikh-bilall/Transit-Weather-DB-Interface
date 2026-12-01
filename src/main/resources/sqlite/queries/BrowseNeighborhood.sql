SELECT Name, NeighborhoodID, Polygon
FROM Neighborhood
WHERE (:Neighborhood IS NULL OR Name = :Neighborhood)
ORDER BY Name
LIMIT :RowLimit
