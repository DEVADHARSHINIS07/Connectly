
package com.connectly.connectly.dto;

import java.time.LocalDateTime;

public record ConversationResponse(

    Long id,

    Long otherUserId,

    String otherUserName,

    String otherUserConnectId,

    String lastMessage,

    LocalDateTime lastMessageAt,

    LocalDateTime createdAt

) {}
