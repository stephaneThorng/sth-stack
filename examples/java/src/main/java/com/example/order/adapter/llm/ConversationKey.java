package com.example.order.adapter.llm;

import com.example.order.domain.CustomerId;
import org.jspecify.annotations.NullMarked;

/**
 * The agent's memory id, built by the server from the authenticated caller and read back by the tools (PRAC-006):
 * the model never supplies an identity. Shared by the agent adapter and the tools, so it belongs to neither side.
 */
@NullMarked
public record ConversationKey(CustomerId customerId, String conversationId) {

    private static final String SEPARATOR = "|";

    public ConversationKey {
        if (conversationId.isBlank()) {
            throw new IllegalArgumentException("a conversation id must not be blank");
        }
    }

    /** Reads a memory id back. @throws IllegalArgumentException when it was not built by {@link #toMemoryId()} */
    public static ConversationKey parse(String memoryId) {
        int separator = memoryId.indexOf(SEPARATOR);
        if (separator < 0) {
            throw new IllegalArgumentException("a conversation key holds a customer id and a conversation id");
        }
        return new ConversationKey(
                CustomerId.parse(memoryId.substring(0, separator)), memoryId.substring(separator + 1));
    }

    public String toMemoryId() {
        return customerId.value() + SEPARATOR + conversationId;
    }
}
