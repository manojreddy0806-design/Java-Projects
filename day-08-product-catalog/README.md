# Product Catalog

A product catalog for a phone store. Shoppers look through it on web pages and see today's price with any deal. Staff add products and change prices through a JSON API. It uses Spring without Spring Boot, so every part of the setup is in the code and can be read.

**Skills:** Java 17, Spring Core (dependency injection, profiles, properties, events), Spring MVC (controllers, REST, interceptors, validation, error handling), Thymeleaf, Jackson, MockMvc, Tomcat, Docker Compose, JUnit 5, Maven

## Run it

```bash
mvn verify
export CATALOG_STAFF_KEY=choose-your-own
docker compose up -d --wait
```

Then open http://localhost:8081/product-catalog. It starts with 8 sample products. `docker compose down` stops it and keeps your changes, and `docker compose down -v` also deletes them.

Lower a price as staff, using the version you last read:

```bash
curl -X PUT http://localhost:8081/product-catalog/api/products/IP15 \
  -H "X-Staff-Key: $CATALOG_STAFF_KEY" -H "Content-Type: application/json" \
  -d '{"sku":"IP15","name":"iPhone 15","category":"PHONES","price":649.00,"clearance":false,"version":1}'
```

`mvn verify` needs no Docker or Tomcat. Without Docker, copy `target/product-catalog.war` into the `webapps` folder of your own Tomcat 10.1. It then keeps its files in a `product-catalog` folder in your home folder, and starts empty unless `SPRING_PROFILES_ACTIVE` is `demo`.

## Addresses

| Address | What it does |
|---|---|
| `GET /products?q=case&category=cases&max=30&sort=price-low` | Search page |
| `GET /products/IP15` | Page for one product |
| `GET /api/products`, `GET /api/products/IP15` | The same as JSON |
| `POST /api/products` | Add a product |
| `PUT /api/products/IP15` | Change a product |
| `DELETE /api/products/IP15` | Remove a product |

## How it works

```
page or API controller -> Catalog -> ProductStore -> catalog.json
                             |
                             +-> Pricing -> every PriceRule
                             |
                             +-> ProductChanged event -> ChangeLog -> changes.log
```

`AppConfig` sets up the catalog and `WebConfig` sets up the web part. `WebApp` starts both when Tomcat starts, so there is no `web.xml`.

## Design choices

- **A new deal is one new class.** `Pricing` asks Spring for every `PriceRule` there is. Writing another one with `@Component` on it is enough, and a test proves it.
- **Deals are never added together.** The customer gets the lowest price, and a rule that would raise the price is ignored.
- **The catalog does not know about the change log.** It publishes an event after a change is saved, and the log listens. If the log cannot be written, the change still counts.
- **The second person does not overwrite the first.** Every product has a version. A change made from an old version is refused with 409. A test does this with 8 threads.
- **A change is saved before anyone sees it.** The file is written next to the old one and swapped in, so a crash cannot leave half a catalog.
- **The clock is a bean.** The tests choose the day, so weekend deals are tested on any day of the week.
- **Pages and API share the rules but not the errors.** The API answers with JSON and lists every wrong field at once. The pages show an error page.

## Limits

- The staff key is one shared key, not a login. Use the app behind HTTPS if it leaves your own computer.
- The catalog is one file kept in memory, which suits one store and one Tomcat. Several servers would need a database.
