# Transit & Weather Database

This project creates the Winnipeg transit and weather database and fills it with the data prepared by [Transit-Weather-Data-Pipeline](https://github.com/shaikh-bilall/Transit-Weather-Data-Pipeline). It covers transit on-time performance, bus routes and stops, neighborhoods, pass-ups, and hourly weather. The database lives on the course's SQL Server (`uranium.cs.umanitoba.ca`); a local SQLite file can be used instead for testing. The tables are defined in `src/main/resources/mssql/schema.sql` (SQL Server) and `src/main/resources/schema.sql` (SQLite).

## Requirements and setup

Building needs JDK 25 and Maven. Maven downloads the libraries the application uses (Microsoft's SQL Server JDBC driver, the SQLite JDBC driver and Guava) on the first build. Running the built application needs only Java 25.

From the project directory, build the application:

```powershell
mvn package
```

This runs the tests and writes `target/Transit-Weather-DB-Interface.jar` and the libraries it needs to `target/lib/`. The jar finds `lib/` next to itself, so always keep the two together.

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

### 2. Set up the connection to SQL Server

Create a file named `sqlserver.properties` in the folder you start the application from (the project root here) with these four lines, filling in your own userid and password:

```properties
server=uranium.cs.umanitoba.ca
database=cs3380
user=
password=
```

`sqlserver.properties` holds a password, so git ignores it; never commit it. Connecting needs the VPN or a campus network. The application creates its tables in your own schema on the server (named after your userid).

### 3. Start the application

From the project directory, run:

```powershell
java -jar target/Transit-Weather-DB-Interface.jar
```

The application connects to SQL Server with the settings in `sqlserver.properties`, creates the tables if they don't exist yet, and shows a header with the database and the first and last date it has data for, followed by a menu:

| Choice       | What it does                                                                        |
|--------------|-------------------------------------------------------------------------------------|
| `r`          | Runs one of the 25 analysis queries with parameters you enter.                      |
| `b`          | Browses one of the 8 tables, filtered by values you enter.                          |
| `a`          | Adds the rows in `data/db/` that aren't in the database yet.                        |
| `repopulate` | Deletes all data, then inserts every file in `data/db/` (type the whole word).      |
| `delete`     | Empties every table (type the whole word).                                          |
| `h`          | Explains the menus and how to enter values.                                         |
| `q`          | Quits.                                                                              |

Adding, repopulating and deleting each say what they will do and ask you to confirm with `yes` or `no`. To fill a new database, type **repopulate**. Each query asks for its parameters one at a time; press Enter to keep the value shown in brackets. A value that can't be used, such as a route number that isn't in the data, is explained and asked for again. A result shows at most 25 rows and says when more rows match.

The interface reports in the same style as the pipeline: a line such as `Load Success: …` (green) when an action completes, and `Load Failure: …` (red) when it doesn't. Anything else off the happy path is red too: an answer that can't be used, an action you declined, and rows a load rejected or removed. Colour is shown only on a terminal, and setting the `NO_COLOR` environment variable turns it off.

Optional settings go after the jar's name, for example:

```powershell
java -jar target/Transit-Weather-DB-Interface.jar --db TransitWeather.db
```

| Option          | Meaning                                                                                       |
|-----------------|-----------------------------------------------------------------------------------------------|
| `--sqlserver`   | A different SQL Server settings file. Default `sqlserver.properties`.                          |
| `--db`          | Use this local SQLite file instead of SQL Server, creating it if it doesn't exist.            |
| `--data-dir`    | A different folder containing `db/`. Default `data`.                                          |
| `--batch-size`  | Rows written per batch when loading. Default 50,000.                                          |

`--db` and `--sqlserver` can't be used together. During development, `mvn compile exec:java` runs the application without packaging it; options then go inside `"-Dexec.args=..."`, e.g. `mvn compile exec:java "-Dexec.args=--db TransitWeather.db"`.

### Running on aviary

Aviary has Java 25, so nothing needs to be installed. After `mvn package`, copy these to one folder on aviary (for example with `scp` or WinSCP):

- `target/Transit-Weather-DB-Interface.jar`
- the `target/lib/` folder, as a folder named `lib` next to the jar
- your `sqlserver.properties`
- the `data/` folder, only if you want to load data from aviary

Then, in that folder on aviary:

```
java -jar Transit-Weather-DB-Interface.jar
```

### Adding more data later

**Add new data** keeps the rows already in the database and inserts only rows with a new primary key. To add another academic year, generate it with the pipeline, copy its `data/db/` files into this project's `data/db/` folder, and choose **Add new data**. Running it again over the same files is harmless.

When a load finishes, a summary shows how many rows were read and added for each table, and how many were skipped or rejected, with sample locations for any rejected rows. A validated pipeline run should have no rejected rows.

A full academic year is large: about 33 million transit rows and a few GB on disk. Loading it into a local SQLite file takes several minutes; loading it into SQL Server over the network takes hours.

## Tests

Run the tests from the project directory with:

```powershell
mvn test
```
