package com.manoj.timetrack;

/** Someone who works at one company. Only Company.hire creates one. */
public class Member {
    private final Company company;
    private final String name;
    private final Role role;

    Member(Company company, String name, Role role) {
        this.company = company;
        this.name = name;
        this.role = role;
    }

    /** True only for a manager of this same company, never for a manager of another one. */
    public boolean manages(Company other) {
        return role == Role.MANAGER && company == other;
    }

    public Company company() {
        return company;
    }

    public String name() {
        return name;
    }

    public Role role() {
        return role;
    }
}
