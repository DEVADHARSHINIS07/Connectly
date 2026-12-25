package com.connectly.connectly.dto;

import java.time.LocalDateTime;

public record PresenceResponse(
        Long userId,
        String userName,
        boolean online,
        LocalDateTime lastSeen
) {
}