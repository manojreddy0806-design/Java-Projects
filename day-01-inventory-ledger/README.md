# Day 1: Inventory ledger

A command line stock tracker for a phone store. It records what arrives and what sells, warns about low stock, and keeps the data between runs.

**Skills:** Java 17, OOP, Collections, streams, exception handling, multithreading, serialization, JUnit 5, Maven

## Run it

```bash
mvn package
java -jar target/inventory-ledger-1.0.0.jar
```

```
add IP15 799.99 3 iPhone 15
receive IP15 5
sell IP15 2
report
quit
```

## Design choices

- **Every change is a ledger line.** Lines are added, never edited, so there is always a history.
- **Selling is one locked step.** A test runs 500 sales on 8 threads against 100 phones; exactly 100 succeed.
- **Money is in cents.** `double` cannot store 0.10 exactly.
- **Loading uses an allow-list.** Java deserialization can run unwanted code, so unknown classes are refused.
- **Saving is crash-safe.** It writes a temp file, then swaps it in.
