package com.example.order.config;

import com.example.order.adapter.inbound.llm.OrderTools;
import com.example.order.adapter.inbound.web.HttpErrors;
import com.example.order.adapter.inbound.web.PlaceOrderController;
import com.example.order.adapter.outbound.persistence.JooqTransactionAdapter;
import com.example.order.adapter.outbound.persistence.SqlOrderRepository;
import com.example.order.application.OrderService;
import com.example.order.application.usecase.OrderUseCase;
import com.example.order.domain.OrderPolicy;
import dev.langchain4j.service.tool.ToolErrorContext;
import dev.langchain4j.service.tool.ToolErrorHandlerResult;
import io.javalin.Javalin;
import io.javalin.http.Handler;
import java.time.Clock;
import java.util.List;
import org.jooq.DSLContext;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The only place that knows the concrete classes (ARCH-008). Configuration arrives already parsed (CONS-008). */
@NullMarked
public final class OrderModule {

    private static final Logger LOGGER = LoggerFactory.getLogger(OrderModule.class);

    private final OrderUseCase orders;

    /**
     * Wires the feature once, at startup.
     *
     * @param dsl built with a ThreadLocalTransactionProvider, shared by the repository and the transaction adapter
     * @param shopClock in the shop's time zone, which defines "today"
     */
    public OrderModule(DSLContext dsl, Clock shopClock) {
        this.orders = new OrderService(
                new SqlOrderRepository(dsl), new JooqTransactionAdapter(dsl), new OrderPolicy(shopClock));
    }

    /**
     * Builds the HTTP server, not started.
     *
     * @param authentication verifies the caller and calls AuthenticatedCustomer.set, or rejects the request
     */
    public Javalin httpServer(Handler authentication) {
        List<HttpEndpoint> endpoints = List.of(new PlaceOrderController(orders)::register);
        return Javalin.create(config -> {
            config.routes.before(authentication);
            HttpErrors.register(config.routes);
            endpoints.forEach(endpoint -> endpoint.register(config.routes));
        });
    }

    /** Passed to AiServices.builder(...).tools(...), with hideToolError as toolExecutionErrorHandler. */
    public List<Object> llmTools() {
        return List.of(new OrderTools(orders));
    }

    /** The single error mapping of the tool boundary (CONS-007): the model reads a neutral text, the log the cause. */
    public static ToolErrorHandlerResult hideToolError(Throwable error, ToolErrorContext context) {
        String tool = context.toolExecutionRequest().name();
        LOGGER.error("Tool {} failed", tool, error);
        return ToolErrorHandlerResult.text("The tool " + tool + " failed. Tell the customer to try again later.");
    }
}
