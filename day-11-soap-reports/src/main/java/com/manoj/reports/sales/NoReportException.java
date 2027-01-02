package com.manoj.reports.sales;

/** The question was understood, but there is no report to give. */
public class NoReportException extends Exception {
    public enum Reason { UNKNOWN_STORE, NO_SALES }

    private final Reason reason;

    public NoReportException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() { return reason; }
}
