package com.example.order.adapter.inbound.web;

import com.example.order.domain.CustomerId;
import io.javalin.http.Context;
import io.javalin.http.UnauthorizedResponse;
import org.jspecify.annotations.NullMarked;

/** The customer the authentication filter verified. Identity never comes from the request body (PRAC-006). */
@NullMarked
public final class AuthenticatedCustomer {

    private static final String ATTRIBUTE = "authenticatedCustomer";

    private AuthenticatedCustomer() {}

    /** Called by the authentication filter, once it has verified the caller. */
    public static void set(Context ctx, CustomerId customerId) {
        ctx.attribute(ATTRIBUTE, customerId);
    }

    /** Reads the verified customer. @throws UnauthorizedResponse when no filter authenticated the caller */
    public static CustomerId require(Context ctx) {
        CustomerId customerId = ctx.attribute(ATTRIBUTE);
        if (customerId == null) {
            throw new UnauthorizedResponse();
        }
        return customerId;
    }
}
