
package com.connectly.connectly.dto;

public record TypingStatusEvent(
        Long conversationId,
        String senderName,
        boolean typing
) {}
