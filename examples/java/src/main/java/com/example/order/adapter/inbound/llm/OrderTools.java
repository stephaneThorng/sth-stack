package com.example.order.adapter.inbound.llm;

import com.example.order.adapter.llm.ConversationKey;
import com.example.order.application.usecase.OrderUseCase;
import com.example.order.application.usecase.OrderUseCase.OrderQuery;
import com.example.order.domain.CustomerId;
import com.example.order.domain.OrderId;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import org.jspecify.annotations.NullMarked;

/** Tools the model may call. No try/catch: unexpected errors go to the tool error handler (OrderModule). */
@NullMarked
public final class OrderTools {

    private final OrderUseCase orders;

    public OrderTools(OrderUseCase orders) {
        this.orders = orders;
    }

    @Tool("Returns the status and delivery date of one of the current customer's orders.")
    public OrderStatusPayload getOrderStatus(
            @ToolMemoryId String conversationKey,
            @P("Order number given by the customer") String orderNumber) {
        CustomerId customerId = ConversationKey.parse(conversationKey).customerId();
        return OrderId.tryParse(orderNumber)
                .map(orderId -> orders.findOrder(new OrderQuery(customerId, orderId))
                        .<OrderStatusPayload>map(OrderStatusPayload.Found::from)
                        .orElseGet(() -> new OrderStatusPayload.NotFound(orderNumber)))
                .orElseGet(() -> new OrderStatusPayload.InvalidOrderNumber(orderNumber));
    }
}
