
package com.connectly.connectly.dto;

import java.time.LocalDateTime;

public record MessageResponse(

    Long id,

    Long senderId,

    String senderName,

    String content,

    LocalDateTime sentAt

) {}
