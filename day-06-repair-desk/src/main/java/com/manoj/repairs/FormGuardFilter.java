package com.manoj.repairs;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/**
 * Runs before every ticket page. Each form carries a secret token from the user's session, and a
 * POST without it is refused, so another website cannot send forms here from the user's browser.
 */
@WebFilter("/tickets/*") // this pattern also covers /tickets
public class FormGuardFilter extends HttpFilter {
    private static final long serialVersionUID = 1L;
    static final String TOKEN = "formToken";

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        response.setHeader("Content-Security-Policy",
                "default-src 'self'; form-action 'self'; frame-ancestors 'none'");
        response.setHeader("Cache-Control", "no-store"); // the pages hold customers' phone numbers

        if (request.getMethod().equals("POST") && !hasToken(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "This form is out of date. Go back, reload the page and send it again");
            return;
        }
        HttpSession session = request.getSession();
        if (session.getAttribute(TOKEN) == null) {
            session.setAttribute(TOKEN, UUID.randomUUID().toString()); // from a secure random generator
        }
        chain.doFilter(request, response);
    }

    private static boolean hasToken(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        String expected = session == null ? null : (String) session.getAttribute(TOKEN);
        String sent = request.getParameter("token");
        // isEqual takes the same time however much of the token is right, so it cannot be guessed bit by bit.
        return expected != null && sent != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), sent.getBytes(StandardCharsets.UTF_8));
    }
}
