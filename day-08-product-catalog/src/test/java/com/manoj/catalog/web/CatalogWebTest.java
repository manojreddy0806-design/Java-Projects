package com.manoj.catalog.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.manoj.catalog.products.AppConfig;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Sends requests through the real Spring MVC setup, without a web server. The demo products are loaded. */
@SpringJUnitWebConfig({AppConfig.class, WebConfig.class, CatalogWebTest.Monday.class})
@ActiveProfiles("demo")
class CatalogWebTest {
    private static final String KEY = "key-for-tests";

    @TempDir
    static Path dir;

    /** Replaces the real clock with Monday March 2, 2026, so there is no weekend deal. */
    static class Monday {
        @Bean
        @Primary
        Clock monday() {
            return Clock.fixed(Instant.parse("2026-03-02T09:30:00Z"), ZoneOffset.UTC);
        }
    }

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry settings) {
        settings.add("catalog.dir", () -> dir.toString());
        settings.add("catalog.staff-key", () -> KEY);
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp(WebApplicationContext spring) {
        mvc = MockMvcBuilders.webAppContextSetup(spring).build();
    }

    @Test
    void listPageShowsOnlyWhatMatches() throws Exception {
        mvc.perform(get("/products").param("category", "phones").param("max", "600"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString(">Pixel 9</a>")))
                .andExpect(content().string(containsString(">Galaxy S24</a>"))) // $649.00, but $454.30 on clearance
                .andExpect(content().string(not(containsString(">iPhone 15</a>"))))
                .andExpect(content().string(not(containsString("Car charger"))))
                .andExpect(content().string(containsString("selected=\"selected\">Phones</option>")));
    }

    @Test
    void searchFormWorksWithEveryFieldLeftEmpty() throws Exception {
        mvc.perform(get("/products").param("q", "").param("category", "").param("max", "").param("sort", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Pixel 9")));
        mvc.perform(get("/products").param("q", "nothing like this"))
                .andExpect(content().string(containsString("No products match.")));
    }

    @Test
    void productPageShowsTheDealAndTheRegularPrice() throws Exception {
        mvc.perform(get("/products/SM-S24"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>$454.30</strong>")))
                .andExpect(content().string(containsString("<s>$649.00</s>")))
                .andExpect(content().string(containsString("Clearance, 30% off")));
    }

    @Test
    void pageErrorsAreWebPages() throws Exception {
        mvc.perform(get("/products/NOPE"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("There is no product NOPE.")));
        mvc.perform(get("/products").param("max", "cheap"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("The value for max does not work here.")));
        mvc.perform(get("/no-such-page"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("There is no such page.")));
    }

    @Test
    void apiSortsByTodaysPrice() throws Exception {
        mvc.perform(get("/api/products").param("category", "phones").param("sort", "price-low"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].product.sku").value("SM-S24"))
                .andExpect(jsonPath("$[0].priceToday").value(454.30))
                .andExpect(jsonPath("$[2].product.sku").value("IP15"));
    }

    @Test
    void staffAddChangeAndRemoveAProduct() throws Exception {
        mvc.perform(staff(post("/api/products"), json("TAB-1", "Tablet", "299.5", 0)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/products/TAB-1"))
                .andExpect(jsonPath("$.version").value(1));
        mvc.perform(staff(post("/api/products"), json("TAB-1", "Tablet", "299.50", 0)))
                .andExpect(status().isConflict());

        mvc.perform(staff(put("/api/products/TAB-1"), json("TAB-1", "Tablet", "279.00", 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2));
        // A second person still has version 1 on the screen.
        mvc.perform(staff(put("/api/products/TAB-1"), json("TAB-1", "Tablet", "199.00", 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "Product TAB-1 is now at version 2, not 1. Read it again before changing it"));
        mvc.perform(staff(put("/api/products/OTHER"), json("TAB-1", "Tablet", "199.00", 2)))
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/products/TAB-1").header("X-Staff-Key", KEY)).andExpect(status().isNoContent());
        mvc.perform(get("/api/products/TAB-1"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("There is no product TAB-1"));
    }

    @Test
    void apiNamesEveryWrongFieldAtOnce() throws Exception {
        mvc.perform(staff(post("/api/products"), json("bad sku", " ", "-5", 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(3))
                .andExpect(jsonPath("$.errors.sku").value("must be 3 to 20 capital letters, digits or dashes"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.price").exists());
        mvc.perform(staff(post("/api/products"), "{not json")).andExpect(status().isBadRequest());
    }

    @Test
    void changesNeedTheStaffKey() throws Exception {
        mvc.perform(delete("/api/products/IP15"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Send the staff key in X-Staff-Key"));
        mvc.perform(delete("/api/products/IP15").header("X-Staff-Key", "wrong"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/products/IP15")).andExpect(status().isOk());
    }

    @Test
    void namesAreShownAsTextAndNotRunAsHtml() throws Exception {
        mvc.perform(staff(post("/api/products"), json("ODD-1", "<b>Cable</b>", "5.00", 0)))
                .andExpect(status().isCreated());
        mvc.perform(get("/products/ODD-1"))
                .andExpect(content().string(containsString("&lt;b&gt;Cable&lt;/b&gt;")))
                .andExpect(content().string(not(containsString("<b>Cable</b>"))));
    }

    @Test
    void styleSheetIsServed() throws Exception {
        mvc.perform(get("/static/styles.css")).andExpect(status().isOk());
    }

    private static MockHttpServletRequestBuilder staff(MockHttpServletRequestBuilder request, String body) {
        return request.header("X-Staff-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String json(String sku, String name, String price, int version) {
        return """
                {"sku": "%s", "name": "%s", "category": "AUDIO", "price": %s, "clearance": false, "version": %d}
                """.formatted(sku, name, price, version);
    }
}
