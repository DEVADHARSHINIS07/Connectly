
package com.connectly.connectly.service;

import com.connectly.connectly.dto.UserResponse;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // Get current logged-in user's profile
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found"
                        )
                );

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getConnectId(),
                user.isEmailVerified(),
                user.getCreatedAt()
        );
    }
}
