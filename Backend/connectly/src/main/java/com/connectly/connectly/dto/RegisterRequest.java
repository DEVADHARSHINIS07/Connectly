
package com.connectly.connectly.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

    @NotBlank(message = "Name is required")
    @Size(max = 100, message = "Name is too long")
    String name,

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    String email,

    @NotBlank(message = "Connect ID is required")
    @jakarta.validation.constraints.Pattern(
        regexp = "^[A-Za-z0-9_]{4,20}$",
        message = "Connect ID must be 4 to 20 characters (letters, numbers or underscore)"
    )
    String connectId,

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 100,
          message = "Password must contain 8 to 100 characters")
    String password

) {}
