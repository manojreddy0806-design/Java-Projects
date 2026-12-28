package com.manoj.repairs;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * What every page here needs. Tomcat makes one servlet object and uses it for all requests at once,
 * so servlets keep nothing about a request in their fields.
 */
abstract class DeskServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    /** Shown once at the top of the next page. */
    static final String MESSAGE = "message";

    RepairDesk desk() {
        return (RepairDesk) getServletContext().getAttribute(AppListener.DESK);
    }

    /** The JSPs are under WEB-INF, where a browser cannot open them. They only run after a servlet. */
    static void show(String view, HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.getRequestDispatcher("/WEB-INF/views/" + view).forward(request, response);
    }

    /** Ends a successful POST with a redirect, so refreshing the next page does not send the form again. */
    static void done(String message, int ticketId, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        request.getSession().setAttribute(MESSAGE, message);
        response.sendRedirect(request.getContextPath() + "/tickets/" + ticketId);
    }
}
