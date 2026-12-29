package com.manoj.timetrack;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Keeps docs/design.md true: every diagram in it is read and checked against the compiled classes. */
class DiagramTest {
    private static final Set<String> NOT_DRAWN = Set.of("App", "TimeTrackException");
    private static final Set<String> FROM_JAVA = Set.of("equals", "hashCode", "toString", "values", "valueOf");
    private static final Pattern ARROW = Pattern.compile(
            "(\\w+)(?: \"[^\"]+\")? (\\*--|o--|-->|\\.\\.>|\\.\\.\\|>)(?: \"([^\"]+)\")? (\\w+)(?: : (\\w+)(?:, (\\w+))?)?");

    /** Both sides become lines such as "Company has many Member members", so a failure shows what is missing. */
    @Test
    void classDiagramsMatchTheCode() throws Exception {
        Set<String> drawn = new TreeSet<>();
        for (List<String> diagram : diagrams("classDiagram")) readClassDiagram(diagram, drawn);

        Set<String> written = new TreeSet<>();
        for (Class<?> type : allClasses()) describe(type, written);

        assertEquals(String.join("\n", written), String.join("\n", drawn));
    }

    /** Checks that every message is a real method, or constructor, taking that many arguments. */
    @Test
    void sequenceDiagramsOnlyUseRealMethods() throws Exception {
        int checked = 0;
        for (List<String> diagram : diagrams("sequenceDiagram")) {
            Map<String, Class<?>> participants = new HashMap<>();
            for (MatchResult m : find("participant (\\w+) as (\\w+)", diagram)) {
                participants.put(m.group(1), Class.forName("com.manoj.timetrack." + m.group(2)));
            }
            for (MatchResult m : find("\\w+->>(\\w+): (.*)", diagram)) {
                Matcher call = Pattern.compile("(\\w+)\\((.*)\\)").matcher(m.group(2));
                assertTrue(call.matches(), "Not a method call: " + m.group());
                int arguments = call.group(2).isEmpty() ? 0 : call.group(2).split(",").length;
                Class<?> receiver = participants.get(m.group(1));
                assertNotNull(receiver, "Unknown participant: " + m.group());
                boolean exists = call.group(1).equals("new")
                        ? Arrays.stream(receiver.getDeclaredConstructors())
                                .anyMatch(c -> c.getParameterCount() == arguments)
                        : Arrays.stream(receiver.getDeclaredMethods())
                                .anyMatch(d -> d.getName().equals(call.group(1)) && d.getParameterCount() == arguments);
                assertTrue(exists, receiver.getSimpleName() + " has no " + call.group());
                checked++;
            }
        }
        assertTrue(checked > 0, "No messages were found");
    }

    /** Tries every action in every status. Exactly the steps that are drawn may work. */
    @Test
    void timeEntriesOnlyTakeTheStepsThatAreDrawn() throws Exception {
        Set<String> drawn = new TreeSet<>();
        for (List<String> diagram : diagrams("stateDiagram-v2")) {
            find("(\\w+) --> (\\w+) : (\\w+)", diagram)
                    .forEach(m -> drawn.add(m.group(1) + " " + m.group(3) + " " + m.group(2)));
        }

        Set<String> allowed = new TreeSet<>();
        for (EntryStatus from : EntryStatus.values()) {
            for (String action : List.of("finish", "approve", "markBilled")) {
                TimeEntry entry = entryIn(from);
                try {
                    act(entry, action);
                    allowed.add(from + " " + action + " " + entry.status());
                } catch (TimeTrackException e) {
                    assertEquals(from, entry.status(), "A refused step must change nothing");
                }
            }
        }
        assertEquals(drawn, allowed);
    }

    private static TimeEntry entryIn(EntryStatus status) {
        Company company = new Company("Mill City Web", ZoneOffset.UTC, new RoundUp(15));
        Member ana = company.hire("Ana", Role.EMPLOYEE);
        Project website = company.startProject("Website", "Harbor Cafe", Money.of("80"));
        TimeEntry entry = new TimeEntry(ana, website, Instant.EPOCH);
        List<String> steps = List.of("finish", "approve", "markBilled");
        steps.subList(0, status.ordinal()).forEach(step -> act(entry, step));
        assertEquals(status, entry.status());
        return entry;
    }

    private static void act(TimeEntry entry, String action) {
        switch (action) {
            case "finish" -> entry.finish(Instant.EPOCH.plusSeconds(60));
            case "approve" -> entry.approve(entry.project().company().hire("Raj", Role.MANAGER));
            case "markBilled" -> entry.markBilled();
            default -> fail("Unknown action " + action);
        }
    }

    // ---- What the code says ----

    private static void describe(Class<?> type, Set<String> lines) {
        String name = type.getSimpleName();
        lines.add("class " + name + (type.isInterface() ? " interface" : type.isEnum() ? " enumeration" : ""));
        for (Class<?> parent : type.getInterfaces()) lines.add(name + " implements " + parent.getSimpleName());
        if (type.isEnum()) {
            for (Object constant : type.getEnumConstants()) lines.add(name + " value " + constant);
            return;
        }
        Set<String> fields = new TreeSet<>();
        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            fields.add(field.getName());
            boolean many = field.getGenericType() instanceof ParameterizedType;
            Type target = many
                    ? ((ParameterizedType) field.getGenericType()).getActualTypeArguments()[0]
                    : field.getType();
            boolean ours = ((Class<?>) target).getPackage() == Company.class.getPackage();
            lines.add(ours
                    ? name + " has " + (many ? "many " : "one ") + text(target) + " " + field.getName()
                    : name + " field " + sign(field.getModifiers()) + text(field.getGenericType()) + " " + field.getName());
        }
        for (Method method : type.getDeclaredMethods()) {
            boolean getter = method.getParameterCount() == 0 && fields.contains(method.getName());
            if (getter || method.isSynthetic() || Modifier.isPrivate(method.getModifiers())
                    || FROM_JAVA.contains(method.getName())) continue;
            String parameters = Arrays.stream(method.getGenericParameterTypes())
                    .map(DiagramTest::text)
                    .collect(Collectors.joining(", "));
            lines.add(name + " method " + sign(method.getModifiers()) + method.getName() + "(" + parameters + ")"
                    + (Modifier.isStatic(method.getModifiers()) ? "$" : "") + " " + text(method.getGenericReturnType()));
        }
    }

    private static String sign(int modifiers) {
        return Modifier.isPublic(modifiers) ? "+" : Modifier.isPrivate(modifiers) ? "-" : "~";
    }

    /** Writes generics the way Mermaid does: List~TimeEntry~. */
    private static String text(Type type) {
        return type.getTypeName().replaceAll("[\\w.]+\\.", "").replace('<', '~').replace('>', '~');
    }

    private static List<Class<?>> allClasses() throws Exception {
        Path folder = Path.of(Company.class.getResource("Company.class").toURI()).getParent();
        List<Class<?>> classes = new ArrayList<>();
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.toList()) {
                String name = file.getFileName().toString().replace(".class", "");
                if (!name.contains("$") && !NOT_DRAWN.contains(name)) {
                    classes.add(Class.forName("com.manoj.timetrack." + name));
                }
            }
        }
        return classes;
    }

    // ---- What the drawings say ----

    private static void readClassDiagram(List<String> diagram, Set<String> lines) throws Exception {
        String current = null;
        String kind = "";
        for (String line : diagram) {
            Matcher arrow = ARROW.matcher(line);
            if (line.equals("}")) {
                lines.add("class " + current + kind);
                current = null;
                kind = "";
            } else if (line.startsWith("class ")) {
                current = line.split(" ")[1];
            } else if (line.startsWith("<<")) {
                kind = " " + line.replaceAll("[<>]", "");
            } else if (current != null) {
                String member = line.contains("(") ? " method " : line.startsWith("-") ? " field " : " value ";
                lines.add(current + member + line);
            } else if (arrow.matches()) {
                readArrow(arrow, lines);
            } else {
                assertTrue(line.startsWith("direction "), "Could not read this line: " + line);
            }
        }
    }

    private static void readArrow(Matcher arrow, Set<String> lines) throws Exception {
        String from = arrow.group(1);
        String to = arrow.group(4);
        switch (arrow.group(2)) {
            case "..|>" -> lines.add(from + " implements " + to);
            case "..>" -> assertTrue(
                    Arrays.stream(Class.forName("com.manoj.timetrack." + from).getDeclaredMethods())
                            .anyMatch(m -> m.getReturnType().getSimpleName().equals(to)),
                    from + " has no method that gives " + to);
            default -> {
                lines.add(from + " has " + (arrow.group(3).endsWith("*") ? "many " : "one ") + to + " " + arrow.group(5));
                // A second name is the way back, from the part to its owner.
                if (arrow.group(6) != null) lines.add(to + " has one " + from + " " + arrow.group(6));
            }
        }
    }

    /** The lines of every Mermaid drawing of one kind in the design document. */
    private static List<List<String>> diagrams(String kind) throws IOException {
        String document = Files.readString(Path.of("docs", "design.md"));
        List<List<String>> found = Pattern.compile("```mermaid\\R" + kind + "\\R(.*?)```", Pattern.DOTALL)
                .matcher(document).results()
                .map(m -> m.group(1).lines().map(String::strip).filter(l -> !l.isEmpty()).toList())
                .toList();
        assertFalse(found.isEmpty(), "No " + kind + " in the design document");
        return found;
    }

    private static List<MatchResult> find(String pattern, List<String> diagram) {
        return Pattern.compile(pattern).matcher(String.join("\n", diagram)).results().toList();
    }
}
