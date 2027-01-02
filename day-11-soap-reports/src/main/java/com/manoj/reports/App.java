package com.manoj.reports;

import com.manoj.reports.api.MonthlyReport;
import com.manoj.reports.api.ProductLine;
import com.manoj.reports.api.RankedStore;
import com.manoj.reports.api.ReportException;
import com.manoj.reports.api.SalesReports;
import com.manoj.reports.sales.Reports;
import com.manoj.reports.sales.SalesFile;
import com.manoj.reports.sales.SalesFileException;
import com.manoj.reports.soap.ReportClient;
import com.manoj.reports.soap.ReportServer;
import jakarta.xml.ws.WebServiceException;
import java.io.IOException;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.YearMonth;

/** Starts the service, or asks a running one for a report. */
public class App {
    private static final int PORT = 8084;
    private static final String USAGE = """
            Usage: java -jar target/soap-reports-1.0.0.jar <command>
              serve <folder>            start the service with the sales files in a folder
              stores                    list the stores
              report <store> <yyyy-mm>  show one store's month
              rank <yyyy-mm>            compare the stores in a month""";

    public static void main(String[] args) {
        try {
            if (args.length == 2 && args[0].equals("serve")) {
                ReportServer server = new ReportServer(new Reports(SalesFile.readFolder(Path.of(args[1]))), PORT);
                System.out.println("The contract is at " + server.address() + "?wsdl");
            } else {
                System.out.println(ask(ReportClient.connect("http://localhost:" + PORT + "/sales-reports"), args));
            }
        } catch (ReportException | SalesFileException | IllegalArgumentException | DateTimeException e) {
            System.err.println(e.getMessage());
            System.exit(2);
        } catch (WebServiceException | IOException e) {
            System.err.println("It did not work: " + e.getMessage());
            System.exit(1);
        }
    }

    static String ask(SalesReports reports, String... args) throws ReportException {
        String command = args.length == 0 ? "" : args[0];
        if (command.equals("stores") && args.length == 1) return String.join("\n", reports.listStores());
        if (command.equals("report") && args.length == 3) {
            return format(reports.getMonthlyReport(args[1], YearMonth.parse(args[2])));
        }
        if (command.equals("rank") && args.length == 2) {
            StringBuilder out = new StringBuilder("%-6s %-12s %12s".formatted("Place", "Store", "Revenue"));
            for (RankedStore store : reports.rankStores(YearMonth.parse(args[1]))) {
                out.append("\n%-6d %-12s %12s".formatted(store.getPlace(), store.getName(), store.getRevenue()));
            }
            return out.toString();
        }
        throw new IllegalArgumentException(USAGE);
    }

    private static String format(MonthlyReport report) {
        StringBuilder out = new StringBuilder("%s, %s\n".formatted(report.getStore(), report.getMonth()));
        out.append("\n%-12s %8d".formatted("Sales", report.getSales()));
        out.append("\n%-12s %8d".formatted("Returns", report.getReturns()));
        out.append("\n%-12s %8d %12s\n".formatted("Total", report.getUnits(), report.getRevenue()));
        out.append("\n%-12s %8s %12s".formatted("Product", "Units", "Revenue"));
        for (ProductLine line : report.getProduct()) {
            out.append("\n%-12s %8d %12s".formatted(line.getSku(), line.getUnits(), line.getRevenue()));
        }
        return out.toString();
    }
}
