package com.connectly.connectly.dto;

import java.time.LocalDateTime;

public record GroupMemberResponse(Long userId, String name, String connectId, String role, LocalDateTime joinedAt) {}
