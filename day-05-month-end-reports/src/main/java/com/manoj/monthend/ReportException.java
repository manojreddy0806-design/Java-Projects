package com.manoj.monthend;

/** A month-end rule was broken, such as changing a month that is already closed. */
public class ReportException extends RuntimeException {
    public ReportException(String message) { super(message); }
}
