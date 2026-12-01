SELECT Date, Time, Temperature, SnowOnGround, Category
FROM TimeAndWeather
WHERE Date BETWEEN :FirstDate AND :LastDate
  AND Time >= :From
  AND (:MaxHours IS NULL OR :MaxHours > 0)
ORDER BY Date, Time
LIMIT :RowLimit
