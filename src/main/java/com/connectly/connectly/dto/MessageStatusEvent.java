package com.connectly.connectly.dto;

import com.connectly.connectly.entity.MessageStatus;
import java.time.LocalDateTime;

public record MessageStatusEvent(
        Long messageId,
        Long conversationId,
        MessageStatus status,
        LocalDateTime deliveredAt,
        LocalDateTime readAt
) {}
