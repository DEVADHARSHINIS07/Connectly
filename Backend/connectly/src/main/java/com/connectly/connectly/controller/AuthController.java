
package com.connectly.connectly.controller;

import com.connectly.connectly.dto.RegisterRequest;
import com.connectly.connectly.dto.LoginRequest;
import com.connectly.connectly.dto.OtpRequest;
import com.connectly.connectly.dto.AuthResponse;
import com.connectly.connectly.service.AuthService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // User Registration
    @PostMapping("/register")
    public ResponseEntity<String> register(
            @Valid @RequestBody RegisterRequest request) {

        String response = authService.register(request);

        return ResponseEntity.ok(response);
    }

    // Email OTP Verification
    @PostMapping("/verify-otp")
    public ResponseEntity<String> verifyOtp(
            @Valid @RequestBody OtpRequest request) {

        String response =
                authService.verifyEmailOtp(request);

        return ResponseEntity.ok(response);
    }

    // User Login
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            @RequestHeader("X-Device-Id") String deviceId) {

        AuthResponse response =
                authService.login(request, deviceId);

        return ResponseEntity.ok(response);
    }
}
