SELECT RouteNumber, RouteDestination
FROM BusRoute
WHERE (:RouteNumber IS NULL OR RouteNumber = :RouteNumber)
ORDER BY RouteNumber, RouteDestination
LIMIT :RowLimit
