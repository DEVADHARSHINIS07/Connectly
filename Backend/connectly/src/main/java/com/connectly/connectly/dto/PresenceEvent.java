package com.connectly.connectly.dto;

import java.time.LocalDateTime;

public record PresenceEvent(
        String type,
        Long conversationId,
        Long userId,
        String userName,
        boolean online,
        LocalDateTime lastSeen
) {
}