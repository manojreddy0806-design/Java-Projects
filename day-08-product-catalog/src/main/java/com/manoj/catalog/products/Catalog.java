package com.manoj.catalog.products;

import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/** What the web pages and the API can do with the catalog. */
@Service
public class Catalog {
    private final ProductStore store;
    private final Pricing pricing;
    private final ApplicationEventPublisher events;

    public Catalog(ProductStore store, Pricing pricing, ApplicationEventPublisher events) {
        this.store = store;
        this.pricing = pricing;
        this.events = events;
    }

    public List<Offer> search(Search search) {
        return store.all().stream()
                .map(pricing::offer)
                .filter(search::matches)
                .sorted(search.sort().order())
                .toList();
    }

    public Offer find(String sku) {
        return pricing.offer(store.find(sku).orElseThrow(() -> new NotFoundException(sku)));
    }

    public Product add(Product product) {
        return publish(store.add(product)).after();
    }

    public Product replace(Product product) {
        return publish(store.replace(product)).after();
    }

    public void remove(String sku) {
        publish(store.remove(sku));
    }

    private ProductChanged publish(ProductChanged change) {
        events.publishEvent(change);
        return change;
    }
}
