package com.manoj.timetrack;

/** Work for one client at an hourly rate. Only Company.startProject creates one. */
public class Project {
    private final Company company;
    private final String name;
    private final String client;
    private Money hourlyRate;

    Project(Company company, String name, String client, Money hourlyRate) {
        this.company = company;
        this.name = name;
        this.client = client;
        this.hourlyRate = hourlyRate;
    }

    /** Only counts for time that starts from now on. Each entry keeps the rate it started with. */
    public void changeRate(Money newRate) {
        hourlyRate = newRate;
    }

    public Company company() {
        return company;
    }

    public String name() {
        return name;
    }

    public String client() {
        return client;
    }

    public Money hourlyRate() {
        return hourlyRate;
    }
}
