package com.manoj.timetrack;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * One customer of TimeTrack. It creates its own members and projects, so neither can exist without a
 * company or move to another one.
 */
public class Company {
    private final String name;
    private final ZoneId zone;
    private final RoundingRule rounding;
    private final List<Member> members = new ArrayList<>();
    private final List<Project> projects = new ArrayList<>();

    public Company(String name, ZoneId zone, RoundingRule rounding) {
        this.name = name;
        this.zone = zone;
        this.rounding = rounding;
    }

    public Member hire(String memberName, Role role) {
        if (members.stream().anyMatch(m -> m.name().equalsIgnoreCase(memberName))) {
            throw new TimeTrackException(name + " already has a member called " + memberName);
        }
        Member member = new Member(this, memberName, role);
        members.add(member);
        return member;
    }

    public Project startProject(String projectName, String client, Money hourlyRate) {
        if (projects.stream().anyMatch(p -> p.name().equalsIgnoreCase(projectName))) {
            throw new TimeTrackException(name + " already has a project called " + projectName);
        }
        Project project = new Project(this, projectName, client, hourlyRate);
        projects.add(project);
        return project;
    }

    public String name() {
        return name;
    }

    public ZoneId zone() {
        return zone;
    }

    public RoundingRule rounding() {
        return rounding;
    }

    /** A copy, so people can only be added through hire. */
    public List<Member> members() {
        return List.copyOf(members);
    }

    public List<Project> projects() {
        return List.copyOf(projects);
    }
}
