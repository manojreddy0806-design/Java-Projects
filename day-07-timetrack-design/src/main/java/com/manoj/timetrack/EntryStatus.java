package com.manoj.timetrack;

/** Where a time entry is on its way from the clock to an invoice. */
public enum EntryStatus {
    RUNNING,
    FINISHED,
    APPROVED,
    BILLED
}
