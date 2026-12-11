
package com.connectly.connectly.service;

import com.connectly.connectly.dto.LoginRequest;

import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User registerUser(User user) {

    if (userRepository.existsByEmail(user.getEmail())) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Email already registered!"
        );
    }

    if (userRepository.existsByPhone(user.getPhone())) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Phone number already registered!"
        );
    }

    user.setPassword(
        passwordEncoder.encode(user.getPassword())
    );

    return userRepository.save(user);
    }
    public User loginUser(LoginRequest request) {

    User user = userRepository.findByEmail(request.getEmail())
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password"
            ));

    if (!passwordEncoder.matches(
            request.getPassword(),
            user.getPassword())) {

        throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password"
        );
    }

    return user;
    }
}
