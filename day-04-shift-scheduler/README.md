# Shift Scheduler

A command line tool that plans a week of shifts for a phone store. It reads who can work and which shifts need cover, gives each shift to someone who is allowed to take it, and writes a message for every employee and the manager. When nobody can take a shift, it says why for each person.

**Skills:** Java 17, JUnit 5, Mockito, Lombok, dependency injection by hand, java.time, streams, Maven

## Run it

```bash
mvn package
java -jar target/shift-scheduler-1.0.0.jar preview sample-data 2026-03-02
```

`preview` only shows the plan. `publish` also writes the messages as text files, for a week that has not started yet. Give it a coming Monday:

```bash
java -jar target/shift-scheduler-1.0.0.jar publish sample-data <yyyy-mm-dd> outbox
```

The end of the sample plan looks like this:

```
Open shifts: 1
Sun 8 Mar 22:00-02:00    SUN-STOCKTAKE
  Ana: not available
  Ben: needs 10 hours of rest around SUN-CLOSE
  Chloe: needs 10 hours of rest around SUN-OPEN
  Dev: not available
```

The exit code is 1 if someone's message could not be written, and 2 if the input is wrong.

## The rules

- People only work on the days they are available. A night shift counts as the day it starts.
- Nobody works two shifts at once, or has less than 10 hours between shifts.
- Nobody goes over their own weekly hours.

## How it works

```
staff.csv, shifts.csv -> ScheduleSource -> ShiftPlanner -> Notifier -> outbox/<week>/<name>.txt
                         \________________ ScheduleService ________________/
```

## Design choices

- **The planner only calculates.** It reads no files and sends nothing, so its tests need no mocks. One test plans 500 random weeks and checks that no rule is broken.
- **Files, messages and today's date are passed in.** `ScheduleSource` and `Notifier` are interfaces, and the date comes from a `Clock`. Tests swap in Mockito mocks and a fixed date.
- **Mockito is used where the calls are what matters.** Those tests check that everyone is told once, the manager is told last, one failed message does not stop the rest, and a preview tells nobody.
- **The hardest shifts are filled first.** Those are the ones with the fewest people available. After that, each shift goes to whoever has the fewest hours.
- **Lombok where it saves real code.** It writes the builders, getters and constructors. Small types with no builder are plain Java records.
- **A bad line stops the run.** A plan made from half the staff would look right and be wrong.

## Limits

- It never goes back to change an earlier choice, so it can leave a shift open that a different arrangement would fill.
- Each week is planned alone. It does not check rest between a Sunday night and the next Monday morning.
- Messages are files, not emails. An email sender would be another `Notifier`.
