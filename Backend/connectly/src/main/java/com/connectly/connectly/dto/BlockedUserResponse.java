package com.connectly.connectly.dto;
import java.time.LocalDateTime;
public record BlockedUserResponse(Long userId, String name, String connectId, LocalDateTime blockedAt) {}
