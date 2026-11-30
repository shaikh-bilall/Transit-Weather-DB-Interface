# Database loader

Creates the SQLite database from `src/main/resources/schema.sql` and fills it from the
files that [Transit-Weather-Data-Pipeline](../Transit-Weather-Data-Pipeline) writes to
`data/db/`. It inserts the rows with parameterized JDBC batches, so no SQL text is
ever built from data values.

## The contract

`schema.sql` is the interface between the two projects. Its header spells out the
CSV contract:
- The pipeline writes `data/db/<Table>.csv`, or monthly shards
  `data/db/<Table>-YYYY-MM.csv`, but not both for one table.
- The header row is the table's column names.
- Files are UTF-8 with no BOM, and an empty field means NULL.
- Dates are `YYYY-MM-DD` and times are `HH:MM:SS`.

The pipeline's validators enforce the data rules. The loader also re-checks
everything it can.

The loader has no per-table code:
1. It reads the tables, columns and foreign keys from the database and loads
   parents before children.
2. For each table, it finds its files in `data/db/`. It rejects a file whose header
   has an unknown column or lacks a required one (NOT NULL or primary key).
3. It builds the INSERT from the header.

The database owns `CategoryLookUp`. Its rows are in `schema.sql` (Peak 08:00–18:00,
Off-Peak otherwise, wrapping past midnight), and a trigger fills
`TimeAndWeather.Category` for each inserted hour.

## Running

Build with JDK 25 (the project's language level):

```powershell
mvn -o compile
```

Load (from this project's directory):

```powershell
java --enable-native-access=ALL-UNNAMED -cp "target/classes;$env:USERPROFILE\.m2\repository\org\xerial\sqlite-jdbc\3.50.3.0\sqlite-jdbc-3.50.3.0.jar" transitWeatherProject.loader.LoaderMain --data-dir "<path to pipeline>\data" --db TransitWeather.db
```

| Option          | Meaning                                                                       |
|-----------------|-------------------------------------------------------------------------------|
| `--data-dir`    | The pipeline's `data` directory (the one containing `db/`). Required.         |
| `--db`          | SQLite file to create or update. Default `TransitWeather.db`.                 |
| `--reset`       | Drop and re-create all tables first, which **deletes all data**. The schema is always created in a file with no tables. |
| `--batch-size`  | Rows per batch and transaction. Default 50,000.                               |

Without `--reset`, existing rows are kept, rows whose primary key already exists are
skipped, and only new rows are added. That makes re-running harmless and lets new
months or academic years be added later.

## Rejected rows

If a batch hits a constraint failure (NOT NULL, CHECK or FOREIGN KEY), it's rolled
back and retried row by row. Only the offending rows are skipped. The summary groups
them by SQLite's message and gives sample `file:line` locations. A validated
pipeline run should report none.

SQLite doesn't enforce declared types or lengths, so type and format checking
depends on the pipeline validators.

## Tests

```powershell
mvn test
```

The JUnit 5 tests in `src/test/java` cover:
- CSV parsing: quoting, BOM, line numbers and malformed files.
- File discovery and the shard naming rules.
- The schema itself: tables, load order, CategoryLookUp rows, and the trigger's
  Peak/Off-Peak boundaries.
- End-to-end loads into a temporary database: type and NULL storage, re-loading,
  adding a month, header mismatches, and rows rejected by NOT NULL, CHECK and
  FOREIGN KEY constraints.

## Tested on

The test used sample `data/db/` files built from the 2023–24 reference data: two
transit months, 6.4M Performance rows.
- A fresh load took 112 s, with 0 rejected rows, and `PRAGMA foreign_key_check` was
  clean.
- Re-running it inserted nothing and reported every row as already present.
- A full year is about 33M transit rows. The earlier prototype stored it in about
  4.4 GB including indexes.

## Notes for the move to the remote server

- `WITHOUT ROWID`, `ON CONFLICT DO NOTHING`, `SAVEPOINT`, the trigger body and the
  `PRAGMA`s are SQLite syntax.
- The sqlite-jdbc driver isn't bundled into a runnable jar yet. Aviary needs that
  (it must run with no installs).
