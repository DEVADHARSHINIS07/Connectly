
package com.connectly.connectly.dto;

public record TypingRequest(
        Long conversationId,
        boolean typing
) {}
