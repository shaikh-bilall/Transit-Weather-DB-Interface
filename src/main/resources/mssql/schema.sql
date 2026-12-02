-- =============================================================================
-- Winnipeg Transit Times Affected by Weather Conditions — schema (SQL Server)
--
-- The same tables, keys and rules as the SQLite schema (src/main/resources/schema.sql,
-- whose header documents the data/db/ CSV contract), written in T-SQL:
--   * Dates and times are DATE and TIME(0) rather than text.
--   * Text is NVARCHAR, with a limited length wherever it's part of a key, and every
--     foreign key has exactly the type of the column it references.
--   * Primary keys ignore duplicate keys on insert, so a row whose key is already
--     present is skipped and the existing row kept, as the loader expects.
--   * Performance is stored in its clustered primary key, as WITHOUT ROWID does in SQLite.
--   * The trigger that classifies each hour reads the inserted rows.
--   * Every table is named with {schema}., which the application replaces with the
--     signed-in user's own schema: on a shared server, users can't create in dbo.
-- Batches are separated by lines holding only GO.
-- =============================================================================

IF OBJECT_ID('{schema}.PassUp', 'U') IS NOT NULL DROP TABLE {schema}.PassUp;
IF OBJECT_ID('{schema}.Performance', 'U') IS NOT NULL DROP TABLE {schema}.Performance;
IF OBJECT_ID('{schema}.StoppedAt', 'U') IS NOT NULL DROP TABLE {schema}.StoppedAt;
IF OBJECT_ID('{schema}.BusStop', 'U') IS NOT NULL DROP TABLE {schema}.BusStop;
IF OBJECT_ID('{schema}.BusRoute', 'U') IS NOT NULL DROP TABLE {schema}.BusRoute;
IF OBJECT_ID('{schema}.Neighborhood', 'U') IS NOT NULL DROP TABLE {schema}.Neighborhood;
IF OBJECT_ID('{schema}.TimeAndWeather', 'U') IS NOT NULL DROP TABLE {schema}.TimeAndWeather;
IF OBJECT_ID('{schema}.CategoryLookUp', 'U') IS NOT NULL DROP TABLE {schema}.CategoryLookUp;
GO

-- Each category is one continuous interval [StartTime, EndTime) on the 24-hour
-- clock. An interval with StartTime > EndTime wraps past midnight.
CREATE TABLE {schema}.CategoryLookUp (
    Category    NVARCHAR(20) NOT NULL,
    StartTime   TIME(0)      NOT NULL,
    EndTime     TIME(0)      NOT NULL,
    PRIMARY KEY (Category) WITH (IGNORE_DUP_KEY = ON),
    CHECK (StartTime <> EndTime)
);

INSERT INTO {schema}.CategoryLookUp (Category, StartTime, EndTime) VALUES
    ('Peak',     '08:00:00', '18:00:00'),
    ('Off-Peak', '18:00:00', '08:00:00');

CREATE TABLE {schema}.TimeAndWeather (
    Date          DATE         NOT NULL,
    Time          TIME(0)      NOT NULL,
    Category      NVARCHAR(20),
    Temperature   FLOAT        NOT NULL,
    SnowOnGround  FLOAT        NOT NULL,
    WindChill     FLOAT        NOT NULL,
    Precipitation FLOAT        NOT NULL,
    PRIMARY KEY (Date, Time) WITH (IGNORE_DUP_KEY = ON),
    FOREIGN KEY (Category) REFERENCES {schema}.CategoryLookUp (Category)
);
GO

-- Classifies each new hour with the CategoryLookUp interval that contains it.
CREATE TRIGGER {schema}.trg_TimeAndWeather_category
ON {schema}.TimeAndWeather
AFTER INSERT
AS
BEGIN
    SET NOCOUNT ON;
    UPDATE w
    SET Category = (
        SELECT TOP 1 c.Category
        FROM {schema}.CategoryLookUp c
        WHERE (c.StartTime < c.EndTime AND i.Time >= c.StartTime AND i.Time < c.EndTime)
           OR (c.StartTime > c.EndTime AND (i.Time >= c.StartTime OR i.Time < c.EndTime))
        ORDER BY c.Category
    )
    FROM {schema}.TimeAndWeather w
    JOIN inserted i
        ON w.Date = i.Date
        AND w.Time = i.Time
    WHERE i.Category IS NULL;
END;
GO

CREATE TABLE {schema}.Neighborhood (
    Name            NVARCHAR(100) NOT NULL,
    NeighborhoodID  INT           NOT NULL UNIQUE,
    Polygon         NVARCHAR(MAX) NOT NULL,
    PRIMARY KEY (Name) WITH (IGNORE_DUP_KEY = ON)
);

CREATE TABLE {schema}.BusStop (
    StopNumber       NVARCHAR(10)  NOT NULL,
    StopName         NVARCHAR(150) NOT NULL,
    Latitude         FLOAT         NOT NULL,
    Longitude        FLOAT         NOT NULL,
    NeighborhoodName NVARCHAR(100) NOT NULL,
    PRIMARY KEY (StopNumber) WITH (IGNORE_DUP_KEY = ON),
    FOREIGN KEY (NeighborhoodName) REFERENCES {schema}.Neighborhood (Name)
);

CREATE TABLE {schema}.BusRoute (
    RouteNumber      NVARCHAR(10)  NOT NULL,
    RouteDestination NVARCHAR(100) NOT NULL,
    PRIMARY KEY (RouteNumber, RouteDestination) WITH (IGNORE_DUP_KEY = ON)
);

CREATE TABLE {schema}.StoppedAt (
    RouteNumber      NVARCHAR(10)  NOT NULL,
    RouteDestination NVARCHAR(100) NOT NULL,
    StopNumber       NVARCHAR(10)  NOT NULL,
    PRIMARY KEY (RouteNumber, RouteDestination, StopNumber) WITH (IGNORE_DUP_KEY = ON),
    FOREIGN KEY (RouteNumber, RouteDestination) REFERENCES {schema}.BusRoute (RouteNumber, RouteDestination),
    FOREIGN KEY (StopNumber) REFERENCES {schema}.BusStop (StopNumber)
);

CREATE TABLE {schema}.Performance (
    RouteNumber      NVARCHAR(10)  NOT NULL,
    RouteDestination NVARCHAR(100) NOT NULL,
    StopNumber       NVARCHAR(10)  NOT NULL,
    Date             DATE          NOT NULL,
    Time             TIME(0)       NOT NULL,
    ScheduledTime    TIME(0)       NOT NULL,
    Deviation        INT           NOT NULL,
    PRIMARY KEY CLUSTERED (RouteNumber, RouteDestination, StopNumber, Date, Time, ScheduledTime, Deviation)
        WITH (IGNORE_DUP_KEY = ON),
    FOREIGN KEY (RouteNumber, RouteDestination) REFERENCES {schema}.BusRoute (RouteNumber, RouteDestination),
    FOREIGN KEY (StopNumber) REFERENCES {schema}.BusStop (StopNumber),
    FOREIGN KEY (RouteNumber, RouteDestination, StopNumber)
        REFERENCES {schema}.StoppedAt (RouteNumber, RouteDestination, StopNumber),
    FOREIGN KEY (Date, Time) REFERENCES {schema}.TimeAndWeather (Date, Time)
);

CREATE TABLE {schema}.PassUp (
    PassUpID         INT           NOT NULL,
    PassUpType       NVARCHAR(50)  NOT NULL,
    Date             DATE          NOT NULL,
    PassUpTime       TIME(0)       NOT NULL,
    Time             TIME(0)       NOT NULL,
    Longitude        FLOAT         NOT NULL,
    Latitude         FLOAT         NOT NULL,
    RouteNumber      NVARCHAR(10)  NOT NULL,
    RouteDestination NVARCHAR(100) NOT NULL,
    NeighborhoodName NVARCHAR(100) NOT NULL,
    PRIMARY KEY (PassUpID) WITH (IGNORE_DUP_KEY = ON),
    FOREIGN KEY (Date, Time) REFERENCES {schema}.TimeAndWeather (Date, Time),
    FOREIGN KEY (RouteNumber, RouteDestination) REFERENCES {schema}.BusRoute (RouteNumber, RouteDestination),
    FOREIGN KEY (NeighborhoodName) REFERENCES {schema}.Neighborhood (Name)
);
GO
