
package com.connectly.connectly.controller;

import com.connectly.connectly.dto.UserResponse;
import com.connectly.connectly.dto.UserSearchResponse;
import com.connectly.connectly.service.UserService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // Get Logged-in User Profile
    @GetMapping("/me")
    public ResponseEntity<UserResponse> getMyProfile(
            Authentication authentication) {

        UserResponse response =
                userService.getCurrentUser(
                    authentication.getName()
                );

        return ResponseEntity.ok(response);
    }

    // Search Users
    @GetMapping("/search")
    public ResponseEntity<List<UserSearchResponse>> searchUsers(
            @RequestParam String query) {

        List<UserSearchResponse> users =
                userService.searchUsers(query);

        return ResponseEntity.ok(users);
    }
}

