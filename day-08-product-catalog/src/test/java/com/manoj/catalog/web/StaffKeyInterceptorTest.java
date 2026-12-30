package com.manoj.catalog.web;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.server.ResponseStatusException;

class StaffKeyInterceptorTest {

    @Test
    void nobodyCanChangeAnythingWhileNoKeyIsSet() {
        StaffKeyInterceptor guard = new StaffKeyInterceptor("");
        MockHttpServletRequest change = new MockHttpServletRequest("DELETE", "/api/products/IP15");
        change.addHeader(StaffKeyInterceptor.HEADER, ""); // must not match the empty key

        var refused = assertThrows(ResponseStatusException.class,
                () -> guard.preHandle(change, new MockHttpServletResponse(), this));
        assertEquals(HttpStatus.FORBIDDEN, refused.getStatusCode());
        assertTrue(guard.preHandle(new MockHttpServletRequest("GET", "/api/products"),
                new MockHttpServletResponse(), this));
    }
}
