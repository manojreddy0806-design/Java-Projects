# Sales File Importer

A command line tool that reads a folder of daily sales files from many phone stores at the same time and adds them up into one report. Bad lines, repeated files and broken files are reported instead of spoiling the totals.

**Skills:** Java 17, ExecutorService, BlockingQueue, producer and consumer, Log4j2, records and sealed interfaces, streams, JUnit 5, Maven

## Run it

```bash
mvn package
java -jar target/sales-importer-1.0.0.jar sample-data
```

An optional second value sets the number of reader threads. The report goes to the screen, and the full log goes to `logs/import.log`. The exit code is 1 if any file could not be read.

Each file starts with this header:

```
sale_id,store,date,sku,quantity,unit_price
B-1001,Boston,2026-01-05,IP15,1,799.99
```

## How it works

```
file 1 -> reader thread \
file 2 -> reader thread  -> queue (1,000 max) -> main thread -> report
file 3 -> reader thread /
```

## Design choices

- **The queue has a limit.** If readers get ahead, they wait, so the queue cannot fill up memory.
- **Only one thread adds up totals.** Readers never touch the totals, so no locks are needed.
- **Each reader's last message says its file is finished.** The main thread stops after one per file. It is sent even when a file fails, so the import never waits forever for a broken file.
- **File order does not matter.** Files finish in a different order each run, so if two different sales share an id, neither is counted and the id is reported.
- **Log lines carry the file name.** Log4j2's thread context tags each line, so mixed output from many threads is still readable.

## Limits

- Fields cannot contain commas or quotes.
- Every sale is kept in memory to spot repeats, and only within one run. A database would be the next step for bigger imports.
