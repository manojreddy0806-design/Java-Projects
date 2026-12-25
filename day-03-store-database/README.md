# Store Database

A MySQL database for a chain of phone stores, with a small Java command line app that uses it through plain JDBC. It records deliveries and sales, prints monthly reports, and shows how an index and a small change to a query cut the rows MySQL has to read.

**Skills:** Java 17, JDBC, MySQL, SQL joins and transactions, indexes, query tuning with EXPLAIN, Docker Compose, JUnit 5, Maven

## Run it

You need Docker for the database. The tests use it too, so start it first.

```bash
docker compose up -d --wait
mvn package
java -jar target/store-database-1.0.0.jar demo 50000
```

`demo` creates the tables and fills them with made-up sales. Then try:

```bash
java -jar target/store-database-1.0.0.jar sell Lowell IP15=1 CASE=2
java -jar target/store-database-1.0.0.jar stock Lowell IP15
java -jar target/store-database-1.0.0.jar report Lowell 2026-03
java -jar target/store-database-1.0.0.jar tune Lowell 2026-03
```

`docker compose down` stops the database, and `docker compose down -v` also deletes its data. To use another server, set `DB_URL`, `DB_USER` and `DB_PASSWORD`.

## Tables

```
stores ----< sales ----< sale_items >---- products
stores ----< stock >---- products
```

## Query tuning

`tune` asks how many sales one store made in one month, three ways. With the 50,000 demo sales:

| Query | Plan | Rows read |
|---|---|---|
| No index | ALL | 50,001 |
| Index on store and time, but the date is inside `MONTH(sold_at)` | ref | 9,810 |
| Same index, with `sold_at >= start AND sold_at < end` | range | 792 |

All three give the same answer, 792 sales. The index alone was not enough: MySQL cannot use the time part of the index when a function is wrapped around the column. The counts come from MySQL's own `Handler_read` counters, and a test checks them, so removing the index fails the build.

## Design choices

- **A sale is one transaction.** If any item is out of stock, the whole sale is undone.
- **Checking and taking stock is one statement.** `UPDATE ... WHERE quantity >= ?` leaves no gap for another sale to slip into. A test runs 200 sales on 8 threads against 50 phones; exactly 50 succeed.
- **Products are locked in sorted order.** Two sales of the same products cannot each wait for the other.
- **Each sale keeps its own price.** Changing a product's price does not rewrite old reports.
- **Every value goes in through a `PreparedStatement`.** Input is never read as SQL.
- **Tests use a real MySQL server.** They have their own database, so your data is left alone.

## Limits

- Each call opens a new connection. A server handling many requests would use a connection pool.
- The demo sales are past sales, so they do not change stock.
- The password in `docker-compose.yml` is only for this local database, which only accepts connections from your own computer.
