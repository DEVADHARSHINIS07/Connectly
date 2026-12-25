package com.connectly.connectly.dto;

import java.time.LocalDateTime;

public record ConversationSettingsResponse(Long conversationId, boolean archived, boolean pinned, boolean muted, LocalDateTime clearedAt, LocalDateTime deletedAt) {}
