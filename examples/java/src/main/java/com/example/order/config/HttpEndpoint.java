package com.example.order.config;

import io.javalin.config.RoutesConfig;
import org.jspecify.annotations.NullMarked;

@NullMarked
@FunctionalInterface
public interface HttpEndpoint {

    void register(RoutesConfig routes);
}
