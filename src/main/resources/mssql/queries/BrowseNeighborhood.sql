SELECT TOP (:RowLimit) Name, NeighborhoodID, Polygon
FROM {schema}.Neighborhood
WHERE (:Neighborhood IS NULL OR Name = :Neighborhood)
ORDER BY Name
