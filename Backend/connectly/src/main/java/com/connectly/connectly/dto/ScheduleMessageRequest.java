package com.connectly.connectly.dto;
import java.time.LocalDateTime;
public record ScheduleMessageRequest(Long conversationId, String content, LocalDateTime scheduledAt) {}
