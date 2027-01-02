package com.manoj.reports.soap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.manoj.reports.api.MonthlyReport;
import com.manoj.reports.api.ProblemCode;
import com.manoj.reports.api.ReportException;
import com.manoj.reports.api.SalesReports;
import com.manoj.reports.sales.Reports;
import com.manoj.reports.sales.SalesFile;
import jakarta.xml.ws.soap.SOAPFaultException;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/** Starts the real service and calls it over HTTP, with the generated client and with plain XML. */
@Timeout(60)
class SalesReportsServiceTest {
    private static final YearMonth FEBRUARY = YearMonth.of(2026, 2);

    private static ReportServer server;
    private static SalesReports client;

    @BeforeAll
    static void start() throws IOException {
        server = new ReportServer(new Reports(SalesFile.readFolder(Path.of("sample-data"))), 0);
        client = ReportClient.connect(server.address());
    }

    @AfterAll
    static void stop() { server.close(); }

    @Test
    void listsTheStores() {
        assertEquals(List.of("Boston", "Lowell", "Nashua"), client.listStores());
    }

    @Test
    void sendsAMonthlyReport() throws Exception {
        MonthlyReport report = client.getMonthlyReport("Lowell", FEBRUARY);
        assertEquals("Lowell", report.getStore());
        assertEquals(FEBRUARY, report.getMonth());
        assertEquals(5, report.getSales());
        assertEquals(1, report.getReturns());
        assertEquals(10, report.getUnits());
        assertEquals(new BigDecimal("3218.42"), report.getRevenue());
        assertEquals(List.of("IP15", "PX8", "CHARGER", "CASE"),
                report.getProduct().stream().map(product -> product.getSku()).toList());
    }

    @Test
    void ranksTheStores() throws Exception {
        assertEquals(List.of("1 Lowell 3218.42", "2 Boston 2218.98", "3 Nashua 0.00"),
                client.rankStores(FEBRUARY).stream()
                        .map(store -> store.getPlace() + " " + store.getName() + " " + store.getRevenue()).toList());
    }

    @Test
    void aFaultCarriesACodeThatProgramsCanRead() {
        ReportException unknown =
                assertThrows(ReportException.class, () -> client.getMonthlyReport("Salem", FEBRUARY));
        assertEquals(ProblemCode.UNKNOWN_STORE, unknown.getFaultInfo().getCode());
        assertEquals("Unknown store: Salem", unknown.getMessage());

        ReportException empty =
                assertThrows(ReportException.class, () -> client.rankStores(YearMonth.of(2020, 1)));
        assertEquals(ProblemCode.NO_SALES, empty.getFaultInfo().getCode());
    }

    @Test
    void refusesAStoreNameTheContractDoesNotAllow() {
        SOAPFaultException fault =
                assertThrows(SOAPFaultException.class, () -> client.getMonthlyReport("x".repeat(41), FEBRUARY));
        assertEquals("Client", fault.getFault().getFaultCodeAsName().getLocalName());
    }

    /** The caller is told what was wrong with the message, but nothing about the code inside the service. */
    @Test
    void refusesAMonthTheContractDoesNotAllow() throws Exception {
        for (String month : List.of("February", "2026-13", "2026-02Z", "")) {
            HttpResponse<String> answer = send(request("monthly-report").replace("2026-02", month));
            assertEquals(500, answer.statusCode(), month); // SOAP 1.1 uses 500 for every fault
            assertTrue(answer.body().contains(":Client</faultcode>"), answer.body());
            assertFalse(answer.body().contains("com.sun."), answer.body());
        }
    }

    @Test
    void theWsdlItServesIsTheContractWithItsOwnAddress() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(server.address() + "?wsdl")).build();
        String wsdl = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).body();
        assertTrue(wsdl.contains(server.address() + "\""), wsdl);
        assertTrue(wsdl.contains("[0-9]{4}-[0-9]{2}"), wsdl); // only the handwritten contract has this
    }

    /** The file holds the name of a real store, so a parser that opened it would send back that store's report. */
    @Test
    void neverOpensAFileNamedInAMessage(@TempDir Path folder) throws Exception {
        Path file = Files.writeString(folder.resolve("store.txt"), "Lowell");
        String attack = request("monthly-report")
                .replace("<soap:Envelope", "<!DOCTYPE x [<!ENTITY store SYSTEM \"" + file.toUri() + "\">]>\n<soap:Envelope")
                .replace("Lowell", "&store;");
        HttpResponse<String> answer = send(attack);
        assertTrue(answer.statusCode() >= 400, answer.body());
        assertFalse(answer.body().contains("Lowell"), answer.body());
        assertTrue(send(request("monthly-report")).body().contains("3218.42")); // and it still works afterwards
    }

    @Test
    void answersManyCallersAtOnce() throws Exception {
        ExecutorService callers = Executors.newFixedThreadPool(8);
        try {
            List<Future<String>> answers = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                String store = i % 2 == 0 ? "Lowell" : "Boston";
                answers.add(callers.submit(() -> {
                    MonthlyReport report = ReportClient.connect(server.address()).getMonthlyReport(store, FEBRUARY);
                    return report.getStore() + " " + report.getRevenue();
                }));
            }
            for (int i = 0; i < answers.size(); i++) {
                assertEquals(i % 2 == 0 ? "Lowell 3218.42" : "Boston 2218.98", answers.get(i).get());
            }
        } finally {
            callers.shutdownNow();
        }
    }

    private static String request(String name) throws IOException {
        return Files.readString(Path.of("sample-requests", name + ".xml"));
    }

    private static HttpResponse<String> send(String xml) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(server.address()))
                .header("Content-Type", "text/xml; charset=utf-8")
                .header("SOAPAction", "\"\"")
                .POST(HttpRequest.BodyPublishers.ofString(xml)).build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }
}
