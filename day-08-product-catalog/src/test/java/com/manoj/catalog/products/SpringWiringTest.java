package com.manoj.catalog.products;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.MapPropertySource;

/** Starts the Spring container without the web part and checks what it builds. */
class SpringWiringTest {
    private static final Product PHONE =
            new Product("IP15", "iPhone 15", Category.PHONES, new BigDecimal("699.00"), false, 0);

    @TempDir
    Path dir;

    /** Replaces the real clock with Monday March 2, 2026. */
    static class Monday {
        @Bean
        @Primary
        Clock monday() {
            return Clock.fixed(Instant.parse("2026-03-02T09:30:00Z"), ZoneOffset.UTC);
        }
    }

    /** Not a @Component, so only the test that names it gets it. */
    static class PhoneWeekRule implements PriceRule {
        @Override
        public Optional<Deal> dealFor(Product product, LocalDate day) {
            return Optional.of(new Deal("Phone week", new BigDecimal("500.00")));
        }
    }

    @Test
    void aNewPriceRuleOnlyHasToBeABean() {
        try (var spring = start("", PhoneWeekRule.class)) {
            Catalog catalog = spring.getBean(Catalog.class);
            catalog.add(PHONE);
            assertEquals("Phone week", catalog.find("IP15").deal());
        }
    }

    @Test
    void demoProductsComeOnlyWithTheDemoProfile() {
        try (var spring = start("")) {
            assertTrue(spring.getBean(ProductStore.class).all().isEmpty());
        }
        try (var spring = start("demo")) {
            assertEquals(8, spring.getBean(ProductStore.class).all().size());
            spring.getBean(Catalog.class).remove("IP15");
        }
        // The next start finds a catalog that is not empty and leaves it alone.
        try (var spring = start("demo")) {
            assertEquals(7, spring.getBean(ProductStore.class).all().size());
        }
    }

    @Test
    void everyChangeReachesTheChangeLogAsAnEvent() throws Exception {
        try (var spring = start("")) {
            Catalog catalog = spring.getBean(Catalog.class);
            Product saved = catalog.add(PHONE);
            catalog.replace(new Product("IP15", "iPhone 15", Category.PHONES,
                    new BigDecimal("649.00"), false, saved.version()));
            assertThrows(ConflictException.class, () -> catalog.replace(saved)); // refused, so not logged
            catalog.remove("IP15");
        }
        assertEquals(List.of(
                "2026-03-02 09:30:00 IP15 added at 699.00",
                "2026-03-02 09:30:00 IP15 price 699.00 -> 649.00",
                "2026-03-02 09:30:00 IP15 removed"), Files.readAllLines(dir.resolve("changes.log")));
    }

    @Test
    void aBrokenChangeLogDoesNotStopTheChange() throws Exception {
        Files.createDirectory(dir.resolve("changes.log")); // a folder cannot be written to
        try (var spring = start("")) {
            Catalog catalog = spring.getBean(Catalog.class);
            assertEquals(1, catalog.add(PHONE).version());
            assertEquals(PHONE.price(), catalog.find("IP15").priceToday());
        }
    }

    private AnnotationConfigApplicationContext start(String profile, Class<?>... extra) {
        var spring = new AnnotationConfigApplicationContext();
        spring.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("test", Map.of("catalog.dir", dir.toString())));
        if (!profile.isEmpty()) spring.getEnvironment().setActiveProfiles(profile);
        spring.register(AppConfig.class, Monday.class);
        if (extra.length > 0) spring.register(extra);
        spring.refresh();
        return spring;
    }
}
