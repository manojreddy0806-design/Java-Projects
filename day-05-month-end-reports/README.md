# Month-End Reports

Closes the books for a chain of phone stores at the end of each month. An Oracle PL/SQL package adds up sales, returns, expenses and commission, saves the result, and locks the month so nothing in it can change. A small Java command line app calls the package through JDBC.

**Skills:** Java 17, Oracle, PL/SQL packages, procedures, functions and triggers, JDBC CallableStatement, REF CURSOR, transactions and savepoints, Docker Compose, JUnit 5, Maven

## Run it

You need Docker for the database. The tests use it too, so start it first. The first start downloads an Oracle image, which takes a few minutes.

```bash
docker compose up -d --wait
mvn package
java -jar target/month-end-reports-1.0.0.jar demo
```

`demo` installs the tables and the package, then adds made-up sales for January and February 2026. Then try:

```bash
java -jar target/month-end-reports-1.0.0.jar close-all 2026-01
java -jar target/month-end-reports-1.0.0.jar close-all 2026-02
java -jar target/month-end-reports-1.0.0.jar report Lowell 2026-02
java -jar target/month-end-reports-1.0.0.jar sell Lowell Ana 50 2026-02-15
```

In February one store has a sale with no employee, so it stays open and the other two close. Use `assign <sale id> Emma` to fix it, then run `close-all` again. The last command is refused, because February is closed. The report looks like this:

```
Lowell, 2026-02

Sales                    57
Revenue            19459.45  (-9.8% on the month before)
Expenses            2810.40
Commission           404.08
Profit             16244.97

Employee              Sales   Commission
Ana                11489.73       244.69
Ben                 7969.72       159.39
```

`docker compose down` stops the database, and `docker compose down -v` also deletes its data. To use another server, set `DB_URL`, `DB_USER` and `DB_PASSWORD`. The SQL needs Oracle 23ai or newer, because it uses `CREATE TABLE IF NOT EXISTS`.

## The package

| Name | Kind | What it does |
|---|---|---|
| `net_sales` | function | Sales minus returns for a store and month |
| `commission_on` | function | 2% of the first 10,000 and 3% of the rest |
| `check_open` | procedure | Fails if a month is closed |
| `close_month` | procedure | Checks, adds up and saves one store's month |
| `close_all` | procedure | Closes every store that is ready and returns the ones that are not |
| `reopen_month` | procedure | Undoes a close |
| `open_report` | procedure | Returns the summary and the staff lines as two cursors |

The code is in [month_end.sql](src/main/resources/month_end.sql).

## Design choices

- **The rules live in the database.** Two triggers refuse changes to a closed month, so another program or a manual `UPDATE` cannot get around them. The tests check this with plain SQL.
- **The package never commits.** Java makes each call one transaction, so a close is saved completely or not at all.
- **A close waits for sales that are still being saved.** It locks `sales` and `expenses` first. Without that, a sale could land in the month just after it was added up. Tests cover both orders, and 8 closes at the same time.
- **One bad store does not stop the rest.** `close_all` sets a savepoint before each store and goes back to it if sales have no employee. Any other error stops the run, because it means something unexpected is wrong.
- **Totals are added up by SQL, not in a loop.** `commission_on` is called inside the `INSERT ... SELECT`.
- **The installer checks for compile errors.** Oracle saves a broken package without failing the JDBC call, so the app reads `user_errors` afterwards.

## Limits

- The app opens a new connection for each call, which is fine for a command line tool. A server would need a connection pool, and the tests already use one: without it, Oracle refused some of their connections.
- The lock covers all stores, so every till waits for the moment a close takes. Locking one store's row instead would mean every sale has to take that lock too.
- Reopening a month deletes its report. It does not keep a history of who reopened it or why.
- The passwords in `docker-compose.yml` and `docker/` are only for this local database, which only accepts connections from your own computer.
