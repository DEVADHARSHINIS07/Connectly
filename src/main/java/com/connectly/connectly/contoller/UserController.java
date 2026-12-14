
package com.connectly.connectly.controller;

import com.connectly.connectly.dto.OtpVerificationRequest;

import com.connectly.connectly.dto.LoginRequest;

import com.connectly.connectly.entity.User;
import com.connectly.connectly.service.UserService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public User registerUser(@RequestBody User user) {
        return userService.registerUser(user);
    }
    @PostMapping("/login")
    public User loginUser(@RequestBody LoginRequest request) {
        return userService.loginUser(request);
    }
    @PostMapping("/verify-otp")
    public String verifyOtp(@RequestBody OtpVerificationRequest request) {
        return userService.verifyOtp(request);
    }
}
