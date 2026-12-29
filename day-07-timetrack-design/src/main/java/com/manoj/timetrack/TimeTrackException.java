package com.manoj.timetrack;

/** A rule of the business was broken. The message is written for the person using the app. */
public class TimeTrackException extends RuntimeException {
    public TimeTrackException(String message) {
        super(message);
    }
}
