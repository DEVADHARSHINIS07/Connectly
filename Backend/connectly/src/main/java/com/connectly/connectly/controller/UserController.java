package com.connectly.connectly.controller;

import com.connectly.connectly.dto.UserResponse;
import com.connectly.connectly.service.UserService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // Get current logged-in user profile
    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(
            Authentication authentication) {

        UserResponse response =
                userService.getCurrentUser(
                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }
}
