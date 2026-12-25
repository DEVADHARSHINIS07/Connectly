
package com.connectly.connectly.dto;

import java.time.LocalDateTime;

public record UserResponse(

    Long id,

    String name,

    String email,

    String connectId,

    boolean emailVerified,

    LocalDateTime createdAt

) {}
