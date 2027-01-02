package com.manoj.reports.soap;

import com.manoj.reports.api.SalesReports;
import com.manoj.reports.api.SalesReportsService;
import jakarta.xml.ws.BindingProvider;
import java.util.Map;

/** Gives back an object that looks local, where every method call is a SOAP request. */
public class ReportClient {
    private static final int TIMEOUT_MILLIS = 10_000;

    public static SalesReports connect(String address) {
        SalesReportsService service =
                new SalesReportsService(ReportClient.class.getResource("/wsdl/sales-reports.wsdl"));
        SalesReports reports = service.getSalesReportsPort();
        Map<String, Object> settings = ((BindingProvider) reports).getRequestContext();
        settings.put(BindingProvider.ENDPOINT_ADDRESS_PROPERTY, address);
        // Without these, a server that never answers would keep the caller waiting forever.
        settings.put("com.sun.xml.ws.connect.timeout", TIMEOUT_MILLIS);
        settings.put("com.sun.xml.ws.request.timeout", TIMEOUT_MILLIS);
        return reports;
    }
}
