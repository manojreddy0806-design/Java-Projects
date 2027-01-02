# SOAP Report Service

A web service that gives other programs the sales reports of a phone store chain over SOAP. It reads each store's sales from XML files, and a WSDL file describes exactly what can be asked and what comes back.

**Skills:** Java 17, SOAP 1.1, JAX-WS (Jakarta XML Web Services), contract-first WSDL, XML Schema (XSD), JAXB, StAX, SOAP faults, JUnit 5, Maven

## Run it

```bash
mvn package
java -jar target/soap-reports-1.0.0.jar serve sample-data
```

Then ask it for reports from a second terminal. Each command sends a SOAP request:

```bash
java -jar target/soap-reports-1.0.0.jar stores
java -jar target/soap-reports-1.0.0.jar report Lowell 2026-02
java -jar target/soap-reports-1.0.0.jar rank 2026-02
```

The report looks like this:

```
Lowell, 2026-02

Sales               5
Returns             1
Total              10      3218.42

Product         Units      Revenue
IP15                3      2378.98
PX8                 1       699.50
CHARGER             4        99.96
CASE                2        39.98
```

Programs in any language can call it too. This sends the XML by hand:

```bash
curl http://localhost:8084/sales-reports -H "Content-Type: text/xml" -d @sample-requests/monthly-report.xml
```

The WSDL is at http://localhost:8084/sales-reports?wsdl. Tools such as SoapUI can build requests from that address.

## Operations

| Operation | Send | Get back |
|---|---|---|
| `listStores` | Nothing | The store names |
| `getMonthlyReport` | A store and a month | Sales, returns, units, revenue and a line per product |
| `rankStores` | A month | The stores, highest revenue first |

When there is no report to give, the answer is a SOAP fault with a code, `UNKNOWN_STORE` or `NO_SALES`, and a sentence for people.

## How it works

```
sales-reports.wsdl -> wsimport, during the build -> Java interface, message classes and client

SOAP request -> JAX-WS checks it against the WSDL -> SalesReportsEndpoint -> Reports
sales files  -> SalesFile checks them against sales-file.xsd, at startup  -> Reports
```

Read [the WSDL](src/main/resources/wsdl/sales-reports.wsdl) first. The classes in `com.manoj.reports.api` are not in Git, because Maven writes them from it.

## Design choices

- **The WSDL is written first, and the Java comes from it.** Renaming a Java method cannot change what other programs rely on. If the code stops matching the contract, it does not compile.
- **Messages are checked against the contract.** A month like `February` is refused before my code runs, and the caller is told why.
- **The reports know nothing about SOAP.** `Reports` is plain Java, and `SalesReportsEndpoint` only translates. The same class could sit behind a different kind of API.
- **Expected problems have a code.** A program can act on `NO_SALES` without reading English.
- **XML cannot make the service open other files.** That attack is called XXE. Java's `Validator` accepts the setting that blocks it and then ignores it, so the files go through a parser that obeys it. Tests try the attack on a file and on a message.
- **One bad sales file stops the service from starting.** The error names the file and the line. A report with sales missing would look correct.
- **The version is in the namespace.** A change that breaks old callers would become `v2` next to `v1`.

## Limits

- There is no login or HTTPS, so the service only listens on your own computer.
- Sales are read once, at startup. Start it again to pick up new files.
- All sales are kept in memory, which suits a few stores but not years of history.
- It does not limit how big a request can be.
