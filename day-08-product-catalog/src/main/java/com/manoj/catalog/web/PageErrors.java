package com.manoj.catalog.web;

import com.manoj.catalog.products.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

/** Shows an error page for everything that ApiErrors did not take. */
@ControllerAdvice
class PageErrors {
    private static final Logger LOG = LoggerFactory.getLogger(PageErrors.class);

    @ExceptionHandler
    ModelAndView notFound(NotFoundException e) {
        return page(HttpStatus.NOT_FOUND, e.getMessage() + ".");
    }

    @ExceptionHandler
    ModelAndView badSearch(MethodArgumentTypeMismatchException e) {
        return page(HttpStatus.BAD_REQUEST, "The value for " + e.getName() + " does not work here.");
    }

    /** Spring's own errors know their status. The details of anything else go to the log, not to the visitor. */
    @ExceptionHandler
    ModelAndView other(Exception e) {
        HttpStatusCode status = e instanceof ErrorResponse known
                ? known.getStatusCode() : HttpStatus.INTERNAL_SERVER_ERROR;
        if (status.value() == 404) return page(status, "There is no such page.");
        if (status.is5xxServerError()) LOG.error("A page failed", e);
        return page(status, "Something went wrong.");
    }

    private static ModelAndView page(HttpStatusCode status, String reason) {
        ModelAndView page = new ModelAndView("error");
        page.setStatus(status);
        page.addObject("reason", reason);
        return page;
    }
}
