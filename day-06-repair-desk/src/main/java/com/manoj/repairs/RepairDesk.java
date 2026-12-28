package com.manoj.repairs;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.sql.DataSource;

/** The repair tickets and their rules. It knows nothing about web pages, so it can be tested without Tomcat. */
public class RepairDesk {
    static final int LIST_LIMIT = 100;

    private final DataSource dataSource;
    private final Clock clock;

    public RepairDesk(DataSource dataSource, Clock clock) {
        this.dataSource = dataSource;
        this.clock = clock;
    }

    public void createTables() throws SQLException, IOException {
        try (InputStream script = RepairDesk.class.getResourceAsStream("/schema.sql");
             Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(new String(script.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /** Saves a new ticket and the first line of its history together. Returns the ticket number. */
    public int open(TicketForm form) throws SQLException {
        if (!form.errors().isEmpty()) throw new RepairException("The form has mistakes: " + form.errors());
        return inTransaction(connection -> {
            int id;
            try (PreparedStatement insert = connection.prepareStatement("""
                    INSERT INTO tickets (customer, phone, device, problem, quote, status, opened_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?)""", Statement.RETURN_GENERATED_KEYS)) {
                insert.setString(1, form.customer());
                insert.setString(2, form.phone());
                insert.setString(3, form.device());
                insert.setString(4, form.problem());
                insert.setBigDecimal(5, form.quoteAmount());
                insert.setString(6, Status.RECEIVED.name());
                insert.setObject(7, now());
                insert.executeUpdate();
                try (ResultSet keys = insert.getGeneratedKeys()) {
                    keys.next();
                    id = keys.getInt("id");
                }
            }
            addToHistory(connection, id, Status.RECEIVED, "Phone taken in");
            return id;
        });
    }

    /**
     * Moves a ticket on. The caller says which status it saw, so when two people press a button on
     * the same ticket, the second one is told instead of undoing the first.
     */
    public void move(int id, Status from, Status to, String note) throws SQLException {
        if (!from.next().contains(to)) {
            throw new RepairException("A ticket cannot go from \"" + from.label() + "\" to \"" + to.label() + "\"");
        }
        inTransaction(connection -> {
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE tickets SET status = ? WHERE id = ? AND status = ?")) {
                update.setString(1, to.name());
                update.setInt(2, id);
                update.setString(3, from.name());
                if (update.executeUpdate() == 0) {
                    throw new RepairException("Someone else has already moved this ticket. Check it and try again");
                }
            }
            addToHistory(connection, id, to, note);
            return null;
        });
    }

    public Optional<Ticket> find(int id) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement("SELECT * FROM tickets WHERE id = ?")) {
            select.setInt(1, id);
            return readTickets(select).stream().findFirst();
        }
    }

    /**
     * Tickets with one of these statuses whose customer, phone or device contains the text. The
     * longest wait comes first, and at most LIST_LIMIT are returned.
     */
    public List<Ticket> search(Collection<Status> statuses, String text) throws SQLException {
        if (statuses.isEmpty()) return List.of();
        // Only question marks are added to the SQL. The values still go in as parameters.
        String marks = String.join(", ", Collections.nCopies(statuses.size(), "?"));
        // LOCATE and not LIKE, so a % or _ in the text is an ordinary character.
        String sql = "SELECT * FROM tickets WHERE status IN (" + marks + ")"
                + " AND (LOCATE(LOWER(?), LOWER(customer)) > 0"
                + " OR LOCATE(LOWER(?), LOWER(device)) > 0"
                + " OR LOCATE(?, phone) > 0)"
                + " ORDER BY id LIMIT " + LIST_LIMIT;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(sql)) {
            int position = 1;
            for (Status status : statuses) select.setString(position++, status.name());
            for (int i = 0; i < 3; i++) select.setString(position++, text);
            return readTickets(select);
        }
    }

    /** How many tickets have each status, including the ones with none. */
    public Map<Status, Integer> counts() throws SQLException {
        Map<Status, Integer> counts = new EnumMap<>(Status.class);
        for (Status status : Status.values()) counts.put(status, 0);
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(
                     "SELECT status, COUNT(*) FROM tickets GROUP BY status");
             ResultSet rows = select.executeQuery()) {
            while (rows.next()) counts.put(Status.valueOf(rows.getString(1)), rows.getInt(2));
        }
        return counts;
    }

    /** Oldest first. */
    public List<StatusChange> history(int id) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(
                     "SELECT status, note, changed_at FROM status_changes WHERE ticket_id = ? ORDER BY id")) {
            select.setInt(1, id);
            List<StatusChange> history = new ArrayList<>();
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) {
                    history.add(new StatusChange(Status.valueOf(rows.getString("status")), rows.getString("note"),
                            rows.getObject("changed_at", LocalDateTime.class)));
                }
            }
            return history;
        }
    }

    private void addToHistory(Connection connection, int id, Status status, String note) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO status_changes (ticket_id, status, note, changed_at) VALUES (?, ?, ?, ?)")) {
            insert.setInt(1, id);
            insert.setString(2, status.name());
            insert.setString(3, note);
            insert.setObject(4, now());
            insert.executeUpdate();
        }
    }

    private static List<Ticket> readTickets(PreparedStatement select) throws SQLException {
        List<Ticket> tickets = new ArrayList<>();
        try (ResultSet rows = select.executeQuery()) {
            while (rows.next()) {
                tickets.add(new Ticket(rows.getInt("id"), rows.getString("customer"), rows.getString("phone"),
                        rows.getString("device"), rows.getString("problem"), rows.getBigDecimal("quote"),
                        Status.valueOf(rows.getString("status")), rows.getObject("opened_at", LocalDateTime.class)));
            }
        }
        return tickets;
    }

    private interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    /** Everything inside is saved, or none of it is. */
    private <T> T inTransaction(Work<T> work) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true); // the pool hands this connection to someone else next
            }
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
