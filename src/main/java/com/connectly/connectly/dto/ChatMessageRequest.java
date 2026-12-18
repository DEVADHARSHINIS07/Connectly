package com.connectly.connectly.dto;

public record ChatMessageRequest(

    Long conversationId,

    String content

) {}
