package com.connectly.connectly.dto;
import java.time.LocalDateTime;
public record PinnedMessageResponse(Long messageId, String content, LocalDateTime sentAt, Long pinnedByUserId, String pinnedByName, LocalDateTime pinnedAt) {}
