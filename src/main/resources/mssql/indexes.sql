-- Secondary indexes, created after a bulk load (building them once at the end is
-- much faster than maintaining them during inserts). They support the joins that
-- don't start with a table's primary-key prefix. A load into a populated database
-- finds them already there.

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'idx_performance_date_time'
               AND object_id = OBJECT_ID('{schema}.Performance'))
    CREATE INDEX idx_performance_date_time ON {schema}.Performance (Date, Time);
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'idx_performance_stop'
               AND object_id = OBJECT_ID('{schema}.Performance'))
    CREATE INDEX idx_performance_stop ON {schema}.Performance (StopNumber);
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'idx_busstop_neighborhood'
               AND object_id = OBJECT_ID('{schema}.BusStop'))
    CREATE INDEX idx_busstop_neighborhood ON {schema}.BusStop (NeighborhoodName);
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'idx_passup_date_time'
               AND object_id = OBJECT_ID('{schema}.PassUp'))
    CREATE INDEX idx_passup_date_time ON {schema}.PassUp (Date, Time);
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'idx_passup_route'
               AND object_id = OBJECT_ID('{schema}.PassUp'))
    CREATE INDEX idx_passup_route ON {schema}.PassUp (RouteNumber, RouteDestination);
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'idx_passup_neighborhood'
               AND object_id = OBJECT_ID('{schema}.PassUp'))
    CREATE INDEX idx_passup_neighborhood ON {schema}.PassUp (NeighborhoodName);
GO
