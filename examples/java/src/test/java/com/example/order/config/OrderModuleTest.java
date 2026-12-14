package com.example.order.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.invocation.InvocationContext;
import dev.langchain4j.service.tool.ToolErrorContext;
import org.junit.jupiter.api.Test;

class OrderModuleTest {

    @Test
    void shouldHideTheCauseOfAToolErrorFromTheModel() {
        ToolErrorContext context = ToolErrorContext.builder()
                .toolExecutionRequest(ToolExecutionRequest.builder().name("getOrderStatus").arguments("{}").build())
                .invocationContext(InvocationContext.builder().chatMemoryId("customer|conversation").build())
                .build();

        String text = OrderModule.hideToolError(new IllegalStateException("connection refused to db:5432"), context).text();

        assertEquals("The tool getOrderStatus failed. Tell the customer to try again later.", text);
    }
}
