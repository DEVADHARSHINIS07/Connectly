package com.connectly.connectly.dto;

public record ForwardMessageRequest(Long targetConversationId, String content) {
}
