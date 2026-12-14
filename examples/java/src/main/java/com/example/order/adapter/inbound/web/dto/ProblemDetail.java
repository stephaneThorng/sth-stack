package com.example.order.adapter.inbound.web.dto;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** RFC 9457 Problem Details: a stable type per kind of error (ARCH-008). */
@NullMarked
public record ProblemDetail(String type, String title, int status, @Nullable String detail) {}
