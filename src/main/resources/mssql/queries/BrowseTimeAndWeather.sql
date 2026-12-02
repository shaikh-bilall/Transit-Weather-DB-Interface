SELECT TOP (:RowLimit) Date, Time, Category, Temperature, SnowOnGround, WindChill, Precipitation
FROM {schema}.TimeAndWeather
WHERE Date BETWEEN :StartDate AND :EndDate
  AND (:Category IS NULL OR Category = :Category)
ORDER BY Date, Time
