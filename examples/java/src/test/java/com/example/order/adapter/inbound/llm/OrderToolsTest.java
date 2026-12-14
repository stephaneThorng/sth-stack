package com.example.order.adapter.inbound.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.order.adapter.inbound.FakeOrderUseCase;
import com.example.order.adapter.llm.ConversationKey;
import com.example.order.application.usecase.OrderUseCase.OrderQuery;
import com.example.order.domain.CustomerId;
import com.example.order.domain.OrderId;
import com.example.order.domain.OrderStatus;
import com.example.order.application.model.OrderSummary;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.agent.tool.ToolSpecifications;
import dev.langchain4j.service.tool.DefaultToolExecutor;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Calls the tool through LangChain4j's executor: the test sees the parameter names and the JSON the model reads. */
class OrderToolsTest {

    private static final CustomerId ALICE = new CustomerId(UUID.fromString("00000000-0000-0000-0000-00000000000a"));
    private static final CustomerId BOB = new CustomerId(UUID.fromString("00000000-0000-0000-0000-00000000000b"));
    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("11111111-1111-1111-1111-111111111111"));

    private final FakeOrderUseCase orders = new FakeOrderUseCase();
    private final OrderTools tools = new OrderTools(orders);

    @Test
    void shouldReturnTheStatusOfAnOrderOfTheCurrentCustomer() {
        orders.store(new OrderQuery(ALICE, ORDER_ID),
                new OrderSummary(ORDER_ID, OrderStatus.PLACED, LocalDate.of(2026, 3, 4)));

        String json = getOrderStatus(ALICE, ORDER_ID.value().toString());

        assertEquals("{\"orderNumber\":\"" + ORDER_ID.value() + "\",\"status\":\"placed\",\"deliveryDate\":\"2026-03-04\"}",
                json);
    }

    @Test
    void shouldAnswerUnknownForAnOrderOfAnotherCustomer() {
        orders.store(new OrderQuery(BOB, ORDER_ID),
                new OrderSummary(ORDER_ID, OrderStatus.PLACED, LocalDate.of(2026, 3, 4)));

        String json = getOrderStatus(ALICE, ORDER_ID.value().toString());

        assertEquals("{\"unknownOrderNumber\":\"" + ORDER_ID.value() + "\"}", json);
    }

    @Test
    void shouldAnswerInvalidForAnOrderNumberThatIsNotAnIdentifier() {
        String json = getOrderStatus(ALICE, "my last order");

        assertEquals("{\"invalidOrderNumber\":\"my last order\"}", json);
    }

    @Test
    void shouldLetTheModelProvideOnlyTheOrderNumber() {
        ToolSpecification specification = ToolSpecifications.toolSpecificationsFrom(OrderTools.class).getFirst();

        assertEquals(Set.of("orderNumber"), specification.parameters().properties().keySet());
    }

    private String getOrderStatus(CustomerId customer, String orderNumber) {
        ToolExecutionRequest request = ToolExecutionRequest.builder()
                .name("getOrderStatus")
                .arguments("{\"orderNumber\": \"" + orderNumber + "\"}")
                .build();
        String memoryId = new ConversationKey(customer, "conversation-1").toMemoryId();
        return new DefaultToolExecutor(tools, request).execute(request, memoryId);
    }
}
