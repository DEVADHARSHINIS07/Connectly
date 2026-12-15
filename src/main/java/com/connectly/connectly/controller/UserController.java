
package com.connectly.connectly.controller;

import com.connectly.connectly.dto.LoginRequest;
import com.connectly.connectly.dto.OtpVerificationRequest;
import com.connectly.connectly.dto.UserResponse;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.service.UserService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // 1. User Registration
    @PostMapping("/register")
    public ResponseEntity<User> registerUser(
            @RequestBody User user) {

        User registeredUser = userService.registerUser(user);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(registeredUser);
    }

    // 2. User Login
    @PostMapping("/login")
    public ResponseEntity<User> loginUser(
            @RequestBody LoginRequest request) {

        User loggedInUser = userService.loginUser(request);

        return ResponseEntity.ok(loggedInUser);
    }

    // 3. OTP Verification
    @PostMapping("/verify-otp")
    public ResponseEntity<String> verifyOtp(
            @RequestBody OtpVerificationRequest request) {

        String result = userService.verifyOtp(request);

        return ResponseEntity.ok(result);
    }

    // 4. Get Current Logged-in User Profile
    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        String email = authentication.getName();

        UserResponse userResponse =
                userService.getCurrentUser(email);

        return ResponseEntity.ok(userResponse);
    }
}
