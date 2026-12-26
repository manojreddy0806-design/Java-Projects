package com.manoj.scheduler;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;

/** Command line front end for the shift scheduler. */
public class App {
    private static final String USAGE = """
            Usage: java -jar target/shift-scheduler-1.0.0.jar <command>
              preview <folder> <monday>           show the plan for a week, e.g. preview sample-data 2026-03-02
              publish <folder> <monday> <outbox>  plan the week and write a message for each person""";

    public static void main(String[] args) {
        try {
            System.exit(run(args, Clock.systemDefaultZone()));
        } catch (SchedulingException | DateTimeException e) {
            System.err.println(e.getMessage());
            System.exit(2);
        } catch (IOException e) {
            System.err.println("File error: " + e);
            System.exit(2);
        }
    }

    /** Returns the exit code: 0 when all went well, 1 when someone could not be told about their shifts. */
    static int run(String[] args, Clock clock) throws IOException {
        String command = args.length == 0 ? "" : args[0];
        if (command.equals("preview") && args.length == 3) {
            System.out.print(ScheduleText.table(service(args[1], "outbox", clock).preview(LocalDate.parse(args[2]))));
            return 0;
        }
        if (command.equals("publish") && args.length == 4) {
            ScheduleService.Published result = service(args[1], args[3], clock).publish(LocalDate.parse(args[2]));
            System.out.print(ScheduleText.forManager(result.schedule(), result.notReached()));
            return result.notReached().isEmpty() ? 0 : 1;
        }
        throw new SchedulingException(USAGE);
    }

    private static ScheduleService service(String folder, String outbox, Clock clock) {
        return new ScheduleService(new CsvScheduleSource(Path.of(folder)), new ShiftPlanner(),
                new OutboxNotifier(Path.of(outbox)), clock);
    }
}
