SELECT TOP (:RowLimit) RouteNumber, RouteDestination, StopNumber
FROM {schema}.StoppedAt
WHERE (:RouteNumber IS NULL OR RouteNumber = :RouteNumber)
  AND (:RouteDestination IS NULL OR RouteDestination = :RouteDestination)
  AND (:StopNumber IS NULL OR StopNumber = :StopNumber)
ORDER BY RouteNumber, RouteDestination, StopNumber
