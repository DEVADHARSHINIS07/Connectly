package com.connectly.connectly.dto;

import java.util.List;

public record PagedMessagesResponse(
        List<MessageResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext,
        boolean hasPrevious
) {
}
