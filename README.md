# Java Projects

Hi, I'm Manoj, a Computer Science graduate from UMass Lowell. These are my Java projects, from core Java up to full stack apps. Each one has its own folder, README and tests, and the tests run on GitHub after every push.

## Projects

### [Shift Scheduler](day-04-shift-scheduler)

A command line tool that plans a week of shifts for a phone store and writes a message for each employee and the manager.

- Follows each person's available days and weekly hours, and leaves at least 10 hours between shifts
- Fills the hardest shifts first, then shares the work with whoever has the fewest hours
- Says why each person was ruled out when nobody can take a shift
- Keeps going when one message fails, and was checked against 500 random weeks

**Built with:** Java 17, Lombok, JUnit 5, Mockito, java.time, Maven

### [Store Database](day-03-store-database)

A MySQL database for a chain of phone stores, with a command line app that records stock and sales through JDBC.

- Saves each sale as one transaction, so a sale that cannot be filled changes nothing
- Never sells more than is in stock, tested with 200 sales on 8 threads
- Prints a monthly report of units and revenue for each store
- Compares three versions of one query, where an index and a better date filter cut rows read from 50,001 to 792

**Built with:** Java 17, JDBC, MySQL, SQL indexes and query tuning, Docker Compose, JUnit 5, Maven

### [Sales File Importer](day-02-sales-importer)

A command line tool that reads daily sales files from many phone stores in parallel and adds them up into one report.

- Reads several files at once and passes sales through a size-limited queue, so fast readers wait instead of piling up work
- Skips bad lines and logs the file, line number and reason for each one
- Counts a file that was sent twice only once, and flags sales that share an id but do not match
- Keeps going when a file is broken, and loses nothing in a test with 40 files on 8 threads

**Built with:** Java 17, ExecutorService, BlockingQueue, Log4j2, streams, JUnit 5, Maven

### [Inventory Ledger](day-01-inventory-ledger)

A command line app that tracks stock for a phone store.

- Records every delivery and sale, and blocks selling more than is in stock
- Reports low stock, best sellers and total stock value
- Stays correct when many sales happen at once, tested with 500 sales on 8 threads
- Saves data between runs, and refuses unsafe files when loading

**Built with:** Java 17, Collections, streams, multithreading, serialization, JUnit 5, Maven

## Run a project

You need Java 17 and Maven. Open a project folder and run:

```bash
mvn package
```

The Store Database also needs Docker. Run `docker compose up -d --wait` in its folder first, because its tests use a real MySQL server.

Each project's README shows how to start it.

## Contact

[LinkedIn](https://linkedin.com/in/manojreddy-chengali) · manojreddychengali@gmail.com
