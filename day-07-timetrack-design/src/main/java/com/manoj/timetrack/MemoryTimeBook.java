package com.manoj.timetrack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Keeps the entries in a list, which is enough for the demo and the tests. */
public class MemoryTimeBook implements TimeBook {
    private final List<TimeEntry> entries = new ArrayList<>();

    @Override
    public void add(TimeEntry entry) {
        entries.add(entry);
    }

    @Override
    public Optional<TimeEntry> running(Member member) {
        return entries.stream()
                .filter(e -> e.member() == member && e.status() == EntryStatus.RUNNING)
                .findFirst();
    }

    @Override
    public List<TimeEntry> entriesOf(Company company) {
        return entries.stream().filter(e -> e.project().company() == company).toList();
    }
}
