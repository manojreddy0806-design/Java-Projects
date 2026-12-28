package com.manoj.repairs;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** The list of tickets, with a search box and a status filter. */
@WebServlet("/tickets")
public class TicketListServlet extends DeskServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String text = request.getParameter("q") == null ? "" : request.getParameter("q").strip();
        String filter = request.getParameter("status") == null ? "OPEN" : request.getParameter("status");
        List<Status> statuses = Arrays.stream(Status.values())
                .filter(s -> filter.equals("ALL") || filter.equals("OPEN") && s.isOpen() || filter.equals(s.name()))
                .toList();
        if (statuses.isEmpty()) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "There is no such status");
            return;
        }
        try {
            Map<Status, Integer> counts = desk().counts();
            List<Ticket> tickets = desk().search(statuses, text);
            request.setAttribute("counts", counts);
            request.setAttribute("openCount",
                    counts.keySet().stream().filter(Status::isOpen).mapToInt(counts::get).sum());
            request.setAttribute("tickets", tickets);
            request.setAttribute("full", tickets.size() == RepairDesk.LIST_LIMIT);
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        request.setAttribute("text", text);
        request.setAttribute("filter", filter);
        show("list.jsp", request, response);
    }
}
