package com.manoj.repairs;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.apache.catalina.startup.Tomcat;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Starts Tomcat with the built app and uses it over HTTP, the way a browser would. */
class WebAppIT {
    private static Tomcat tomcat;
    private static String site;

    /** One browser with its own cookies. */
    private final HttpClient browser = newBrowser();

    @BeforeAll
    static void startTomcat() throws Exception {
        System.setProperty("repair.db", "jdbc:h2:mem:web;DB_CLOSE_DELAY=-1");
        tomcat = new Tomcat();
        tomcat.setBaseDir("target/tomcat");
        tomcat.setPort(0); // any free port
        tomcat.addWebapp("/repair-desk", new File("target/repair-desk").getAbsolutePath());
        tomcat.getConnector();
        tomcat.start();
        site = "http://localhost:" + tomcat.getConnector().getLocalPort() + "/repair-desk";
    }

    @AfterAll
    static void stopTomcat() throws Exception {
        tomcat.stop();
        tomcat.destroy();
    }

    @Test
    void theFrontPageLeadsToTheTickets() throws Exception {
        HttpResponse<String> page = get("/");
        assertEquals(200, page.statusCode());
        assertEquals("/repair-desk/tickets", page.uri().getPath());
        assertContains(page, "<h1>Repair tickets</h1>");
    }

    @Test
    void takesInAPhoneAndShowsItsTicket() throws Exception {
        HttpResponse<String> ticket = openTicket("José Núñez");

        assertEquals(200, ticket.statusCode());
        assertTrue(ticket.uri().getPath().matches("/repair-desk/tickets/\\d+"), ticket.uri().getPath());
        assertContains(ticket, "is open for José Núñez");
        assertContains(ticket, "$1,089.50");
        assertContains(ticket, "Phone taken in");
        assertContains(get("/tickets?q=" + encode("núñez")), "<td>José Núñez</td>");
    }

    @Test
    void theMessageIsShownOnlyOnce() throws Exception {
        HttpResponse<String> ticket = openTicket("Omar");
        assertContains(ticket, "is open for Omar");
        assertFalse(get(path(ticket)).body().contains("is open for Omar"));
    }

    @Test
    void aWrongFormComesBackWithWhatWasTyped() throws Exception {
        String token = token(get("/tickets/new"));
        HttpResponse<String> page = post("/tickets/new", Map.of("token", token,
                "customer", "Priya", "phone", "12", "device", "Pixel 9", "problem", "No sound", "quote", "free"));

        assertEquals(400, page.statusCode());
        assertContains(page, "value=\"Priya\"");
        assertContains(page, "value=\"free\"");
        assertContains(page, "No sound</textarea>");
        assertContains(page, "Enter a phone number with at least 7 digits");
        assertContains(get("/tickets?q=Priya"), "No tickets found.");
    }

    @Test
    void htmlInANameIsShownAsText() throws Exception {
        String name = "<script>alert('x')</script>\"";
        HttpResponse<String> ticket = openTicket(name);
        HttpResponse<String> list = get("/tickets?q=" + encode(name));
        for (HttpResponse<String> page : List.of(ticket, list)) {
            assertContains(page, "&lt;script&gt;");
            assertFalse(page.body().contains("<script>"), page.body());
        }
    }

    @Test
    void aFormFromAnotherWebsiteIsRefused() throws Exception {
        HttpResponse<String> ticket = openTicket("Ana");
        Map<String, String> move = Map.of("from", "RECEIVED", "to", "CANCELLED");

        assertEquals(403, post(path(ticket), move).statusCode()); // the right browser, but no token
        assertEquals(403, post(path(ticket), with(move, "token", "guess")).statusCode());
        String othersToken = token(send(newBrowser(), HttpRequest.newBuilder(uri("/tickets/new")).build()));
        assertEquals(403, post(path(ticket), with(move, "token", othersToken)).statusCode());

        assertContains(get(path(ticket)), "class=\"status RECEIVED\"");
    }

    @Test
    void movesATicketAndWarnsWhoeverIsLate() throws Exception {
        HttpResponse<String> ticket = openTicket("Chloe");
        Map<String, String> repair = Map.of("token", token(ticket),
                "from", "RECEIVED", "to", "REPAIRING", "note", "Screen ordered");

        HttpResponse<String> moved = post(path(ticket), repair);
        assertEquals(200, moved.statusCode());
        assertContains(moved, "is now: Being repaired");
        assertContains(moved, "Screen ordered");
        assertContains(moved, "value=\"READY\"");

        // The same old page is sent again, as if a second person still had it open.
        HttpResponse<String> late = post(path(ticket), repair);
        assertEquals(409, late.statusCode());
        assertContains(late, "Someone else has already moved this ticket");
        assertContains(late, "class=\"status REPAIRING\"");
    }

    @Test
    void aFinishedTicketHasNoButtons() throws Exception {
        HttpResponse<String> ticket = openTicket("Dev");
        HttpResponse<String> cancelled = post(path(ticket), Map.of("token", token(ticket),
                "from", "RECEIVED", "to", "CANCELLED"));
        assertContains(cancelled, "Returned unrepaired");
        assertFalse(cancelled.body().contains("name=\"to\""), cancelled.body());
    }

    @Test
    void errorsUseTheAppsOwnPage() throws Exception {
        String token = token(get("/tickets/new"));
        for (String path : new String[] {"/tickets/999999", "/tickets/abc", "/tickets/99999999999", "/nothing"}) {
            HttpResponse<String> page = get(path);
            assertEquals(404, page.statusCode(), path);
            assertContains(page, "That did not work");
            assertFalse(page.body().contains("Apache Tomcat"), path);
        }
        assertEquals(400, get("/tickets?status=LOST").statusCode());
        assertEquals(400, post(path(openTicket("Eve")), Map.of("token", token, "from", "RECEIVED", "to", "LOST"))
                .statusCode());
    }

    @Test
    void theJspsCannotBeOpenedDirectly() throws Exception {
        assertEquals(404, get("/WEB-INF/views/list.jsp").statusCode());
    }

    @Test
    void pagesAreSentWithSafeHeaders() throws Exception {
        HttpResponse<String> page = send(newBrowser(), HttpRequest.newBuilder(uri("/tickets")).build());
        assertEquals("no-store", page.headers().firstValue("Cache-Control").orElse(""));
        assertTrue(page.headers().firstValue("Content-Security-Policy").orElse("").contains("default-src 'self'"));
        assertTrue(page.headers().firstValue("Set-Cookie").orElse("").contains("HttpOnly"));
        assertFalse(page.body().contains("jsessionid"), page.body());
    }

    private HttpResponse<String> openTicket(String customer) throws Exception {
        return post("/tickets/new", Map.of("token", token(get("/tickets/new")), "customer", customer,
                "phone", "978-555-0142", "device", "iPhone 15", "problem", "Cracked screen", "quote", "1089.5"));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return send(browser, HttpRequest.newBuilder(uri(path)).build());
    }

    private HttpResponse<String> post(String path, Map<String, String> fields) throws Exception {
        String body = fields.entrySet().stream()
                .map(field -> field.getKey() + "=" + encode(field.getValue()))
                .collect(Collectors.joining("&"));
        return send(browser, HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    private static HttpResponse<String> send(HttpClient client, HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static HttpClient newBrowser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager())
                .followRedirects(HttpClient.Redirect.NORMAL).build();
    }

    private static URI uri(String path) {
        return URI.create(site + path);
    }

    /** The page's path inside the app. */
    private static String path(HttpResponse<String> page) {
        return page.uri().getPath().substring("/repair-desk".length());
    }

    private static String token(HttpResponse<String> page) {
        Matcher matcher = Pattern.compile("name=\"token\" value=\"([^\"]+)\"").matcher(page.body());
        assertTrue(matcher.find(), "no form token on the page: " + page.body());
        return matcher.group(1);
    }

    private static Map<String, String> with(Map<String, String> fields, String name, String value) {
        Map<String, String> copy = new HashMap<>(fields);
        copy.put(name, value);
        return copy;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static void assertContains(HttpResponse<String> page, String text) {
        assertTrue(page.body().contains(text), "expected \"" + text + "\" in: " + page.body());
    }
}
