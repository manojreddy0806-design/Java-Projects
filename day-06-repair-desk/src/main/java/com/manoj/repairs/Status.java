package com.manoj.repairs;

import java.util.List;

/** Where a repair is, and where it may go next. */
public enum Status {
    RECEIVED("Received"),
    REPAIRING("Being repaired"),
    READY("Ready to collect"),
    COLLECTED("Collected"),
    CANCELLED("Returned unrepaired");

    private final String label;

    Status(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** The page draws one button for each of these. */
    public List<Status> next() {
        return switch (this) {
            case RECEIVED -> List.of(REPAIRING, CANCELLED);
            case REPAIRING -> List.of(READY, CANCELLED);
            case READY -> List.of(COLLECTED, REPAIRING); // back to the bench if the final check fails
            case COLLECTED, CANCELLED -> List.of();
        };
    }

    /** Open means the phone is still in the store. */
    public boolean isOpen() {
        return !next().isEmpty();
    }
}
