package com.example.order.adapter.inbound.web.dto;

import static com.example.order.adapter.inbound.web.dto.RequestFields.required;

import com.example.order.domain.OrderLine;
import com.example.order.domain.ProductId;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record OrderLineRequest(@Nullable String productId, @Nullable Integer quantity) {

    OrderLine toOrderLine() {
        return new OrderLine(new ProductId(required(productId, "productId")), required(quantity, "quantity"));
    }
}
