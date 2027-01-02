package com.manoj.reports.soap;

import com.manoj.reports.sales.Reports;
import com.sun.net.httpserver.HttpServer;
import jakarta.xml.ws.Endpoint;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Runs the SOAP endpoint on Java's own web server. Only this computer can reach it. */
public class ReportServer implements AutoCloseable {
    private static final String PATH = "/sales-reports";

    private final ExecutorService threads = Executors.newFixedThreadPool(8);
    private final HttpServer server;

    /** Port 0 picks any free port, which the tests use. */
    public ReportServer(Reports reports, int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.setExecutor(threads);
        Endpoint.create(new SalesReportsEndpoint(reports)).publish(server.createContext(PATH));
        server.start();
    }

    public String address() { return "http://localhost:" + server.getAddress().getPort() + PATH; }

    @Override
    public void close() {
        server.stop(0);
        threads.shutdown();
    }
}
