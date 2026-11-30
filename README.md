# Transit & Weather Database

This project creates the Winnipeg transit and weather database and fills it with the data prepared by [Transit-Weather-Data-Pipeline](../Transit-Weather-Data-Pipeline). It covers transit on-time performance, bus routes and stops, neighborhoods, pass-ups, and hourly weather. The database is a local SQLite file, and its tables are defined in `src/main/resources/schema.sql`.

## Requirements and setup

Use JDK 25 and Maven. The only runtime dependency is the SQLite JDBC driver, which Maven downloads on the first build.

From the project directory, build the project:

```powershell
mvn compile
```

## Usage

This project assumes the pipeline has already produced its final output. See the pipeline's README for how to generate it.

### 1. Copy the pipeline's output into this project

The pipeline writes the database files (one or more CSV files per table) to its `data/db/` folder. Copy or move that entire `db` folder, with all of its files, into a folder named `data` at the root of this project. Create the `data` folder if it doesn't exist. The result should look like this:

```
Transit-Weather-DB-Interface/
├── data/
│   └── db/
│       ├── BusRoute.csv
│       ├── BusStop.csv
│       ├── Neighborhood.csv
│       ├── StoppedAt.csv
│       ├── TimeAndWeather-YYYY-MM.csv
│       ├── Performance-YYYY-MM.csv
│       ├── PassUp-YYYY-MM.csv
│       └── ... (the other monthly files)
├── src/
├── pom.xml
└── README.md
```

Copy the files exactly as the pipeline wrote them: don't rename, edit or reorganize them. The `data` folder isn't tracked by git.

### 2. Insert the files into the database

From the project directory, run:

```powershell
mvn compile exec:java
```

This reads every file in `data/db/` and inserts it into the database file `TransitWeather.db` at the project root. The database is created automatically if it doesn't exist.

Optional settings go inside `"-Dexec.args=..."`, for example:

```powershell
mvn compile exec:java "-Dexec.args=--reset"
```

Separate several settings with spaces, e.g. `"-Dexec.args=--reset --db Test.db"`.

| Option          | Meaning                                                                          |
|-----------------|----------------------------------------------------------------------------------|
| `--reset`       | Delete all data and re-create the tables before inserting.                       |
| `--db`          | A different database file to create or add to. Default `TransitWeather.db`.      |
| `--data-dir`    | A different folder containing `db/`. Default `data`.                             |
| `--batch-size`  | Rows written per batch. Default 50,000.                                          |

### Adding more data later

Without `--reset`, new files are added to the existing database, and rows already in it are kept. To add another academic year, generate it with the pipeline, copy its `data/db/` files into this project's `data/db/` folder, and run the command in step 2 again. Running it again over the same files is harmless.

When the load finishes, a summary shows how many rows were read and added for each table, and how many were skipped or rejected, with sample locations for any rejected rows. A validated pipeline run should have no rejected rows.

A full academic year is large: about 33 million transit rows and a few GB on disk, and loading it takes several minutes.

## Tests

Run the tests from the project directory with:

```powershell
mvn test
```
