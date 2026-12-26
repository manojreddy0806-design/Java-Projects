package com.manoj.scheduler;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** Where staff and shifts come from. */
public interface ScheduleSource {
    List<Employee> employees() throws IOException;

    /** The shifts to fill in the week that starts on this Monday. */
    List<Shift> shifts(LocalDate weekStart) throws IOException;
}
