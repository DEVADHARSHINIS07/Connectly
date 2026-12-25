package com.connectly.connectly.dto;
import java.time.LocalDateTime;
public record ScheduledMessageResponse(Long id, Long conversationId, String content, LocalDateTime scheduledAt, String status, Long sentMessageId) {}
