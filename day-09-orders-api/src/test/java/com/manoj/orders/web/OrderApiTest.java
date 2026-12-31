package com.manoj.orders.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.manoj.orders.TestStore;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Sends requests through the whole app, down to a real PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderApiTest {
    private static final String PHONE = "{\"sku\":\"IP15\",\"quantity\":1}";
    private static final String TWO_CASES = "{\"sku\":\"CASE\",\"quantity\":2}";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate sql;
    private TestStore store;

    @BeforeEach
    void setUp() {
        store = new TestStore(sql);
        store.reset();
    }

    @Test
    void placesAnOrderAndTakesTheStock() throws Exception {
        place("web-1", "Ana@Example.com", PHONE, TWO_CASES)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/orders/1"))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.total").value(738.98))
                .andExpect(jsonPath("$.lines.length()").value(2));
        assertEquals(9, store.stock("IP15"));
        assertEquals(98, store.stock("CASE"));

        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[2].sku").value("IP15"))
                .andExpect(jsonPath("$[2].stock").value(9));
    }

    @Test
    void sendingTheSameOrderAgainReturnsTheFirstOne() throws Exception {
        place("web-1", "ana@example.com", PHONE).andExpect(status().isCreated());
        place("web-1", "ana@example.com", PHONE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
        assertEquals(9, store.stock("IP15"));

        place("web-1", "ana@example.com", TWO_CASES)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Reference web-1 belongs to a different order"));
        assertEquals(100, store.stock("CASE"));
    }

    @Test
    void oneMissingItemStopsTheWholeOrder() throws Exception {
        place("web-1", "ana@example.com", TWO_CASES, "{\"sku\":\"CHARGER\",\"quantity\":3}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Only 2 of CHARGER left, not 3"));
        place("web-2", "ana@example.com", TWO_CASES, "{\"sku\":\"NOPE\",\"quantity\":1}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("There is no product NOPE"));
        assertEquals(100, store.stock("CASE"));
        assertEquals(0, store.count("orders"));
        assertEquals(0, store.count("order_lines"));
    }

    @Test
    void addsUpItemsWithTheSameSku() throws Exception {
        place("web-1", "ana@example.com", TWO_CASES, TWO_CASES)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lines.length()").value(1))
                .andExpect(jsonPath("$.lines[0].quantity").value(4));
    }

    @Test
    void anOrderKeepsThePriceItWasPlacedAt() throws Exception {
        place("web-1", "ana@example.com", PHONE).andExpect(status().isCreated());
        sql.update("UPDATE products SET price = 599.00 WHERE sku = 'IP15'");
        mvc.perform(get("/api/orders/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(699.0))
                .andExpect(jsonPath("$.lines[0].name").value("iPhone 15"))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(699.0));
    }

    @Test
    void namesEveryWrongFieldAtOnce() throws Exception {
        place("not a reference", "nobody", "{\"sku\":\"IP15\",\"quantity\":0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(3))
                .andExpect(jsonPath("$.errors.reference").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors['items[0].quantity']").exists());
        place("web-1", "ana@example.com").andExpect(status().isBadRequest());
        place("web-1", "ana@example.com", "null").andExpect(status().isBadRequest());
        place("web-1", "ana@example.com", "{\"sku\":\"IP15\",\"quantity\":1.5}").andExpect(status().isBadRequest());
        assertEquals(0, store.count("orders"));
    }

    @Test
    void cancellingPutsTheStockBackOnce() throws Exception {
        place("web-1", "ana@example.com", PHONE, TWO_CASES).andExpect(status().isCreated());
        changeStatus(1, "PACKED").andExpect(status().isOk());
        changeStatus(1, "CANCELLED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        changeStatus(1, "CANCELLED")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Order 1 is CANCELLED and cannot become CANCELLED"));
        assertEquals(10, store.stock("IP15"));
        assertEquals(100, store.stock("CASE"));
        mvc.perform(get("/api/orders/1")).andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void listsTheNewestFirstOneFilteredPageAtATime() throws Exception {
        place("web-1", "ana@example.com", PHONE);
        place("web-2", "ben@example.com", PHONE);
        place("web-3", "ana@example.com", PHONE);
        place("web-4", "ana@example.com", PHONE);
        changeStatus(4, "PACKED");

        mvc.perform(get("/api/orders").param("email", "ANA@example.com").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(4))
                .andExpect(jsonPath("$.content[1].id").value(3))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));
        mvc.perform(get("/api/orders").param("email", "ana@example.com").param("status", "PLACED"))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(3));
        mvc.perform(get("/api/orders")).andExpect(jsonPath("$.content.length()").value(4));
    }

    @Test
    void refusesAddressesThatMakeNoSense() throws Exception {
        mvc.perform(get("/api/orders/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("There is no order 99"));
        mvc.perform(get("/api/orders/abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/orders").param("status", "LOST")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/orders").param("size", "1000")).andExpect(status().isBadRequest());
        changeStatus(99, "PACKED").andExpect(status().isNotFound());
    }

    /** Hibernate would happily run one query per order here. This fails if it ever starts to. */
    @Test
    void needsFewQueriesHoweverManyOrdersThereAre(@Autowired EntityManagerFactory hibernate) throws Exception {
        for (int i = 1; i <= 8; i++) {
            place("web-" + i, "ana@example.com", PHONE, TWO_CASES).andExpect(status().isCreated());
        }
        Statistics statistics = hibernate.unwrap(SessionFactory.class).getStatistics();

        statistics.clear();
        mvc.perform(get("/api/orders").param("size", "5")).andExpect(jsonPath("$.content.length()").value(5));
        assertEquals(2, statistics.getPrepareStatementCount(), "one for the page and one for the total");

        statistics.clear();
        mvc.perform(get("/api/orders/1")).andExpect(jsonPath("$.lines.length()").value(2));
        assertEquals(1, statistics.getPrepareStatementCount(), "the order, its lines and products in one join");
    }

    private ResultActions place(String reference, String email, String... items) throws Exception {
        return mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"reference":"%s","customerName":"Ana Silva","email":"%s","items":[%s]}
                """.formatted(reference, email, String.join(",", items))));
    }

    private ResultActions changeStatus(long id, String status) throws Exception {
        return mvc.perform(put("/api/orders/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\"}"));
    }
}
