package com.manoj.reports.soap;

import com.manoj.reports.api.MonthlyReport;
import com.manoj.reports.api.ProblemCode;
import com.manoj.reports.api.ProductLine;
import com.manoj.reports.api.RankedStore;
import com.manoj.reports.api.ReportException;
import com.manoj.reports.api.ReportProblem;
import com.manoj.reports.api.SalesReports;
import com.manoj.reports.sales.NoReportException;
import com.manoj.reports.sales.Reports;
import com.sun.xml.ws.developer.SchemaValidation;
import jakarta.jws.WebService;
import java.time.YearMonth;
import java.util.List;

/**
 * The SOAP side of the reports. JAX-WS turns XML into these calls and the results back into XML.
 * SchemaValidation compares every message with the WSDL, so a wrong month never gets this far.
 */
@WebService(endpointInterface = "com.manoj.reports.api.SalesReports",
        targetNamespace = "urn:manoj:sales-reports:v1",
        serviceName = "SalesReportsService",
        portName = "SalesReportsPort",
        wsdlLocation = "wsdl/sales-reports.wsdl")
@SchemaValidation
public class SalesReportsEndpoint implements SalesReports {
    private final Reports reports;

    public SalesReportsEndpoint(Reports reports) { this.reports = reports; }

    @Override
    public List<String> listStores() { return reports.stores(); }

    @Override
    public MonthlyReport getMonthlyReport(String store, YearMonth month) throws ReportException {
        try {
            Reports.Month found = reports.month(store, month);
            MonthlyReport report = new MonthlyReport();
            report.setStore(store);
            report.setMonth(month);
            report.setSales(found.sales());
            report.setReturns(found.returns());
            report.setUnits(found.units());
            report.setRevenue(found.revenue());
            found.products().forEach(product -> report.getProduct().add(toXml(product)));
            return report;
        } catch (NoReportException e) {
            throw toFault(e);
        }
    }

    @Override
    public List<RankedStore> rankStores(YearMonth month) throws ReportException {
        try {
            return reports.rank(month).stream().map(SalesReportsEndpoint::toXml).toList();
        } catch (NoReportException e) {
            throw toFault(e);
        }
    }

    private static ProductLine toXml(Reports.Product product) {
        ProductLine line = new ProductLine();
        line.setSku(product.sku());
        line.setUnits(product.units());
        line.setRevenue(product.revenue());
        return line;
    }

    private static RankedStore toXml(Reports.Ranked ranked) {
        RankedStore store = new RankedStore();
        store.setPlace(ranked.place());
        store.setName(ranked.store());
        store.setRevenue(ranked.revenue());
        return store;
    }

    private static ReportException toFault(NoReportException e) {
        ReportProblem problem = new ReportProblem();
        problem.setCode(ProblemCode.valueOf(e.reason().name()));
        problem.setMessage(e.getMessage());
        return new ReportException(e.getMessage(), problem);
    }
}
