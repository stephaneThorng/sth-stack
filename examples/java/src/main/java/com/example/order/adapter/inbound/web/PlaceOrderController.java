package com.example.order.adapter.inbound.web;

import com.example.order.adapter.inbound.web.dto.PlaceOrderRequest;
import com.example.order.adapter.inbound.web.dto.PlaceOrderResponse;
import com.example.order.application.usecase.OrderUseCase;
import com.example.order.application.usecase.OrderUseCase.PlaceOrderCommand;
import com.example.order.application.usecase.OrderUseCase.PlaceOrderResult;
import com.example.order.domain.CustomerId;
import io.javalin.config.RoutesConfig;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlaceOrderController {

    private final OrderUseCase orders;

    public PlaceOrderController(OrderUseCase orders) {
        this.orders = orders;
    }

    public void register(RoutesConfig routes) {
        routes.post("/api/v1/orders", this::placeOrder);
    }

    private void placeOrder(Context ctx) {
        CustomerId customerId = AuthenticatedCustomer.require(ctx);   // set by the auth filter, never from the body
        PlaceOrderCommand command = ctx.bodyAsClass(PlaceOrderRequest.class).toCommand(customerId);
        switch (orders.placeOrder(command)) {
            case PlaceOrderResult.Placed placed ->
                    ctx.status(HttpStatus.CREATED).json(PlaceOrderResponse.of(placed.orderId()));
            case PlaceOrderResult.AlreadyPlaced already ->
                    ctx.status(HttpStatus.OK).json(PlaceOrderResponse.of(already.orderId()));
            case PlaceOrderResult.Rejected rejected ->
                    HttpErrors.problem(ctx, HttpStatus.UNPROCESSABLE_CONTENT, rejected.reason().code(), null);
        }
    }
}
