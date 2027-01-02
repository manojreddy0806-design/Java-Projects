package com.manoj.reports.sales;

/** A sales file cannot be used. The message names the file, and the line when it is known. */
public class SalesFileException extends RuntimeException {
    public SalesFileException(String message) { super(message); }
}
