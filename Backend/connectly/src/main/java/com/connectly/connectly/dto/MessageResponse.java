package com.connectly.connectly.dto;

import com.connectly.connectly.entity.MessageStatus;
import java.time.LocalDateTime;
import java.util.List;

public record MessageResponse(
        Long id, Long senderId, String senderName, String content,
        LocalDateTime sentAt, MessageStatus status, LocalDateTime deliveredAt,
        LocalDateTime readAt, LocalDateTime editedAt, boolean deletedForEveryone,
        Long replyToMessageId, String replyToContent, boolean forwarded,
        Long forwardedFromMessageId, List<MessageReactionSummary> reactions,
        List<AttachmentResponse> attachments, boolean expired, LocalDateTime expiresAt
) {}
