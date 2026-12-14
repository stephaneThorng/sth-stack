package com.example.order.adapter.inbound.web;

import com.example.order.adapter.inbound.web.dto.ProblemDetail;
import io.javalin.config.RoutesConfig;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** The single error mapping of the HTTP boundary (CONS-005), in the Problem Details format (ARCH-008). */
@NullMarked
public final class HttpErrors {

    private static final String PROBLEM_TYPES = "https://example.com/problems/";

    private HttpErrors() {}

    public static void register(RoutesConfig routes) {
        // Invalid input is parsed at the boundary and rejected there (PRAC-004, PRAC-015).
        routes.exception(IllegalArgumentException.class,
                (error, ctx) -> problem(ctx, HttpStatus.BAD_REQUEST, "invalid_request", error.getMessage()));
    }

    static void problem(Context ctx, HttpStatus status, String code, @Nullable String detail) {
        ctx.status(status)
                .json(new ProblemDetail(PROBLEM_TYPES + code, code, status.getCode(), detail))
                .contentType("application/problem+json");
    }
}
