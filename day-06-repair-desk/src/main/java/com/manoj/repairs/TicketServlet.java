package com.manoj.repairs;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

/** One ticket, at /tickets/12. GET shows it, POST moves it to its next status. */
@WebServlet("/tickets/*")
public class TicketServlet extends DeskServlet {
    private static final long serialVersionUID = 1L;
    private static final int NOTE_LIMIT = 500;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            Optional<Ticket> ticket = findTicket(request);
            if (ticket.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "There is no such ticket");
                return;
            }
            showTicket(ticket.get(), request, response);
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            Optional<Ticket> ticket = findTicket(request);
            if (ticket.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "There is no such ticket");
                return;
            }
            int id = ticket.get().id();
            Optional<Status> from = status(request.getParameter("from"));
            Optional<Status> to = status(request.getParameter("to"));
            String note = request.getParameter("note") == null ? "" : request.getParameter("note").strip();
            if (from.isEmpty() || to.isEmpty() || note.length() > NOTE_LIMIT) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "That change could not be read");
                return;
            }
            try {
                desk().move(id, from.get(), to.get(), note);
            } catch (RepairException e) {
                // Read the ticket again, so the page shows what it looks like now.
                request.setAttribute("problem", e.getMessage());
                request.setAttribute("note", note);
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                showTicket(desk().find(id).orElseThrow(), request, response);
                return;
            }
            done("Ticket " + id + " is now: " + to.get().label(), id, request, response);
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void showTicket(Ticket ticket, HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        request.setAttribute("ticket", ticket);
        request.setAttribute("history", desk().history(ticket.id()));
        show("ticket.jsp", request, response);
    }

    /** The path after /tickets, which is /12 for ticket 12. */
    private Optional<Ticket> findTicket(HttpServletRequest request) throws SQLException {
        String path = request.getPathInfo();
        if (path == null || !path.matches("/[0-9]{1,9}")) return Optional.empty();
        return desk().find(Integer.parseInt(path.substring(1)));
    }

    private static Optional<Status> status(String name) {
        try {
            return name == null ? Optional.empty() : Optional.of(Status.valueOf(name));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
