# Repair Desk

A web app for the repair counter of a phone store. Staff take in a phone, see every repair that is still in the store, and move each one along until the customer collects it. It is built the classic Java way: servlets handle the requests, JSPs draw the pages, and Tomcat runs it.

**Skills:** Java 17, Servlets, JSP, JSTL, custom tag files, filters and listeners, sessions, Tomcat, JDBC, H2, Docker Compose, JUnit 5, Maven

## Run it

```bash
mvn verify
docker compose up -d --wait
```

Then open http://localhost:8080/repair-desk. `docker compose down` stops it and keeps the tickets, and `docker compose down -v` also deletes them.

Without Docker, copy `target/repair-desk.war` into the `webapps` folder of your own Tomcat 10.1. It then keeps its tickets in a `repair-desk` folder in your home folder.

`mvn verify` needs no Docker. It starts a Tomcat inside the tests.

## The steps of a repair

```
Received ---> Being repaired <--> Ready to collect ---> Collected
    \               |
     \--------------+--> Returned unrepaired
```

## How it works

```
browser -> FormGuardFilter -> servlet -> RepairDesk -> H2 database
                                 |
                                 +-> JSP -> page
```

| Address | GET | POST |
|---|---|---|
| `/tickets` | List and search | |
| `/tickets/new` | Empty form | Open a ticket |
| `/tickets/12` | One ticket and its history | Move it to its next step |

## Design choices

- **No Java code in the pages.** The JSPs only use JSTL and expressions, and a setting in `web.xml` makes Tomcat refuse a page with Java in it.
- **JSPs are under `WEB-INF`.** A browser cannot open them there, so a page never runs without the servlet that prepares its data.
- **Every saved form ends in a redirect.** Refreshing the page afterwards does not open a second ticket.
- **The first person to press a button wins.** Each form sends the status it was looking at, and the update only runs if that is still true. The second person gets the current ticket and a message. A test does this with 8 threads.
- **Every form carries a secret token.** The filter refuses a form without it, so another website cannot send one from a staff member's browser.
- **Everything typed in is escaped.** Text goes through `c:out` on a page and a `PreparedStatement` in the database.
- **The rules know nothing about the web.** `RepairDesk` is tested without Tomcat. The web tests then start Tomcat and use the finished app over HTTP.

## Limits

- There is no login, so Docker only lets your own computer open it. Do not put it on the internet as it is.
- H2 runs inside the app, which is enough for one store. Several Tomcats sharing the work would need a database server.
- The list shows at most 100 tickets, with the longest wait first.
