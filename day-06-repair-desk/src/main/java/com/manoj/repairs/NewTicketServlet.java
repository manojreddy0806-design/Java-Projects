package com.manoj.repairs;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

/** GET shows the empty form, POST saves it. */
@WebServlet("/tickets/new")
public class NewTicketServlet extends DeskServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        showForm(TicketForm.EMPTY, Map.of(), request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        TicketForm form = new TicketForm(
                request.getParameter("customer"),
                request.getParameter("phone"),
                request.getParameter("device"),
                request.getParameter("problem"),
                request.getParameter("quote"));
        Map<String, String> errors = form.errors();
        if (!errors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            showForm(form, errors, request, response);
            return;
        }
        try {
            int id = desk().open(form);
            done("Ticket " + id + " is open for " + form.customer(), id, request, response);
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private static void showForm(TicketForm form, Map<String, String> errors,
                                 HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("form", form);
        request.setAttribute("errors", errors);
        show("new.jsp", request, response);
    }
}
