package com.example.order.adapter.inbound.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.order.adapter.inbound.FakeOrderUseCase;
import com.example.order.application.usecase.OrderUseCase.PlaceOrderCommand;
import com.example.order.application.usecase.OrderUseCase.PlaceOrderResult;
import com.example.order.domain.CustomerId;
import com.example.order.domain.OrderId;
import com.example.order.domain.RejectionReason;
import io.javalin.Javalin;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Goes through a real HTTP call (TEST-002) to a server holding the controller, the error mapping and a fake use case. */
class PlaceOrderControllerTest {

    private static final String ALICE = "00000000-0000-0000-0000-00000000000a";
    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final String VALID_BODY = """
            {"idempotencyKey": "k-1", "lines": [{"productId": "keyboard", "quantity": 2}]}""";

    private final FakeOrderUseCase orders = new FakeOrderUseCase();
    private final HttpClient http = HttpClient.newHttpClient();
    private Javalin server;

    @BeforeEach
    void startServer() {
        server = Javalin.create(config -> {
            // Stands for the authentication filter: it trusts a header only because this is a test.
            config.routes.before(ctx -> {
                String customer = ctx.header("X-Test-Customer");
                if (customer != null) {
                    AuthenticatedCustomer.set(ctx, CustomerId.parse(customer));
                }
            });
            HttpErrors.register(config.routes);
            new PlaceOrderController(orders).register(config.routes);
        }).start(0);
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    @Test
    void shouldAnswer201WithTheOrderIdWhenTheOrderIsPlaced() throws Exception {
        orders.answer(new PlaceOrderResult.Placed(ORDER_ID));

        HttpResponse<String> response = post(VALID_BODY, ALICE);

        assertEquals(201, response.statusCode());
        assertEquals("{\"orderId\":\"" + ORDER_ID.value() + "\"}", response.body());
    }

    @Test
    void shouldAnswer200WithTheFirstOrderIdWhenTheCommandIsReplayed() throws Exception {
        orders.answer(new PlaceOrderResult.AlreadyPlaced(ORDER_ID));

        HttpResponse<String> response = post(VALID_BODY, ALICE);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains(ORDER_ID.value().toString()));
    }

    @Test
    void shouldAnswer422WithAProblemWhenTheOrderIsRejected() throws Exception {
        orders.answer(new PlaceOrderResult.Rejected(RejectionReason.OUT_OF_STOCK));

        HttpResponse<String> response = post(VALID_BODY, ALICE);

        assertEquals(422, response.statusCode());
        assertTrue(response.body().contains("\"type\":\"https://example.com/problems/out_of_stock\""), response.body());
    }

    @Test
    void shouldAnswer400WhenTheIdempotencyKeyIsMissing() throws Exception {
        HttpResponse<String> response = post("{\"lines\": [{\"productId\": \"keyboard\", \"quantity\": 1}]}", ALICE);

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("idempotencyKey"), response.body());
    }

    @Test
    void shouldAnswer401WithoutAnAuthenticatedCustomer() throws Exception {
        HttpResponse<String> response = post(VALID_BODY, null);

        assertEquals(401, response.statusCode());
    }

    @Test
    void shouldPlaceTheOrderForTheAuthenticatedCustomerWhateverTheBodySays() throws Exception {
        orders.answer(new PlaceOrderResult.Placed(ORDER_ID));

        post("{\"customerId\": \"00000000-0000-0000-0000-00000000000b\", " + VALID_BODY.substring(1), ALICE);

        PlaceOrderCommand command = orders.lastCommand();
        assertNotNull(command);
        assertEquals(CustomerId.parse(ALICE), command.customerId());
    }

    private HttpResponse<String> post(String body, @Nullable String customer) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + "/api/v1/orders"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (customer != null) {
            request.header("X-Test-Customer", customer);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
