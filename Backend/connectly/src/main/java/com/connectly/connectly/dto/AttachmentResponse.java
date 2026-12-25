package com.connectly.connectly.dto;

import java.time.LocalDateTime;

public record AttachmentResponse(
        Long id, String originalName, String contentType, String attachmentType,
        long fileSize, String downloadUrl, LocalDateTime uploadedAt
) {}
