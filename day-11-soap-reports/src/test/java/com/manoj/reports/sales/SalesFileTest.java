package com.manoj.reports.sales;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SalesFileTest {
    private static final String SALE =
            "\n<sale id=\"%s\" date=\"%s\" sku=\"CASE\" quantity=\"%s\" unitPrice=\"%s\"/>";

    @TempDir
    Path folder;

    @Test
    void readsSalesAndReturns() throws Exception {
        Path file = write("a.xml", "Lowell",
                SALE.formatted("1", "2026-02-03", "2", "19.99") + SALE.formatted("2", "2026-02-04", "-1", "19.99"));
        assertEquals(new SalesFile("Lowell", List.of(
                new Sale(LocalDate.of(2026, 2, 3), "CASE", 2, new BigDecimal("19.99")),
                new Sale(LocalDate.of(2026, 2, 4), "CASE", -1, new BigDecimal("19.99")))), SalesFile.read(file));
    }

    @Test
    void readsAFolder() throws Exception {
        write("a.xml", "Lowell", "");
        write("b.xml", "Boston", "");
        Files.writeString(folder.resolve("notes.txt"), "not a sales file");
        assertEquals(Set.of("Boston", "Lowell"), SalesFile.readFolder(folder).keySet());
    }

    @Test
    void saysWhichLineIsWrong() throws Exception {
        String good = SALE.formatted("1", "2026-02-03", "2", "19.99");
        assertRefused("a.xml line 3", good + SALE.formatted("2", "2026-02-30", "1", "19.99"));
        assertRefused("a.xml line 3", good + SALE.formatted("2", "2026-02-03", "0", "19.99"));
        assertRefused("a.xml line 3", good + SALE.formatted("2", "2026-02-03", "1", "19.999"));
        assertRefused("a.xml line 3", good + SALE.formatted("1", "2026-02-04", "1", "5.00")); // the id again
        assertRefused("a.xml line 2", "\n<refund/>");
    }

    @Test
    void refusesASecondFileForAStore() throws Exception {
        write("a.xml", "Lowell", "");
        write("b.xml", "Lowell", "");
        assertEquals("b.xml: there is already a file for Lowell",
                assertThrows(SalesFileException.class, () -> SalesFile.readFolder(folder)).getMessage());
    }

    @Test
    void refusesAnEmptyFolder() {
        assertThrows(SalesFileException.class, () -> SalesFile.readFolder(folder));
    }

    /** The file it points to does not exist, so trying to open it would fail in a different way. */
    @Test
    void neverOpensAFileNamedByADoctype() throws Exception {
        Path file = write("a.xml", "Lowell", "");
        Files.writeString(file, "<!DOCTYPE sales SYSTEM \"missing.dtd\">\n" + Files.readString(file));
        String message = assertThrows(SalesFileException.class, () -> SalesFile.read(file)).getMessage();
        assertTrue(message.contains("DOCTYPE is disallowed"), message);
    }

    private void assertRefused(String start, String sales) throws IOException {
        Path file = write("a.xml", "Lowell", sales);
        String message = assertThrows(SalesFileException.class, () -> SalesFile.read(file)).getMessage();
        assertTrue(message.startsWith(start), message);
    }

    private Path write(String name, String store, String sales) throws IOException {
        return Files.writeString(folder.resolve(name),
                "<sales xmlns=\"urn:manoj:sales-file:v1\" store=\"" + store + "\">" + sales + "\n</sales>");
    }
}
