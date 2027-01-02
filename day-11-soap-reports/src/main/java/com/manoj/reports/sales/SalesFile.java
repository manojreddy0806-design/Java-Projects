package com.manoj.reports.sales;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.transform.sax.SAXSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.XMLReader;

/** One store's sales, read from XML. */
public record SalesFile(String store, List<Sale> sales) {
    private static final Schema SCHEMA = loadSchema();

    /** Reads every .xml file in a folder. One bad file stops it, because a report with sales missing looks correct. */
    public static Map<String, List<Sale>> readFolder(Path folder) throws IOException {
        List<Path> files;
        try (Stream<Path> found = Files.list(folder)) {
            files = found.filter(file -> file.toString().endsWith(".xml")).sorted().toList();
        }
        Map<String, List<Sale>> stores = new TreeMap<>();
        for (Path file : files) {
            SalesFile read = read(file);
            if (stores.putIfAbsent(read.store(), read.sales()) != null) {
                throw new SalesFileException(file.getFileName() + ": there is already a file for " + read.store());
            }
        }
        if (stores.isEmpty()) throw new SalesFileException("No .xml files in " + folder);
        return stores;
    }

    /** Checks the file against sales-file.xsd first, so parse can trust that every value is there and makes sense. */
    public static SalesFile read(Path file) throws IOException {
        byte[] xml = Files.readAllBytes(file);
        try {
            check(xml);
            return parse(xml);
        } catch (SAXParseException e) {
            throw new SalesFileException("%s line %d: %s".formatted(
                    file.getFileName(), e.getLineNumber(), e.getMessage()));
        } catch (SAXException | XMLStreamException e) {
            throw new SalesFileException(file.getFileName() + ": " + e.getMessage());
        }
    }

    /**
     * A DOCTYPE can make a parser open other files and web addresses, so files that have one are refused.
     * This is set on a parser because Java's own Validator accepts the same setting and then ignores it.
     */
    private static void check(byte[] xml) throws SAXException, IOException {
        try {
            SAXParserFactory factory = SAXParserFactory.newDefaultNSInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            XMLReader parser = factory.newSAXParser().getXMLReader();
            SCHEMA.newValidator().validate(new SAXSource(parser, new InputSource(new ByteArrayInputStream(xml))));
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** StAX hands over one element at a time, so a big file is never built up as a tree in memory. */
    private static SalesFile parse(byte[] xml) throws XMLStreamException {
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        XMLStreamReader reader = factory.createXMLStreamReader(new ByteArrayInputStream(xml));
        String store = null;
        List<Sale> sales = new ArrayList<>();
        while (reader.hasNext()) {
            if (reader.next() != XMLStreamConstants.START_ELEMENT) continue;
            if (reader.getLocalName().equals("sales")) {
                store = text(reader, "store");
            } else {
                sales.add(new Sale(LocalDate.parse(text(reader, "date")), text(reader, "sku"),
                        Integer.parseInt(text(reader, "quantity")), new BigDecimal(text(reader, "unitPrice"))));
            }
        }
        return new SalesFile(store, List.copyOf(sales));
    }

    /** The schema ignores spaces around a value, and runs of them inside it, so this does too. */
    private static String text(XMLStreamReader reader, String attribute) {
        return reader.getAttributeValue(null, attribute).strip().replaceAll("\\s+", " ");
    }

    private static Schema loadSchema() {
        try {
            return SchemaFactory.newDefaultInstance().newSchema(SalesFile.class.getResource("/sales-file.xsd"));
        } catch (SAXException e) {
            throw new IllegalStateException("sales-file.xsd is broken", e);
        }
    }
}
