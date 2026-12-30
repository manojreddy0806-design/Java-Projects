package com.manoj.catalog.products;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/** Fills an empty catalog with sample products. Spring only creates this bean when the demo profile is on. */
@Component
@Profile("demo")
class DemoProducts implements InitializingBean {
    private final ProductStore store;
    private final Resource file;

    DemoProducts(ProductStore store, @Value("classpath:demo-products.json") Resource file) {
        this.store = store;
        this.file = file;
    }

    @Override
    public void afterPropertiesSet() throws IOException {
        if (!store.all().isEmpty()) return;
        try (InputStream in = file.getInputStream()) {
            for (Product product : new ObjectMapper().readValue(in, Product[].class)) store.add(product);
        }
    }
}
