-- Shown in time order: the date range picks the rows, and sorting by route first
-- would mean sorting the whole table before the first row is shown.
SELECT TOP (:RowLimit) RouteNumber, RouteDestination, StopNumber, Date, Time, ScheduledTime, Deviation
FROM {schema}.Performance
WHERE Date BETWEEN :StartDate AND :EndDate
  AND (:RouteNumber IS NULL OR RouteNumber = :RouteNumber)
  AND (:RouteDestination IS NULL OR RouteDestination = :RouteDestination)
  AND (:StopNumber IS NULL OR StopNumber = :StopNumber)
ORDER BY Date, Time, RouteNumber, RouteDestination, StopNumber, ScheduledTime, Deviation
