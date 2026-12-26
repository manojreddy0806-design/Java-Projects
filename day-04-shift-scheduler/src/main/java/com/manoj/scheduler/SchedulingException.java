package com.manoj.scheduler;

/** A problem the person running the app can fix, such as a bad line in a file. */
public class SchedulingException extends RuntimeException {
    public SchedulingException(String message) { super(message); }
}
