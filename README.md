# Java Projects

Hi, I'm Manoj, a Computer Science graduate from UMass Lowell. These are my Java projects, from core Java up to full stack apps. Each one has its own folder, README and tests, and the tests run on GitHub after every push.

## Projects

### [SOAP Report Service](day-11-soap-reports)

A SOAP web service that gives other programs the sales reports of a phone store chain, built with JAX-WS from a handwritten WSDL.

- Sends a store's month with a line per product, or ranks every store by revenue
- Generates its Java interface and client from the WSDL, so the code cannot drift from the contract
- Checks every message and sales file against an XML schema, and says what is wrong with it
- Blocks XML that tries to make it open other files, tested on both a message and a sales file

**Built with:** Java 17, SOAP, JAX-WS, WSDL, XML Schema, JAXB, StAX, JUnit 5, Maven

### [Login Service](day-10-login-service)

A JSON API that logs in the staff of a phone store and gives other programs a signed token that says who they are.

- Lets managers add accounts and switch them off, and keeps staff out of the manager addresses
- Ends a session when its refresh token is used twice, because somebody may have stolen it
- Stops password guessing after 5 tries, tested with 40 wrong guesses on 8 threads
- Refuses tokens that were changed, unsigned, out of date or signed with another key

**Built with:** Java 17, Spring Boot, Spring Security, JWT, bcrypt, JDBC, H2, Bean Validation, MockMvc, JUnit 5, Maven

### [Orders API](day-09-orders-api)

A JSON API that takes orders for a phone store and follows each one until it is shipped or cancelled, built with Spring Boot and PostgreSQL.

- Saves an order and takes its stock together, or changes nothing when one item is out of stock
- Never oversells, tested with 40 orders on 8 threads for 10 phones
- Returns the first order when the same one is sent twice, so a retry never buys two phones
- Loads a page of orders in 2 queries, and a test fails if that number grows

**Built with:** Java 17, Spring Boot, Spring Data JPA, Hibernate, PostgreSQL, Bean Validation, Docker Compose, MockMvc, JUnit 5, Maven

### [Product Catalog](day-08-product-catalog)

A product catalog for a phone store, with web pages for shoppers and a JSON API for staff, built with Spring and no Spring Boot.

- Shows today's price with the best deal, and a new kind of deal is one new class
- Lets shoppers search by name, category and highest price
- Refuses a change made from an old copy, so staff cannot overwrite each other
- Needs a staff key for changes, and logs each one through a Spring event

**Built with:** Java 17, Spring Core, Spring MVC, Thymeleaf, Jackson, MockMvc, Tomcat, Docker Compose, JUnit 5, Maven

### [TimeTrack Design](day-07-timetrack-design)

The object design of a time clock and billing app shared by many companies, drawn in UML and written in plain Java.

- Goes from what people need to classes, with class, sequence and state diagrams that GitHub draws on the page
- Fails the build when the class diagrams and the code no longer match
- Keeps each company's people, projects and time apart
- Bills a client's month only once, and only when all of its time is approved

**Built with:** Java 17, OOAD, UML, Mermaid, records, interfaces, reflection, JUnit 5, Maven

### [Repair Desk](day-06-repair-desk)

A web app for the repair counter of a phone store, where staff take in phones and follow each repair until it is collected.

- Opens a ticket for each phone, and finds it again by customer, phone number or device
- Only offers the steps a repair can take next, and keeps a dated history of each one
- Warns the second person when two people change the same ticket at once
- Refuses forms sent from other websites, and shows anything typed in as plain text

**Built with:** Java 17, Servlets, JSP, JSTL, Tomcat, JDBC, H2, Docker Compose, JUnit 5, Maven

### [Month-End Reports](day-05-month-end-reports)

An Oracle PL/SQL package, with a Java command line app, that closes a phone store chain's books at the end of each month.

- Adds up sales, returns, expenses and commission, then saves one report per store
- Locks a closed month in the database, so no program can change it until it is reopened
- Closes every store that is ready, and says why any other store is still open
- Counts a sale that is being saved while the month closes, or refuses it, but never loses it

**Built with:** Java 17, Oracle, PL/SQL procedures, functions, packages and triggers, JDBC, Docker Compose, JUnit 5, Maven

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

The Store Database, Month-End Reports and Orders API also need Docker. Run `docker compose up -d --wait` in the project's folder first, because their tests use a real MySQL, Oracle or PostgreSQL server.

The Repair Desk and Product Catalog are web apps. Build them with `mvn verify`, then start them with Docker or your own Tomcat 10.1.

Each project's README shows how to start it.

## Contact

[LinkedIn](https://linkedin.com/in/manojreddy-chengali) · manojreddychengali@gmail.com
