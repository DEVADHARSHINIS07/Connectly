
package com.connectly.connectly.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChatMessageRequest(

        @NotNull
        Long conversationId,

        @NotBlank
        @Size(max = 5000)
        String content

) {
}
