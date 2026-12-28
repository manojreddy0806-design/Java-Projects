package com.manoj.repairs;

/** A step the repair rules do not allow. The message is written for the person at the desk. */
public class RepairException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public RepairException(String message) {
        super(message);
    }
}
