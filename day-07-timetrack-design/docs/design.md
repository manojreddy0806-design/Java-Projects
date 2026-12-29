# TimeTrack design

The path from what people need, to the objects that do it, to how those objects work together. The diagrams are written in Mermaid, so GitHub draws them from the text below.

`DiagramTest` reads this file and compares it with the compiled code. A class, field, method or link that is only in one of the two fails the build.

## 1. What people need

| Who | Wants to | Rules |
|---|---|---|
| Any member | Clock in and out on a project | One running entry at a time, and only on their own company's projects |
| Manager | Approve finished time | Never their own, and never another company's |
| Manager | Bill a client for a month | Only when all of that client's time in the month is approved, and never twice |
| Manager | Change a project's rate | Time already started keeps its old rate |
| Company | Decide how time is rounded | Each company picks its own rule |

## 2. Who is responsible for what

The nouns above became classes, and each rule went to the class that holds the facts needed to check it.

| Class | Knows | Decides |
|---|---|---|
| `Company` | Its members, projects, time zone and rounding rule | Whether a name is already taken |
| `Member` | Their company and role | Whether they manage a given company |
| `Project` | Its client and hourly rate | |
| `TimeEntry` | Who, what, when, and the rate at the start | Whether its next step is allowed, and which month it belongs to |
| `RoundingRule` | | How worked time becomes billed time |
| `TimeBook` | All time entries | |
| `TimeClock` | | Whether someone can clock in or out |
| `Billing` | | Whether a month is ready to bill |
| `Invoice`, `InvoiceLine` | What was billed | Their own amounts |

## 3. Class diagrams

`+` is public, `~` is only for this package and `-` is private. A filled diamond means the part cannot exist without its owner. A line with two names can be followed both ways: a company has `members`, and each member has a `company`. An empty box is drawn in full in another diagram. Simple getters, the exception class and the demo (`App`) are left out.

### Companies, people and projects

```mermaid
classDiagram
    direction TB
    class Company {
        -String name
        -ZoneId zone
        +hire(String, Role) Member
        +startProject(String, String, Money) Project
    }
    class Member {
        -String name
        +manages(Company) boolean
    }
    class Project {
        -String name
        -String client
        +changeRate(Money) void
    }
    class Role {
        <<enumeration>>
        EMPLOYEE
        MANAGER
    }
    class RoundingRule {
        <<interface>>
        +round(Duration) Duration
    }
    class RoundUp {
        -int minutes
        +round(Duration) Duration
    }
    class RoundNearest {
        -int minutes
        +round(Duration) Duration
    }
    Company "1" *-- "0..*" Member : members, company
    Company "1" *-- "0..*" Project : projects, company
    Company --> "1" RoundingRule : rounding
    Member --> "1" Role : role
    Project --> "1" Money : hourlyRate
    RoundUp ..|> RoundingRule
    RoundNearest ..|> RoundingRule
```

### A time entry

```mermaid
classDiagram
    direction LR
    class TimeEntry {
        -Instant start
        -Instant end
        ~finish(Instant) void
        +approve(Member) void
        ~markBilled() void
        +billableTime() Duration
        +month() YearMonth
    }
    class EntryStatus {
        <<enumeration>>
        RUNNING
        FINISHED
        APPROVED
        BILLED
    }
    class Money {
        -BigDecimal amount
        +of(String)$ Money
        +plus(Money) Money
        +forTime(Duration) Money
    }
    TimeEntry --> "1" Member : member
    TimeEntry --> "0..1" Member : approvedBy
    TimeEntry --> "1" Project : project
    TimeEntry --> "1" Money : rate
    TimeEntry --> "1" EntryStatus : status
```

### The clock and the bill

```mermaid
classDiagram
    direction LR
    class TimeClock {
        -InstantSource time
        +clockIn(Member, Project) TimeEntry
        +clockOut(Member) TimeEntry
    }
    class Billing {
        +invoice(Member, String, YearMonth) Invoice
    }
    class TimeBook {
        <<interface>>
        +add(TimeEntry) void
        +running(Member) Optional~TimeEntry~
        +entriesOf(Company) List~TimeEntry~
    }
    class MemoryTimeBook {
        +add(TimeEntry) void
        +running(Member) Optional~TimeEntry~
        +entriesOf(Company) List~TimeEntry~
    }
    class Invoice {
        -String client
        -YearMonth month
        +total() Money
    }
    class InvoiceLine {
        -Duration time
        +amount() Money
    }
    TimeClock --> "1" TimeBook : book
    Billing --> "1" TimeBook : book
    MemoryTimeBook ..|> TimeBook
    MemoryTimeBook o-- "0..*" TimeEntry : entries
    Billing ..> Invoice : creates
    Invoice *-- "0..*" InvoiceLine : lines
    Invoice --> "1" Company : company
    InvoiceLine --> "1" Project : project
    InvoiceLine --> "1" Money : rate
```

## 4. Sequence diagrams

### Clocking in and out

```mermaid
sequenceDiagram
    actor ana as Ana
    participant clock as TimeClock
    participant book as TimeBook
    ana->>clock: clockIn(ana, website)
    clock->>book: running(ana)
    alt already clocked in
        book-->>clock: the running entry
        clock-->>ana: refused
    else free to start
        book-->>clock: empty
        create participant entry as TimeEntry
        clock->>entry: new(ana, website, now)
        Note over entry: Checks the company and copies the rate
        clock->>book: add(entry)
        clock-->>ana: the entry, RUNNING
    end
    ana->>clock: clockOut(ana)
    clock->>book: running(ana)
    book-->>clock: the running entry
    clock->>entry: finish(now)
    clock-->>ana: the entry, FINISHED
```

### Approving and billing a month

```mermaid
sequenceDiagram
    actor raj as Raj, a manager
    participant billing as Billing
    participant book as TimeBook
    participant entry as TimeEntry
    participant rule as RoundingRule
    loop every finished entry
        raj->>entry: approve(raj)
    end
    raj->>billing: invoice(raj, client, month)
    billing->>book: entriesOf(company)
    book-->>billing: all time of the company
    Note over billing: Keeps this client, this month, not billed yet
    alt nothing left, or some of it is not approved
        billing-->>raj: refused, nothing changed
    else ready
        loop every entry
            billing->>entry: billableTime()
            entry->>rule: round(worked)
            rule-->>entry: rounded time
            entry-->>billing: rounded time
        end
        create participant bill as Invoice
        billing->>bill: new(company, client, month, lines)
        loop every entry
            billing->>entry: markBilled()
        end
        billing-->>raj: the invoice
    end
```

## 5. The life of a time entry

There is no way back and no way to skip a step. The test tries every action in every status, and only the arrows below may work.

```mermaid
stateDiagram-v2
    [*] --> RUNNING
    RUNNING --> FINISHED : finish
    FINISHED --> APPROVED : approve
    APPROVED --> BILLED : markBilled
    BILLED --> [*]
```
