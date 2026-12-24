# Java Projects

Hi, I'm Manoj, a Computer Science graduate from UMass Lowell. These are my Java projects, from core Java up to full stack apps. Each one has its own folder, README and tests, and the tests run on GitHub after every push.

## Projects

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

Each project's README shows how to start it.

## Contact

[LinkedIn](https://linkedin.com/in/manojreddy-chengali) · manojreddychengali@gmail.com
