SELECT TOP (:RowLimit) RouteNumber, RouteDestination
FROM {schema}.BusRoute
WHERE (:RouteNumber IS NULL OR RouteNumber = :RouteNumber)
ORDER BY RouteNumber, RouteDestination
