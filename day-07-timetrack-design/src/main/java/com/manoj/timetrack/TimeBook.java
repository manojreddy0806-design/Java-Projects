package com.manoj.timetrack;

import java.util.List;
import java.util.Optional;

/** Where time entries are kept. Every question names a member or a company, so none can cross companies. */
public interface TimeBook {
    void add(TimeEntry entry);

    /** The entry this member is clocked in on, if there is one. */
    Optional<TimeEntry> running(Member member);

    /** All time of one company, in the order it was added. */
    List<TimeEntry> entriesOf(Company company);
}
