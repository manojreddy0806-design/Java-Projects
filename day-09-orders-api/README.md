# Orders API

A JSON API that takes orders for a phone store. It checks each order, takes the products out of stock, and follows the order until it is shipped or cancelled. It is built with Spring Boot and keeps everything in PostgreSQL.

**Skills:** Java 17, Spring Boot, REST, Spring Data JPA (repositories, entity graphs, specifications, paging), Hibernate (entities, optimistic and pessimistic locking, statistics), PostgreSQL, Bean Validation, Docker Compose, JUnit 5, MockMvc, Maven

## Run it

You need Docker for the database. The tests use it too, so start it first.

```bash
docker compose up -d --wait
mvn package
java -jar target/orders-api-1.0.0.jar
```

The API is then at http://localhost:8082 with 5 sample products. Place an order from a second terminal:

```bash
curl -i http://localhost:8082/api/orders -H "Content-Type: application/json" -d '{
  "reference": "web-1001",
  "customerName": "Ana Silva",
  "email": "ana@example.com",
  "items": [{"sku": "IP15", "quantity": 1}, {"sku": "CASE", "quantity": 2}]
}'
```

Then pack it, using the `id` from the answer:

```bash
curl -X PUT http://localhost:8082/api/orders/1/status \
  -H "Content-Type: application/json" -d '{"status": "PACKED"}'
```

`docker compose down` stops the database, and `docker compose down -v` also deletes its data. To use another server, set `DB_URL`, `DB_USER` and `DB_PASSWORD`.

## Addresses

| Address | What it does |
|---|---|
| `GET /api/products` | Products, prices and stock |
| `POST /api/orders` | Place an order |
| `GET /api/orders/1` | One order with its lines |
| `GET /api/orders?status=PLACED&email=ana@example.com&page=0&size=20` | Orders, newest first |
| `PUT /api/orders/1/status` | Pack, ship or cancel an order |

An order goes from `PLACED` to `PACKED` to `SHIPPED`. It can be `CANCELLED` until it ships.

## How it works

```
OrderApi -> OrderService -> OrderRepository   -> orders ----< order_lines >---- products
                         -> ProductRepository -> products
```

The controllers turn JSON into Java and back. `OrderService` holds the transactions, and the rules of a single order are in `CustomerOrder`.

## Design choices

- **An order is one transaction.** If one item is out of stock, nothing is saved and no stock is taken.
- **Products are locked while an order is placed.** They are always locked in sku order, so two orders cannot wait for each other. A test sends 40 orders on 8 threads for 10 phones, and exactly 10 succeed.
- **Sending an order twice is safe.** The caller picks a reference. The same order with the same reference gets the first order back, so a retry after a lost connection does not buy two phones.
- **Shipping and cancelling at the same moment cannot both work.** Each order has a version that Hibernate checks when it saves. The slower request gets 409.
- **The number of queries is tested.** A page of orders takes 2 queries and one order takes 1, however many there are. Hibernate can easily run one more per row without anyone noticing.
- **Each line keeps its own price.** Changing a product's price does not change old orders.
- **The tables are written in SQL.** Hibernate only checks that they match the entities, and the app will not start if they do not.
- **Tests use a real PostgreSQL.** They have their own database, so your data is left alone.

## Limits

- There is no login, so the app only listens on your own computer. Anyone who can reach it can read every order.
- `schema.sql` creates tables but cannot change ones that already exist. A growing app would use a migration tool.
- No payment is taken.
