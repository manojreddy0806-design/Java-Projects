# Java Projects

Hi, I'm Manoj, a Computer Science graduate from UMass Lowell. These are my Java projects, from core Java up to full stack apps. Each one has its own folder, README and tests, and the tests run on GitHub after every push.

## Projects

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
