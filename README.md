# Transit & Weather Database

This project creates the Winnipeg transit and weather database and fills it with the data prepared by [Transit-Weather-Data-Pipeline](https://github.com/shaikh-bilall/Transit-Weather-Data-Pipeline). It covers transit on-time performance, bus routes and stops, neighborhoods, pass-ups, and hourly weather. The database is a local SQLite file, and its tables are defined in `src/main/resources/schema.sql`.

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

### 2. Start the application

From the project directory, run:

```powershell
mvn compile exec:java
```

The application opens the database file `TransitWeather.db` at the project root, creating it with empty tables if it doesn't exist, and shows a menu:

| Choice                                  | What it does                                                                                     |
|-----------------------------------------|--------------------------------------------------------------------------------------------------|
| Run a predefined query                  | Runs one of the 25 analysis queries with parameters you enter.                                   |
| Browse a table                          | Shows the rows of one of the 8 tables, filtered by values you enter.                             |
| Delete all data                         | Empties every table.                                                                             |
| Repopulate from the data folder         | Deletes all data, then inserts every file in `data/db/`.                                         |
| Add new data from the data folder       | Inserts the rows in `data/db/` that aren't in the database yet.                                  |
| Help                                    | Explains the menus and how to enter values.                                                      |

To fill a new database, choose **Repopulate**. Each query asks for its parameters one at a time; press Enter to keep the value shown in brackets. A result shows at most 25 rows and says when more rows match.

Optional settings go inside `"-Dexec.args=..."`, for example:

```powershell
mvn compile exec:java "-Dexec.args=--db Test.db"
```

Separate several settings with spaces, e.g. `"-Dexec.args=--db Test.db --data-dir other"`.

| Option          | Meaning                                                                          |
|-----------------|----------------------------------------------------------------------------------|
| `--db`          | A different database file to open or create. Default `TransitWeather.db`.        |
| `--data-dir`    | A different folder containing `db/`. Default `data`.                             |
| `--sqlserver`   | Use SQL Server instead of SQLite, with the settings in the given file.           |
| `--batch-size`  | Rows written per batch when loading. Default 50,000.                             |

### Using the SQL Server database

The application can use 3380's MS SQL Server database instead of the local SQLite file. Create a file named `sqlserver.properties` at the project root with these four lines, filling in your own userid and password:

```properties
server=uranium.cs.umanitoba.ca
database=cs3380
user=
password=
```

Then start the application with:

```powershell
mvn compile exec:java "-Dexec.args=--sqlserver sqlserver.properties"
```

`sqlserver.properties` holds a password, so git ignores it; never commit it. Connecting needs the VPN or a campus network. Maven downloads Microsoft's SQL Server JDBC driver on the first build.

### Adding more data later

**Add new data** keeps the rows already in the database and inserts only rows with a new primary key. To add another academic year, generate it with the pipeline, copy its `data/db/` files into this project's `data/db/` folder, and choose **Add new data**. Running it again over the same files is harmless.

When a load finishes, a summary shows how many rows were read and added for each table, and how many were skipped or rejected, with sample locations for any rejected rows. A validated pipeline run should have no rejected rows.

A full academic year is large: about 33 million transit rows and a few GB on disk, and loading it takes several minutes.

## Tests

Run the tests from the project directory with:

```powershell
mvn test
```
