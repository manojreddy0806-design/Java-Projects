package com.manoj.catalog.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

/** Runs before every API method. Anyone may read, but a change needs the staff key. */
class StaffKeyInterceptor implements HandlerInterceptor {
    static final String HEADER = "X-Staff-Key";

    private final String staffKey;

    StaffKeyInterceptor(String staffKey) {
        this.staffKey = staffKey;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String method = request.getMethod();
        if (method.equals("GET") || method.equals("HEAD") || method.equals("OPTIONS")) return true;
        if (staffKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Changes are turned off, no staff key is set");
        }
        String sent = request.getHeader(HEADER);
        if (sent == null || !same(sent, staffKey)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Send the staff key in " + HEADER);
        }
        return true;
    }

    /** Takes the same time wherever the first wrong letter is, so timing gives no hint about the key. */
    private static boolean same(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
