-- Secondary indexes, created by the loader after a bulk load (building them
-- once at the end is much faster than maintaining them during inserts).
-- They support the Stage 5 joins that don't start with a table's PK prefix.

-- Performance -> TimeAndWeather (most weather queries; Query 8 LEFT JOIN)
CREATE INDEX IF NOT EXISTS idx_performance_date_time ON Performance (Date, Time);
-- Performance -> BusStop (Queries 4, 16)
CREATE INDEX IF NOT EXISTS idx_performance_stop ON Performance (StopNumber);
-- BusStop -> Neighborhood (Query 4)
CREATE INDEX IF NOT EXISTS idx_busstop_neighborhood ON BusStop (NeighborhoodName);
-- PassUp lookups by time point, route and neighborhood (Queries 5, 6, 11, 17, 19)
CREATE INDEX IF NOT EXISTS idx_passup_date_time ON PassUp (Date, Time);
CREATE INDEX IF NOT EXISTS idx_passup_route ON PassUp (RouteNumber, RouteDestination);
CREATE INDEX IF NOT EXISTS idx_passup_neighborhood ON PassUp (NeighborhoodName);
