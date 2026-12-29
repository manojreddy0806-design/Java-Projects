# TimeTrack Design

The object design of a time clock and billing app that many companies share, with plain Java code that follows it. Members clock in on projects, managers approve the time, and each client gets one correct invoice for the month.

It starts from what people need, gives each rule to one class, and shows the result in UML class, sequence and state diagrams. A test compares the diagrams with the code, so they cannot quietly drift apart.

**Read the design: [docs/design.md](docs/design.md)**

**Skills:** Object-oriented analysis and design (OOAD), UML class, sequence and state diagrams, Java 17, records, interfaces, reflection, java.time, JUnit 5, Maven

## Run it

```bash
mvn package
java -jar target/timetrack-design-1.0.0.jar
```

It plays a few days at a made-up company, and also tries things that must be refused:

```
Raj bills March too early -> refused: Not approved yet for Harbor Cafe in 2026-03: 1

Invoice from Mill City Web to Harbor Cafe, 2026-03
  Website       3:15 x $80.00    $260.00
  Online menu   1:45 x $65.50    $114.63
  Website       2:00 x $90.00    $180.00
  Total                          $554.63
```

The full output is in [sample-output/demo.txt](sample-output/demo.txt).

## Design choices

- **Each rule lives with the data it needs.** A `TimeEntry` checks its own next step, so no other class can bill time that was never approved.
- **A company creates its own members and projects.** Their constructors are not public, so neither can exist without a company or move to another one.
- **Companies are kept apart by the objects.** Time on another company's project is refused when the entry is made, and every search for entries names a member or a company.
- **Rounding is an interface.** Companies round differently, so each one holds a `RoundingRule`. A new rule is a new class, and nothing that uses it changes.
- **An entry copies the rate when it starts.** Changing a project's price later does not change work already done.
- **An invoice works out its own amounts.** Lines are rounded to cents first and then added, so the total always matches what is printed.
- **The diagrams are text next to the code.** `DiagramTest` uses reflection to compare every class, field, method and link in the class diagrams. It also tries every step in every status against the state diagram.

## Limits

- This is the model only. There is no database, login or web page, and entries are gone when the program ends.
- It is written for one thread at a time.
- A wrong entry cannot be corrected or sent back yet.
- The sequence diagram test checks that each message is a real method with that many arguments. It does not check the order of the messages.
